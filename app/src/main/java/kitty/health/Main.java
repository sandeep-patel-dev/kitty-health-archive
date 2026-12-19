package kitty.health;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import android.net.Uri;
import android.provider.Settings;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import static kitty.health.Book.*;

public class Main extends Activity {
    static final int INK=0xff163e3a, JADE=0xff17665d, MUTE=0xff506e68, MINT=0xffdff2e9,
        BLUSH=0xffffdfd7, PAPER=0xfff6f7f1, WHITE=Color.WHITE;
    final ExecutorService io=Executors.newSingleThreadExecutor();
    Vault vault;
    JSONObject db;
    LinearLayout body,nav;
    ScrollView scroll;
    int page=0,filter=-1,shown=20;
    String keyword="";
    YearMonth month=YearMonth.now();
    LocalDate selected;
    Handler handler=new Handler(Looper.getMainLooper());
    TextView status;
    final Runnable tick=new Runnable(){public void run(){
        if(page==2&&status!=null)status.setText(Bridge.state+"   ·   "+(Light.connected()?"状态灯已授权":"状态灯未授权"));
        handler.postDelayed(this,750);
    }};
    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    GradientDrawable bg(int color,int rad){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rad));return d;
    }
    LinearLayout box(LinearLayout parent,boolean row){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(-1,-2));
        return l;
    }
    LinearLayout card(int color){
        LinearLayout l=box(body,false);l.setBackground(bg(color,22));
        l.setPadding(dp(14),dp(12),dp(14),dp(12));
        ((LinearLayout.LayoutParams)l.getLayoutParams()).bottomMargin=dp(12);
        return l;
    }
    TextView label(LinearLayout l,String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(dp(4),dp(5),dp(4),dp(5));
        if(size>=18)v.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
    }
    TextView button(LinearLayout l,String s,int color,Runnable click){
        TextView v=label(l,s,14,color==JADE?WHITE:INK);v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(46));v.setBackground(bg(color,15));v.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(l.getOrientation()==LinearLayout.HORIZONTAL?0:-1,-2,l.getOrientation()==LinearLayout.HORIZONTAL?1:0);
        p.setMargins(dp(3),dp(4),dp(3),dp(4));v.setLayoutParams(p);
        v.setOnClickListener(x->click.run());return v;
    }
    EditText field(LinearLayout l,String title,String value){
        label(l,title,13,MUTE);
        EditText e=new EditText(this);e.setText(value);e.setTextColor(INK);e.setTextSize(16);
        e.setBackground(bg(PAPER,12));e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setMinHeight(dp(46));
        e.setSingleLine(true);l.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
    }
    Spinner picker(LinearLayout l,String[] choices,int index){
        Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,choices));
        s.setSelection(index);l.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));return s;
    }
    String val(EditText e){return e.getText().toString().trim();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    interface Work {void run()throws Exception;}
    void work(Work task,Runnable success){
        io.execute(()->{
            try{task.run();runOnUiThread(()->{if(!isDestroyed())success.run();});}
            catch(Exception e){
                String message=e instanceof IllegalArgumentException&&e.getStackTrace().length>0&&e.getStackTrace()[0].getMethodName().equals("require")?e.getMessage():"操作未完成，请检查格式、口令或存储状态";
                runOnUiThread(()->{if(!isDestroyed())toast(message);});
            }
        });
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=box(null,false);root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=box(null,false);body.setPadding(dp(16),dp(10),dp(16),dp(18));scroll.addView(body);
        nav=box(root,true);nav.setPadding(dp(10),dp(6),dp(10),dp(6));nav.setBackgroundColor(WHITE);
        setContentView(root);label(body,"正在打开加密档案…",18,INK);
    }
    public void onResume(){super.onResume();handler.post(tick);reload();}
    public void onPause(){handler.removeCallbacks(tick);super.onPause();}
    public void onDestroy(){io.shutdown();super.onDestroy();}
    void reload(){
        work(()->{vault=Vault.get(this);db=vault.snapshot();},this::render);
    }
    void go(int i){page=i;scroll.scrollTo(0,0);reload();}
    void render(){
        if(db==null)return;
        body.removeAllViews();nav.removeAllViews();
        String[] tabs={"手账","日历","连接","管理"};
        for(int i=0;i<4;i++){int n=i;button(nav,tabs[i],page==i?JADE:WHITE,()->go(n));}
        label(body,"小猫健康档案    /    "+LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd")),13,MUTE);
        label(body,new String[]{"今天过得怎么样？","周期日历","本机连接","档案管理"}[page],26,INK);
        try{
            if(page==0)home();
            if(page==1)calendar();
            if(page==2)connect();
            if(page==3)manage();
        }catch(Exception e){toast("读取档案失败，保留原始文件");}
    }
    void home()throws Exception{
        List<JSONObject> ps=periods(db);
        JSONObject active=ps.isEmpty()?null:ps.get(0);
        boolean open=active!=null&&!active.optJSONObject("data").has("end");
        LinearLayout hero=card(JADE);
        label(hero,open?"经期中  ·  "+day(active)+" 开始":active==null?"还没有经期记录":"上次经期  ·  "+day(active),19,WHITE);
        label(hero,open?"点滴出血也可以单独记在每日经况里":"一条记录可以只填你记得的部分",13,MINT);
        LinearLayout row=box(hero,true);
        button(row,open?"结束经期":"记录经期",BLUSH,()->edit(0,open?active:null,LocalDate.now(),open));
        button(row,"＋ 每日经况",MINT,()->edit(1,null,LocalDate.now(),false));
        LinearLayout quick=card(WHITE);
        label(quick,"随手记",18,INK);
        for(int i=2;i<6;i+=2){
            int n=i;LinearLayout r=box(quick,true);
            for(int t=n;t<n+2;t++){int j=t;button(r,"＋ "+LABELS[t],MINT,()->edit(j,null,LocalDate.now(),false));}
        }
        LinearLayout find=card(WHITE);
        label(find,"时间轴",19,INK);
        String[] cats=new String[7];cats[0]="全部类别";System.arraycopy(LABELS,0,cats,1,6);
        Spinner types=picker(find,cats,filter+1);
        EditText q=field(find,"搜索备注或记录内容",keyword);
        button(find,"筛选记录",MINT,()->{keyword=val(q);filter=types.getSelectedItemPosition()-1;shown=20;render();});
        List<JSONObject> list=query(db,filter<0?"":TYPES[filter],keyword,"","");
        if(list.isEmpty())label(find,"暂无记录",14,MUTE);
        display(list,false);
    }
    void display(List<JSONObject> list,boolean trash)throws Exception{
        for(int i=0;i<Math.min(shown,list.size());i++){
            JSONObject item=list.get(i);int t=index(item.getString("type"));
            LinearLayout panel=card(WHITE);
            label(panel,LABELS[t]+"   ·   "+local(item).format(DateTimeFormatter.ofPattern("MM.dd  HH:mm")),18,INK);
            label(panel,detail(item),15,MUTE);
            LinearLayout r=box(panel,true);
            if(trash)button(r,"恢复记录",MINT,()->change(item,"restore"));
            else{
                button(r,"编辑",MINT,()->edit(t,item,day(item),false));
                button(r,"历史",PAPER,()->history(item));
                button(r,"移入回收站",BLUSH,()->confirm("移入回收站？","可在管理页恢复。",()->change(item,"delete")));
            }
        }
        if(list.size()>shown)button(body,"查看更多",MINT,()->{shown+=20;render();});
    }
    ZonedDateTime local(JSONObject r){return Instant.parse(r.optString("time")).atZone(ZoneId.of(r.optString("zone")));}
    String detail(JSONObject item){
        StringBuilder b=new StringBuilder();
        JSONObject data=item.optJSONObject("data");
        for(String def:FIELDS[index(item.optString("type"))].split(" ")){
            String[] part=def.split(":");
            if(data.has(part[0]))b.append(part[1]).append("  ").append(data.optString(part[0])).append("\n");
        }
        if(!item.optString("note").isEmpty())b.append(item.optString("note")).append("\n");
        return b.append(day(item)).append("  ·  ").append(ORIGINS[Arrays.asList(SOURCES).indexOf(item.optString("source"))])
            .append("  ·  ").append(item.optString("writer").equals("hub")?"Hub":"本机").append("  v").append(item.optInt("version")).toString();
    }
    void history(JSONObject item){
        JSONArray all=db.optJSONArray("events");StringBuilder b=new StringBuilder();
        for(int i=all.length()-1;i>=0;i--){
            JSONObject r=all.optJSONObject(i);
            if(r.optString("id").equals(item.optString("id")))
                b.append(r.optString("modified")).append(r.optBoolean("deleted")?"  已删除":"").append("\n").append(detail(r)).append("\n\n");
        }
        new AlertDialog.Builder(this).setTitle("修改历史 · UTC").setMessage(b).setPositiveButton("关闭",null).show();
    }
    void confirm(String title,String msg,Runnable ok){
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->ok.run()).show();
    }
    void change(JSONObject item,String op){
        work(()->vault.transact(root->write(root,op,new JSONObject().put("key",UUID.randomUUID().toString())
            .put("id",item.getString("id")).put("version",item.getInt("version")),"local")),this::reload);
    }
    static final String[] ORIGINS={"本人陈述","医生意见","检查报告","设备记录","AI 整理"};
    void edit(int t,JSONObject old,LocalDate date,boolean finish){
        ScrollView sv=new ScrollView(this);LinearLayout l=box(null,false);sv.addView(l);
        l.setPadding(dp(18),dp(8),dp(18),dp(12));
        ZonedDateTime dt=old==null?ZonedDateTime.now().with(date).withNano(0).withSecond(0):local(old);
        String original=dt.toLocalDateTime().toString().replace('T',' ');
        EditText time=field(l,"日期和时间  ·  "+dt.getZone(),original);time.setEnabled(!finish);
        label(l,"信息来源",13,MUTE);
        Spinner source=picker(l,ORIGINS,old==null?0:Arrays.asList(SOURCES).indexOf(old.optString("source")));
        source.setEnabled(!finish);
        JSONObject data=old==null?new JSONObject():old.optJSONObject("data");
        Map<String,EditText> inputs=new LinkedHashMap<>();
        for(String pair:FIELDS[t].split(" ")){
            String[] a=pair.split(":");String k=a[0];
            String hint=k.equals("flow")?"（无 / 点滴 / 少量 / 中量 / 大量）":k.equals("pain")?"（0–10）":
                Arrays.asList("end","start","stop").contains(k)?"（YYYY-MM-DD）":"";
            inputs.put(k,field(l,a[1]+hint,finish?LocalDate.now().toString():data.optString(k,"")));
        }
        EditText note=field(l,"备注（选填）",old==null?"":old.optString("note",""));note.setSingleLine(false);note.setEnabled(!finish);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(finish?"结束经期":LABELS[t]).setView(sv)
            .setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        Button save=dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        save.setOnClickListener(v->{
            try{
                JSONObject values=new JSONObject();
                for(Map.Entry<String,EditText> x:inputs.entrySet())if(!val(x.getValue()).isEmpty())values.put(x.getKey(),val(x.getValue()));
                if(t!=0&&values.length()==0&&val(note).isEmpty()){toast("请填写一项内容");return;}
                Instant when=original.equals(val(time))?dt.toInstant():LocalDateTime.parse(val(time).replace(' ','T')).atZone(dt.getZone()).toInstant();
                JSONObject arg=new JSONObject().put("key",UUID.randomUUID().toString()).put("type",TYPES[t])
                    .put("zone",dt.getZone().getId()).put("time",when.toString()).put("data",values)
                    .put("note",val(note)).put("source",SOURCES[source.getSelectedItemPosition()]);
                if(old!=null)arg.put("id",old.getString("id")).put("version",old.getInt("version"));
                if(finish)arg.put("end",values.getString("end"));
                save.setEnabled(false);
                work(()->{
                    try{vault.transact(root->write(root,finish?"end":old==null?"add":"update",arg,"local"));}
                    finally{runOnUiThread(()->save.setEnabled(true));}
                },()->{dialog.dismiss();toast("已保存");reload();});
            }catch(Exception e){toast("请检查日期和时间，例 2001-01-01 08:30");}
        });
    }
    void calendar()throws Exception{
        LinearLayout pane=card(WHITE),top=box(pane,true);
        button(top,"上月",PAPER,()->{month=month.minusMonths(1);selected=null;render();});
        button(top,month.toString(),MINT,()->{month=YearMonth.now();selected=LocalDate.now();render();});
        button(top,"下月",PAPER,()->{month=month.plusMonths(1);selected=null;render();});
        LinearLayout week=box(pane,true);
        for(String s:new String[]{"一","二","三","四","五","六","日"})button(week,s,WHITE,()->{}).setEnabled(false);
        List<JSONObject> ps=periods(db),all=rows(db);
        Set<LocalDate> recorded=new HashSet<>();
        for(JSONObject r:all)recorded.add(day(r));
        int shift=month.atDay(1).getDayOfWeek().getValue()-1;
        for(int i=-shift;i<month.lengthOfMonth()||(i+shift)%7!=0;i++){
            if((i+shift)%7==0)week=box(pane,true);
            if(i<0||i>=month.lengthOfMonth()){button(week,"",WHITE,()->{}).setVisibility(View.INVISIBLE);continue;}
            LocalDate date=month.atDay(i+1);boolean period=false;
            for(JSONObject p:ps)if(!date.isBefore(day(p))&&!date.isAfter(LocalDate.parse(p.getJSONObject("data").optString("end",LocalDate.now().toString())))){period=true;break;}
            TextView cell=button(week,(i+1)+(recorded.contains(date)?"\n•":""),date.equals(selected)?JADE:period?BLUSH:date.equals(LocalDate.now())?MINT:WHITE,()->{selected=date;render();});
            cell.setPadding(0,0,0,0);
        }
        label(pane,"杏色为已记经期，圆点表示当天有记录",13,MUTE);
        JSONObject stats=stats(all);
        label(pane,"最近周期长度（天）  "+recent(stats.getJSONArray("cycleDays"))+"\n已结束经期（天）  "+recent(stats.getJSONArray("durationDays")),14,INK);
        if(selected!=null){
            LinearLayout group=card(WHITE);
            label(group,selected.toString(),18,INK);
            button(group,"＋ 补记这一天",MINT,()->new AlertDialog.Builder(this).setItems(LABELS,(d,i)->edit(i,null,selected,false)).show());
            display(query(db,"","",selected.toString(),selected.toString()),false);
        }
    }
    String recent(JSONArray a){
        StringJoiner j=new StringJoiner("  /  ");
        for(int i=0;i<Math.min(6,a.length());i++)j.add(a.optString(i));
        return a.length()==0?"暂无":j.toString();
    }
    void copy(String value){
        ClipData clip=ClipData.newPlainText("本机配对",value);
        PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
        clip.getDescription().setExtras(flags);
        getSystemService(ClipboardManager.class).setPrimaryClip(clip);toast("已复制，请只粘贴到可信的 Hub 中");
    }
    void launch(boolean write){
        if(Bridge.running||"启动中".equals(Bridge.state)){toast("请先停止当前服务");return;}
        try{
            startForegroundService(new Intent(this,Bridge.class).putExtra("write",write));
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},12);
        }catch(RuntimeException e){toast("无法启动，请检查系统权限");}
    }
    void toggle(LinearLayout l,String title,String key){
        SharedPreferences prefs=getSharedPreferences("light",MODE_PRIVATE);
        CheckBox c=new CheckBox(this);c.setText(title);c.setTextColor(INK);c.setChecked(prefs.getBoolean(key,false));l.addView(c);
        c.setOnCheckedChangeListener((v,b)->{prefs.edit().putBoolean(key,b).apply();Light.refresh();});
    }
    void connect(){
        LinearLayout panel=card(WHITE);
        status=label(panel,Bridge.state,16,INK);
        label(panel,"仅本机  ·  Streamable HTTP",14,MUTE);
        label(panel,Loop.URL,15,JADE);
        LinearLayout r=box(panel,true);
        button(r,"启动只读",JADE,()->launch(false));
        button(r,"启动读写",MINT,()->confirm("允许 Hub 读写？","持有令牌的本机客户端可查询、修改和移除记录。请在 Hub 逐项授权。",()->launch(true)));
        button(panel,"停止服务",BLUSH,()->stopService(new Intent(this,Bridge.class)));
        button(panel,"检测本机连接",PAPER,()->work(()->{
            if(!Bridge.running)throw new IllegalStateException();
            java.net.HttpURLConnection http=(java.net.HttpURLConnection)new java.net.URL(Loop.URL).openConnection(java.net.Proxy.NO_PROXY);
            try{
                http.setInstanceFollowRedirects(false);http.setConnectTimeout(1500);http.setReadTimeout(2000);
                http.setDoOutput(true);http.setRequestProperty("Authorization","Bearer "+Bridge.token(vault,false));
                http.setRequestProperty("Content-Type","application/json");
                byte[] b="{\"jsonrpc\":\"2.0\",\"method\":\"ping\",\"id\":1}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                http.setFixedLengthStreamingMode(b.length);
                try(java.io.OutputStream out=http.getOutputStream()){out.write(b);}
                require(http.getResponseCode()==200,"本机检测失败");
            }finally{http.disconnect();}
        },()->toast("本机 MCP 响应正常")));
        LinearLayout pair=card(WHITE);
        label(pair,"配对 Android MCP Hub",18,INK);
        label(pair,"新建服务器，复制地址。添加 Authorization 请求头，粘贴完整值。请勿发送令牌或截图。",14,MUTE);
        LinearLayout actions=box(pair,true);
        button(actions,"复制地址",MINT,()->copy(Loop.URL));
        button(actions,"复制请求头值",MINT,()->{
            String[] secret=new String[1];work(()->secret[0]=Bridge.token(vault,false),()->copy("Bearer "+secret[0]));
        });
        button(pair,"重置配对令牌",PAPER,()->confirm("重置令牌？","旧令牌失效，需要重新配对。",()->{
            if(Bridge.running||"启动中".equals(Bridge.state)){toast("请先停止服务");return;}
            work(()->Bridge.token(vault,true),()->toast("已重置"));
        }));
        LinearLayout lamp=card(WHITE);
        label(lamp,"屏幕边缘状态灯",18,INK);
        label(lamp,"可选无障碍权限，仅显示监听状态。无屏幕读取或点击操作。系统仍可能停止服务。",14,MUTE);
        toggle(lamp,"显示状态灯","enabled");toggle(lamp,"靠左显示","left");toggle(lamp,"琥珀色","gold");toggle(lamp,"半透明","dim");
        LinearLayout sizes=box(lamp,true);
        for(int px:new int[]{1,5,10})button(sizes,px+" px",MINT,()->{getSharedPreferences("light",MODE_PRIVATE).edit().putInt("size",px).apply();Light.refresh();toast("已设置 "+px+" px");});
        button(lamp,"打开系统无障碍设置",PAPER,()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    }
    void manage()throws Exception{
        LinearLayout c=card(WHITE);
        label(c,"加密备份",18,INK);
        label(c,"保留记录和修改历史，不包含配对令牌。请妥善保存口令，遗失无法找回。恢复仅限空档案。",14,MUTE);
        button(c,"导出备份",JADE,()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"Kitty-"+LocalDate.now()+".kha"),11));
        button(c,"恢复到空档案",MINT,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),12));
        JSONArray audit=db.getJSONArray("audit");
        button(c,"最近操作  ·  "+audit.length(),PAPER,()->{
            StringBuilder b=new StringBuilder();
            for(int i=audit.length()-1;i>=0;i--){
                JSONObject a=audit.optJSONObject(i);
                b.append(a.optString("at")).append("\n").append(a.optString("writer")).append("  ").append(a.optString("action")).append("\n\n");
            }
            new AlertDialog.Builder(this).setTitle("操作日志 · UTC").setMessage(b).setPositiveButton("关闭",null).show();
        });
        List<JSONObject> trash=rows(db,true);
        label(body,"回收站  ·  "+trash.size(),18,INK);display(trash,true);
    }
    protected void onActivityResult(int request,int code,Intent result){
        super.onActivityResult(request,code,result);
        if(code!=RESULT_OK||result==null||result.getData()==null||request!=11&&request!=12)return;
        Uri uri=result.getData();
        boolean save=request==11;
        LinearLayout l=box(null,false);l.setPadding(dp(18),0,dp(18),0);
        EditText pw=field(l,"备份口令（至少 12 位）","");
        pw.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText again=field(l,"再次输入","");again.setInputType(pw.getInputType());
        if(!save)l.removeViews(2,2);
        new AlertDialog.Builder(this).setTitle(save?"导出加密备份":"验证并恢复").setView(l).setNegativeButton("取消",null)
            .setPositiveButton("继续",(dialog,w)->{
                String pass=pw.getText().toString();
                if(pass.length()<12||save&&!pass.equals(again.getText().toString())){toast("口令过短或两次输入不同");return;}
                work(()->{
                    if(save){
                        byte[] bytes=Backup.exportBook(vault.snapshot(),pass);
                        try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
                    }else{
                        try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                            JSONObject restored=Backup.read(in,pass);
                            vault.transact(root->Backup.restore(root,restored));
                        }
                    }
                },()->{toast(save?"备份已导出":"已恢复");reload();});
            }).show();
    }
}
