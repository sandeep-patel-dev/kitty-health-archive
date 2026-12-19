package kitty.health;

import javax.crypto.*;
import javax.crypto.spec.*;
import java.util.*;
import java.io.*;
import org.json.*;
import java.security.SecureRandom;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Backup {
    private static final byte[] MAGIC="KHA1".getBytes(UTF_8);
    static SecretKey key(String pass,byte[] salt)throws Exception{
        Book.require(pass.length()>=12,"备份口令过短");
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,600000,256);
        try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally{spec.clearPassword();}
    }
    static byte[] exportBook(JSONObject snapshot,String pass)throws Exception{
        snapshot.remove("pair");
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(MAGIC);out.write(salt);out.write(Crypto.seal(key(pass,salt),snapshot.toString().getBytes(UTF_8)));
        return out.toByteArray();
    }
    static JSONObject read(InputStream stream,String pass)throws Exception{
        DataInputStream input=new DataInputStream(stream);
        byte[] head=new byte[4],salt=new byte[16];input.readFully(head);input.readFully(salt);
        if(!Arrays.equals(head,MAGIC))throw new IOException();
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];
        int n;
        while((n=input.read(buf))!=-1){out.write(buf,0,n);if(out.size()>8000028)throw new IOException();}
        JSONObject db=new JSONObject(new String(Crypto.open(key(pass,salt),out.toByteArray()),UTF_8));
        Book.check(db);return db;
    }
    static JSONObject restore(JSONObject root,JSONObject db)throws Exception{
        Book.require(root.getJSONArray("events").length()==0,"仅空档案可以恢复，现有数据已保留");
        for(String k:new String[]{"events","audit","keys"})root.put(k,db.get(k));
        Book.audit(root,"local","restore_backup","ok");
        return new JSONObject();
    }
}
