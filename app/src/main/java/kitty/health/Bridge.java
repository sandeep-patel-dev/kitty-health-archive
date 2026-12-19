package kitty.health;

import android.app.*;
import android.content.*;
import android.os.IBinder;
import java.util.*;
import java.security.SecureRandom;
import java.util.concurrent.*;

public final class Bridge extends Service {
    static volatile boolean running,writing;
    static volatile String state="未启动";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Loop server;
    private volatile boolean closed;
    static String token(Vault v,boolean reset)throws Exception{
        return v.transact(db->{
            if(reset||!db.has("pair")){
                byte[] random=new byte[32];
                new SecureRandom().nextBytes(random);
                db.put("pair",Base64.getUrlEncoder().withoutPadding().encodeToString(random));
            }
            return new org.json.JSONObject().put("token",db.getString("pair"));
        }).getString("token");
    }
    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||"stop".equals(intent.getAction())){
            stopSelf();return START_NOT_STICKY;
        }
        if(server!=null||writing||running||"启动中".equals(state))return START_NOT_STICKY;
        writing=intent.getBooleanExtra("write",false);
        state="启动中";
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("hub","本机连接",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Bridge.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(7,new Notification.Builder(this,"hub").setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("小猫档案 · 本机连接").setContentText(writing?"已允许读写":"仅读取")
            .setContentIntent(open).setVisibility(Notification.VISIBILITY_SECRET).setOngoing(true)
            .addAction(new Notification.Action.Builder(null,"停止",stop).build()).build());
        worker.execute(()->{
            try{
                Vault v=Vault.get(this);
                Loop next=new Loop(Loop.PORT,token(v,false),new Rpc(v::transact,writing));
                synchronized(this){
                    if(closed){next.close();return;}
                    server=next;
                    running=true;
                    state=writing?"监听中 · 可读写":"监听中 · 只读";
                }
                getMainExecutor().execute(Light::refresh);
                next.serve();
            }catch(Exception ignored){}
            getMainExecutor().execute(()->{
                if(!closed){state="启动失败，请检查端口和档案";stopSelf();}
            });
        });
        return START_NOT_STICKY;
    }
    public synchronized void onDestroy(){
        closed=true;
        if(server!=null)server.close();
        worker.shutdownNow();
        running=writing=false;
        if(!state.startsWith("启动失败"))state="未启动";
        Light.refresh();
        super.onDestroy();
    }
}
