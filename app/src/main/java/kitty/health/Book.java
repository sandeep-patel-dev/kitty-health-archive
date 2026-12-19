package kitty.health;

import org.json.*;
import java.util.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.security.MessageDigest;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Book {
    static final String[] TYPES={"period","daily","injury","medication","food","wellness"};
    static final String[] LABELS={"经期","每日经况","伤病康复","用药补剂","饮食反应","日常健康"};
    static final String[] SOURCES={"self","doctor","exam","device","ai"};
    static final String[] FLOWS={"无","点滴","少量","中量","大量"};
    static final String[] FIELDS={"end:结束日期","flow:出血量 color:颜色 clots:血块 pain:痛感 symptoms:伴随症状 product:用品 usage:用量与更换时间 saturation:浸润程度 location:疼痛位置",
        "name:事件名或关联编号 symptoms:症状变化 pain:痛感 exam:检查结果 advice:医生建议 limits:活动限制 follow:复查计划",
        "name:名称 dose:剂量 unit:单位 frequency:频率 start:开始日期 stop:停止日期 effect:主观反应 adverse:不良反应",
        "food:食物 reaction:身体反应 symptoms:症状",
        "sleep:睡眠时长(h) weight:体重(kg) temperature:体温(℃) pulse:心率(bpm) pressure:血压(mmHg) mood:精神状态 symptoms:症状 category:自定义分类 extra:其他指标"};
    static JSONObject empty() throws Exception {
        return new JSONObject().put("schema",1).put("events",new JSONArray()).put("audit",new JSONArray()).put("keys",new JSONObject());
    }
    static void require(boolean ok,String msg){if(!ok) throw new IllegalArgumentException(msg);}
    static void check(JSONObject db) throws Exception {
        require(db.getInt("schema")==1,"不支持该档案版本");
        db.getJSONArray("audit");db.getJSONObject("keys");
        JSONArray a=db.getJSONArray("events");
        Map<String,Integer> versions=new HashMap<>();
        for(int i=0;i<a.length();i++){
            JSONObject r=a.getJSONObject(i);
            String id=UUID.fromString(r.getString("id")).toString();
            require(versions.merge(id,1,Integer::sum)==r.getInt("version"),"历史不完整");
            Instant.parse(r.getString("created"));Instant.parse(r.getString("modified"));
            r.getString("writer");r.getBoolean("deleted");
            validate(r);
        }
        periods(db);
    }
    static int index(String type){return Arrays.asList(TYPES).indexOf(type);}
    static LocalDate day(JSONObject r){
        return Instant.parse(r.optString("time")).atZone(ZoneId.of(r.optString("zone"))).toLocalDate();
    }
    static void validate(JSONObject r)throws Exception{
        int i=index(r.getString("type"));
        require(i>=0 && Arrays.asList(SOURCES).contains(r.getString("source")),"类型或来源未知");
        LocalDate date=day(r);
        require(r.getString("note").length()<=600,"备注限 600 字");
        JSONObject d=r.getJSONObject("data");
        Set<String> fields=new HashSet<>();
        for(String p:FIELDS[i].split(" ")) fields.add(p.split(":")[0]);
        Iterator<String> it=d.keys();
        while(it.hasNext()){
            String k=it.next();
            require(fields.contains(k)&&d.get(k) instanceof String,"检查字段名与文字格式");
            String v=d.getString(k);
            require(!v.trim().isEmpty()&&v.length()<=150,"空值请省略，每项限 150 字");
            if(k.equals("flow"))require(Arrays.asList(FLOWS).contains(v),"出血量选项无效");
            if(k.equals("pain"))require(v.matches("[0-9]|10"),"疼痛为 0–10 整数");
            if(k.equals("start")||k.equals("stop")) LocalDate.parse(v);
            if(Arrays.asList("weight","temperature","sleep","pulse","dose").contains(k))
                require(v.matches("[0-9]{1,6}([.][0-9]{1,3})?")&&(!k.equals("sleep")||Double.parseDouble(v)<=24),"检查数值或时长");
            if(k.equals("pressure"))require(v.matches("[0-9]{1,3}/[0-9]{1,3}"),"血压格式为高压/低压");
            if(k.equals("end"))require(!LocalDate.parse(v).isBefore(date),"结束早于开始");
        }
        if(d.has("start")&&d.has("stop"))require(!LocalDate.parse(d.getString("stop")).isBefore(LocalDate.parse(d.getString("start"))),"停用日期过早");
        if(i==2||i==3)require(d.has("name"),"请填写名称");
        if(i==4)require(d.has("food"),"请填写食物");
    }
    static List<JSONObject> query(JSONObject db,String type,String q,String from,String to)throws Exception{
        List<JSONObject> rows=rows(db);
        LocalDate lo=from.isEmpty()?LocalDate.MIN:LocalDate.parse(from);
        LocalDate hi=to.isEmpty()?LocalDate.MAX:LocalDate.parse(to);
        require(!lo.isAfter(hi),"日期范围错误");
        rows.removeIf(r->(!type.isEmpty()&&!type.equals(r.optString("type")))||
            day(r).isBefore(lo)||day(r).isAfter(hi)||
            !(r.optString("note")+" "+r.optJSONObject("data")).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)));
        return rows;
    }
    static List<JSONObject> rows(JSONObject db)throws Exception{return rows(db,false);}
    static List<JSONObject> rows(JSONObject db,boolean trash)throws Exception{
        Map<String,JSONObject> latest=new HashMap<>();
        JSONArray a=db.getJSONArray("events");
        for(int i=0;i<a.length();i++){
            JSONObject r=a.getJSONObject(i);
            latest.put(r.getString("id"),r);
        }
        List<JSONObject> rows=new ArrayList<>(latest.values());
        rows.removeIf(r->r.optBoolean("deleted")!=trash);
        rows.sort(Comparator.<JSONObject,Instant>comparing(r->Instant.parse(r.optString("time"))).reversed().thenComparing(r->r.optString("id")));
        return rows;
    }
    static List<JSONObject> periods(JSONObject db)throws Exception{
        List<JSONObject> p=new ArrayList<>();
        LocalDate next=null;
        for(JSONObject r:rows(db))if(r.getString("type").equals("period")){
            JSONObject d=r.getJSONObject("data");
            require(next==null || (d.has("end")&&LocalDate.parse(d.getString("end")).isBefore(next)),"经期重叠或前次尚未结束");
            next=day(r);p.add(r);
        }
        return p;
    }
    static JSONObject stats(List<JSONObject> rows)throws Exception{
        JSONArray duration=new JSONArray(),cycles=new JSONArray();
        LocalDate next=null;
        for(JSONObject r:rows)if(r.getString("type").equals("period")){
            JSONObject d=r.getJSONObject("data");
            LocalDate start=day(r);
            if(next!=null)cycles.put(ChronoUnit.DAYS.between(start,next));
            if(d.has("end"))duration.put(1+ChronoUnit.DAYS.between(start,LocalDate.parse(d.getString("end"))));
            next=start;
        }
        return new JSONObject().put("count",rows.size()).put("durationDays",duration).put("cycleDays",cycles);
    }
    static String hash(String value)throws Exception {
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(value.getBytes(UTF_8)));
    }
    static JSONObject write(JSONObject db,String op,JSONObject arg,String writer)throws Exception{
        require(Arrays.asList("add","update","end","delete","restore").contains(op),"未知操作");
        String key=arg.getString("key");
        require(key.matches("[a-zA-Z0-9_-]{8,80}"),"需要 8–80 位幂等键");
        JSONObject keys=db.getJSONObject("keys");
        String k=hash(writer+":"+key),digest=hash(op+arg);
        if(keys.has(k)){
            JSONObject prev=keys.getJSONObject(k);
            require(prev.getString("hash").equals(digest),"幂等键已用于其他请求");
            return prev.getJSONObject("receipt");
        }
        String now=Instant.now().toString();
        JSONObject r=new JSONObject();
        int version=1;
        if(op.equals("add")){
            r.put("id",UUID.randomUUID().toString()).put("created",now).put("type",arg.getString("type"));
        }else{
            JSONObject old=null;
            for(JSONObject item:rows(db,op.equals("restore")))if(item.getString("id").equals(arg.getString("id")))old=item;
            require(old!=null,"记录不存在");
            require(old.getInt("version")==arg.getInt("version"),"版本冲突，请刷新");
            r=new JSONObject(old.toString());version=old.getInt("version")+1;
            if(op.equals("end")){
                require(r.getString("type").equals("period")&&!r.getJSONObject("data").has("end"),"无开放经期");
                r.getJSONObject("data").put("end",arg.getString("end"));
            }
        }
        if(op.equals("add")||op.equals("update")){
            r.put("time",arg.getString("time")).put("zone",arg.getString("zone"))
             .put("data",arg.getJSONObject("data")).put("note",arg.optString("note",""))
             .put("source",arg.getString("source"));
        }
        r.put("writer",writer).put("version",version).put("modified",now).put("deleted",op.equals("delete"));
        validate(r);
        db.getJSONArray("events").put(r);
        periods(db);
        JSONObject receipt=new JSONObject().put("id",r.getString("id")).put("version",version);
        keys.put(k,new JSONObject().put("hash",digest).put("receipt",receipt));
        audit(db,writer,op,receipt.toString());
        return receipt;
    }
    static void audit(JSONObject db,String who,String action,String result)throws Exception{
        JSONArray log=db.getJSONArray("audit");
        log.put(new JSONObject().put("at",Instant.now().toString()).put("writer",who).put("action",action).put("result",result));
        if(log.length()>300)log.remove(0);
    }
}
