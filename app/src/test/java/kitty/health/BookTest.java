package kitty.health;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import javax.crypto.KeyGenerator;

public class BookTest {
    static JSONObject entry(String date)throws Exception {
        return new JSONObject().put("type","period").put("time",date+"T23:30:00Z")
            .put("zone","Asia/Tokyo").put("data",new JSONObject()).put("note","").put("source","self").put("key",date);
    }
    @Test public void periodAndRetry()throws Exception{
        JSONObject db=Book.empty(),a=entry("2001-01-01");
        JSONObject x=Book.write(db,"add",a,"local");
        assertEquals(x,Book.write(db,"add",a,"local"));
        assertEquals(1,db.getJSONArray("events").length());
        JSONObject end=new JSONObject(x.toString()).put("key","finish_01").put("end","2001-01-04");
        Book.write(db,"end",end,"local");
        Book.write(db,"add",entry("2001-01-30"),"local");
        JSONObject stats=Book.stats(Book.rows(db));
        assertEquals("[3]",stats.getJSONArray("durationDays").toString());
        assertEquals("[29]",stats.getJSONArray("cycleDays").toString());
        assertThrows(IllegalArgumentException.class,()->Book.write(db,"delete",end.put("key","delete_01"),"local"));
        Book.check(db);
    }
    @Test public void unknownAndInvalid()throws Exception{
        JSONObject a=entry("2002-02-01").put("type","daily");
        Book.validate(a);
        assertFalse(a.getJSONObject("data").has("flow"));
        a.getJSONObject("data").put("pain","11");
        assertThrows(IllegalArgumentException.class,()->Book.validate(a));
    }
    @Test public void tamperFails()throws Exception{
        var key=KeyGenerator.getInstance("AES").generateKey();
        byte[] b=Crypto.seal(key,new byte[]{1,2});
        assertArrayEquals(new byte[]{1,2},Crypto.open(key,b));
        b[12]^=1;
        assertThrows(java.security.GeneralSecurityException.class,()->Crypto.open(key,b));
    }
    @Test public void timeline()throws Exception{
        var db=Book.empty();
        for(int i=2;i<Book.TYPES.length;i++){
            var r=entry("2004-03-0"+i).put("type",Book.TYPES[i]);
            r.getJSONObject("data").put(i==4?"food":i==5?"mood":"name","Example");
            Book.write(db,"add",r,"local");
        }
        assertEquals(4,Book.rows(db).size());
        assertEquals(1,Book.query(db,"food","example","2004-03-05","2004-03-05").size());
    }
}
