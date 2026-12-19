package kitty.health;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;
import org.json.*;
import static java.nio.charset.StandardCharsets.*;

final class Loop implements Closeable {
    static final int PORT=18765;
    static final String URL="http://127.0.0.1:"+PORT+"/mcp";
    private final ServerSocket listener;
    private final Rpc rpc;
    private final byte[] auth;
    private final ExecutorService pool=new ThreadPoolExecutor(2,4,20,TimeUnit.SECONDS,new SynchronousQueue<>());
    private final Set<Socket> clients=ConcurrentHashMap.newKeySet();
    Loop(int port,String token,Rpc rpc)throws IOException{
        if(token.length()<32)throw new IOException();
        auth=("Bearer "+token).getBytes(US_ASCII);
        this.rpc=rpc;
        listener=new ServerSocket(port,8,InetAddress.getByName("127.0.0.1"));
    }
    int port(){return listener.getLocalPort();}
    void serve(){
        while(!listener.isClosed()){
            try{
                Socket s=listener.accept();
                clients.add(s);
                try{pool.execute(()->{
                    try(Socket socket=s){handle(socket);}
                    catch(Exception ignored){}
                    finally{clients.remove(s);}
                });}catch(RejectedExecutionException full){clients.remove(s);s.close();}
            }catch(IOException e){break;}
        }
    }
    public void close(){
        try{listener.close();}catch(IOException ignored){}
        pool.shutdownNow();
        for(Socket s:clients)try{s.close();}catch(IOException ignored){}
    }
    static String line(InputStream in)throws IOException{
        StringBuilder b=new StringBuilder();
        while(b.length()<4096){
            int ch=in.read();
            if(ch=='\r'&&in.read()=='\n')return b.toString();
            if(ch<32||ch>126)throw new IOException();
            b.append((char)ch);
        }
        throw new IOException();
    }
    static void send(OutputStream out,String status,String body)throws IOException{
        byte[] data=body.getBytes(UTF_8);
        String headers="HTTP/1.1 "+status+"\r\nContent-Type: application/json; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: "+data.length+"\r\n\r\n";
        out.write(headers.getBytes(US_ASCII));out.write(data);out.flush();
    }
    void handle(Socket socket)throws Exception{
        socket.setSoTimeout(3000);
        InputStream in=new BufferedInputStream(socket.getInputStream());
        OutputStream out=socket.getOutputStream();
        String target=line(in);
        Map<String,String> h=new HashMap<>();
        for(String l=line(in);!l.isEmpty();l=line(in)){
            int n=l.indexOf(':');
            if(n<1||h.size()>=40||h.put(l.substring(0,n).toLowerCase(Locale.ROOT),l.substring(n+1).trim())!=null){
                send(out,"400 Bad Request","");return;
            }
        }
        if(h.containsKey("origin")||!("127.0.0.1:"+port()).equals(h.get("host"))){
            send(out,"403 Forbidden","");return;
        }
        if(!MessageDigest.isEqual(auth,h.getOrDefault("authorization","").getBytes(US_ASCII))){
            send(out,"401 Unauthorized","");return;
        }
        if(!target.equals("POST /mcp HTTP/1.1")){send(out,"405 Method Not Allowed","");return;}
        if(h.containsKey("transfer-encoding")||!h.getOrDefault("content-type","").split(";")[0].trim().equalsIgnoreCase("application/json")){
            send(out,"415 Unsupported Media Type","");return;
        }
        int n;
        try{n=Integer.parseInt(h.getOrDefault("content-length",""));}
        catch(NumberFormatException e){send(out,"411 Length Required","");return;}
        if(n<1||n>32768){send(out,"413 Content Too Large","");return;}
        byte[] buf=new byte[n];new DataInputStream(in).readFully(buf);
        if(listener.isClosed())return;
        try{
            String body=new String(buf,UTF_8);
            int depth=0;boolean quoted=false;
            for(int i=0;i<body.length();i++){
                char c=body.charAt(i);
                if(quoted&&c=='\\'){i++;continue;}
                if(c=='"')quoted=!quoted;
                if(!quoted){
                    if(c=='{'||c=='[')depth++;
                    if(c=='}'||c==']')depth--;
                    if(depth<0||depth>16||c=='\''||c=='/'||c=='#')throw new JSONException("invalid");
                }
            }
            JSONObject response=rpc.dispatch(new JSONObject(body));
            if(response==null)send(out,"202 Accepted","");
            else send(out,"200 OK",response.toString());
        }catch(JSONException ex){send(out,"400 Bad Request","");}
    }
}
