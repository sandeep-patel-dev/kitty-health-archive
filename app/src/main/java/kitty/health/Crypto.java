package kitty.health;

import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.nio.ByteBuffer;

final class Crypto {
    static byte[] seal(SecretKey key, byte[] bytes) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key);
        if(c.getIV().length!=12) throw new GeneralSecurityException();
        return ByteBuffer.allocate(12+bytes.length+16).put(c.getIV()).put(c.doFinal(bytes)).array();
    }
    static byte[] open(SecretKey key,byte[] b) throws Exception {
        if(b.length<28) throw new GeneralSecurityException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,b,0,12));
        return c.doFinal(b,12,b.length-12);
    }
}
