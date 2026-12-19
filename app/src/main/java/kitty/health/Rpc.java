package kitty.health;

import org.json.*;
import java.util.*;
import static kitty.health.Book.*;

final class Rpc {
    interface Store { JSONObject run(Vault.Action action) throws Exception; }
    final Store store;
    final boolean writable;
    Rpc(Store store, boolean writable){this.store=store;this.writable=writable;}
    static final String[] OPS={"list","stats","add","update","end","delete"};
    static final String[] DESC={"按事件日期、关键词筛选，最新优先，offset 分页","汇总条数、经期天数和周期间隔","新增记录，未知字段省略","完整替换记录内容，先读取原记录并保留未修改字段","结束开放经期","移至回收站，可在手机恢复"};
    static final String[] REQUIRED={"","","key type time zone source data","key id version time zone source data note","key id version end","key id version"};
    static final String[] OPTIONAL={"type from to q offset limit","type from to q","note","","",""};
    static JSONObject field(String k)throws Exception{
        JSONObject f=new JSONObject().put("type","string");
        switch(k){
            case "type":f.put("enum",new JSONArray(Arrays.asList(TYPES)));break;
            case "source":f.put("enum",new JSONArray(Arrays.asList(SOURCES))).put("description","明确转述按原始来源，AI 整理用 ai");break;
            case "time":f.put("description","事件实际时间，ISO 8601 UTC，例如 2001-01-01T01:00:00Z");break;
            case "zone":f.put("description","IANA 时区，如 Asia/Shanghai");break;
            case "key":f.put("description","操作唯一键，8–80 位字母数字下划线或短横线；重试保持不变");break;
            case "from":case "to":case "end":f.put("description","YYYY-MM-DD，含当天");break;
            case "version":case "offset":case "limit":
                f.put("type","integer").put("minimum",k.equals("offset")?0:1);
                if(k.equals("limit"))f.put("maximum",20);
                break;
            case "data":
                JSONObject fields=new JSONObject();
                for(int i=0;i<TYPES.length;i++)for(String pair:FIELDS[i].split(" ")){
                    String[] parts=pair.split(":");
                    JSONObject v=fields.optJSONObject(parts[0]);
                    if(v==null)v=new JSONObject().put("type","string").put("maxLength",150);
                    v.put("description",v.optString("description","")+TYPES[i]+" "+parts[1]+" ");
                    if(parts[0].equals("flow"))v.put("enum",new JSONArray(Arrays.asList(FLOWS)));
                    fields.put(parts[0],v);
                }
                f.put("type","object").put("additionalProperties",false).put("properties",fields);
        }
        return f;
    }
    static JSONObject schema(int i)throws Exception{
        JSONObject props=new JSONObject();
        for(String k:(REQUIRED[i]+" "+OPTIONAL[i]).trim().split(" "))if(!k.isEmpty())props.put(k,field(k));
        return new JSONObject().put("type","object").put("properties",props).put("additionalProperties",false)
            .put("required",REQUIRED[i].isEmpty()?new JSONArray():new JSONArray(Arrays.asList(REQUIRED[i].split(" "))));
    }
    JSONObject tools()throws Exception{
        JSONArray tools=new JSONArray();
        for(int i=0;i<(writable?OPS.length:2);i++)
            tools.put(new JSONObject().put("name","health_"+OPS[i]).put("description",DESC[i])
                .put("inputSchema",schema(i)).put("annotations",new JSONObject().put("readOnlyHint",i<2).put("destructiveHint",i==5)));
        return new JSONObject().put("tools",tools);
    }
    JSONObject execute(int i,JSONObject a)throws Exception{
        require(i>=0 && (i<2||writable),"工具不可用，请检查手机授权");
        JSONObject props=schema(i).getJSONObject("properties");
        for(String k:REQUIRED[i].split(" "))if(!k.isEmpty())require(a.has(k),"缺少必填项 "+k);
        for(Iterator<String> it=a.keys();it.hasNext();){
            String k=it.next();
            require(props.has(k),"未知参数");
            Object v=a.get(k);
            String kind=props.getJSONObject(k).getString("type");
            require(kind.equals("object")?v instanceof JSONObject:kind.equals("integer")?v instanceof Integer:v instanceof String,"参数类型不符");
        }
        require(!a.has("type")||index(a.getString("type"))>=0,"未知类型");
        return store.run(db->{
            if(i>=2)return write(db,OPS[i],a,"hub");
            List<JSONObject> matches=query(db,a.optString("type",""),a.optString("q",""),a.optString("from",""),a.optString("to",""));
            JSONObject result=stats(matches);
            if(i==0){
                int start=a.optInt("offset",0),limit=a.optInt("limit",10);
                require(start>=0&&limit>=1&&limit<=20,"分页超出范围");
                start=Math.min(start,matches.size());
                result.put("items",new JSONArray(matches.subList(start,Math.min(start+limit,matches.size()))));
            }
            audit(db,"hub",OPS[i],Integer.toString(matches.size()));
            return result;
        });
    }
    JSONObject dispatch(JSONObject req)throws Exception{
        JSONObject out=new JSONObject().put("jsonrpc","2.0").put("id",req.opt("id")==null?JSONObject.NULL:req.opt("id"));
        String method=req.optString("method","");
        if(!"2.0".equals(req.optString("jsonrpc"))||method.isEmpty())
            return error(out,-32600,"Invalid request");
        if(!req.has("id"))return null;
        JSONObject result=new JSONObject();
        switch(method){
            case "initialize":
                result.put("protocolVersion","2025-06-18").put("capabilities",new JSONObject().put("tools",new JSONObject()))
                    .put("serverInfo",new JSONObject().put("name","kitty-health").put("version","0.2.0"));break;
            case "ping":break;
            case "tools/list":result=tools();break;
            case "tools/call":
                JSONObject p=req.optJSONObject("params");
                if(p==null||p.has("arguments")&&p.optJSONObject("arguments")==null)return error(out,-32602,"Invalid params");
                String name=p.optString("name","");
                int i=name.startsWith("health_")?Arrays.asList(OPS).indexOf(name.substring(7)):-1;
                String msg;
                try{msg=execute(i,p.has("arguments")?p.getJSONObject("arguments"):new JSONObject()).toString();}
                catch(Exception e){
                    msg=e.getClass()==IllegalArgumentException.class&&e.getStackTrace().length>0&&e.getStackTrace()[0].getMethodName().equals("require")?e.getMessage():"操作失败，请检查日期、参数和存储状态";
                    result.put("isError",true);
                }
                result.put("content",new JSONArray().put(new JSONObject().put("type","text").put("text",msg)));break;
            default:return error(out,-32601,"Method not found");
        }
        return out.put("result",result);
    }
    static JSONObject error(JSONObject out,int code,String message)throws Exception{
        return out.put("error",new JSONObject().put("code",code).put("message",message));
    }
}
