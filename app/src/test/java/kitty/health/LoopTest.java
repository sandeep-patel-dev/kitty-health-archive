package kitty.health;

import java.net.*;
import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static java.nio.charset.StandardCharsets.*;

public class LoopTest {
    final String token=UUID.randomUUID().toString();
    String post(Loop s,String key,String body,String extra)throws Exception{
        try(Socket client=new Socket("127.0.0.1",s.port())){
            client.setSoTimeout(3500);
            byte[] b=body.getBytes(UTF_8);
            client.getOutputStream().write(("POST /mcp HTTP/1.1\r\nHost: 127.0.0.1:"+s.port()+"\r\nAuthorization: Bearer "+key+"\r\n"+extra+"Content-Type: application/json; charset=utf-8\r\nContent-Length: "+b.length+"\r\n\r\n").getBytes(US_ASCII));
            client.getOutputStream().write(b);
            return new String(client.getInputStream().readAllBytes(),UTF_8);
        }
    }
    @Test public void loopback()throws Exception{
        JSONObject db=Book.empty();
        try(Loop s=new Loop(0,token,new Rpc(action->action.apply(db),true))){
            new Thread(s::serve).start();
            String request="{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}";
            assertTrue(post(s,"invalid",request,"").contains("401 Unauthorized"));
            assertTrue(post(s,token,request,"Origin: https://example.invalid\r\n").contains("403 Forbidden"));
            assertTrue(post(s,token,request,"").contains("2025-06-18"));
            assertTrue(post(s,token,request.replace("initialize","tools/list"),"").contains("health_end"));
            assertTrue(post(s,token,"{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}","").contains("202 Accepted"));
            JSONObject call=new JSONObject(request).put("method","tools/call");
            JSONObject params=new JSONObject().put("name","health_add").put("arguments",BookTest.entry("2001-01-02").put("note","合成记录"));
            call.put("params",params);
            assertTrue(post(s,token,call.toString(),"").contains("version"));
            params.put("name","health_list").put("arguments",new JSONObject());
            assertTrue(post(s,token,call.toString(),"").contains("合成记录"));
            assertEquals(2,db.getJSONArray("audit").length());
        }
    }
    @Test public void permissions()throws Exception{
        JSONObject db=Book.empty();
        Rpc r=new Rpc(action->action.apply(db),false);
        assertEquals(2,r.tools().getJSONArray("tools").length());
        assertThrows(IllegalArgumentException.class,()->r.execute(2,BookTest.entry("2001-01-02")));
        assertThrows(IllegalArgumentException.class,()->r.execute(0,new JSONObject().put("limit",21)));
        Rpc w=new Rpc(action->action.apply(db),true);
        JSONObject id=w.execute(2,BookTest.entry("2001-01-02"));
        JSONObject del=w.execute(5,id.put("key","delete_it"));
        assertEquals(0,Book.rows(db).size());
        Book.write(db,"restore",del.put("key","undo_del"),"local");
        assertEquals(1,Book.rows(db).size());
    }

    @Test public void editAndClosePeriod()throws Exception{
        JSONObject db=Book.empty();
        Rpc w=new Rpc(action->action.apply(db),true);
        JSONObject input=BookTest.entry("2002-01-01");
        JSONObject receipt=w.execute(2,input);
        JSONObject edit=new JSONObject(input.toString());
        edit.remove("type");
        edit.put("id",receipt.getString("id")).put("version",1).put("key","changed_1").put("note","synthetic");
        assertEquals(2,w.execute(3,edit).getInt("version"));
        assertThrows(IllegalArgumentException.class,()->w.execute(3,edit.put("key","changed_2")));
        JSONObject close=new JSONObject().put("key","finish_02").put("version",2)
            .put("id",receipt.getString("id")).put("end","2002-01-04");
        assertEquals(3,w.execute(4,close).getInt("version"));
        assertEquals(3,w.execute(1,new JSONObject()).getJSONArray("durationDays").getInt(0));
        assertThrows(IllegalArgumentException.class,()->w.execute(2,BookTest.entry("2002-01-10").put("bad","unknown")));
        Book.check(db);
    }
}
