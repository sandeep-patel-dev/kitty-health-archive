package kitty.health;

import org.json.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BackupTest {
    @Test public void authenticatedPortableArchive()throws Exception{
        String pass=UUID.randomUUID().toString();
        JSONObject snapshot=Book.empty().put("pair","test-only");
        Book.write(snapshot,"add",BookTest.entry("2002-03-01"),"local");
        byte[] data=Backup.exportBook(snapshot,pass);
        JSONObject recovered=Backup.read(new ByteArrayInputStream(data),pass);
        assertFalse(recovered.has("pair"));
        JSONObject target=Book.empty().put("pair","different");
        Backup.restore(target,recovered);
        assertEquals("different",target.getString("pair"));
        assertEquals(1,Book.rows(target).size());
        assertThrows(IllegalArgumentException.class,()->Backup.restore(target,recovered));
        assertThrows(java.security.GeneralSecurityException.class,()->Backup.read(new ByteArrayInputStream(data),pass+"x"));
        data[data.length-1]^=1;
        assertThrows(java.security.GeneralSecurityException.class,()->Backup.read(new ByteArrayInputStream(data),pass));
    }
}
