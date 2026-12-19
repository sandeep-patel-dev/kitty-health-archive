package kitty.health;

import android.content.Context;
import android.security.keystore.*;
import android.util.AtomicFile;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Vault {
    private static Vault instance;
    static synchronized Vault get(Context context) throws Exception {
        if(instance==null) instance=new Vault(context);
        return instance;
    }
    private final AtomicFile file;
    private final SecretKey key;
    private JSONObject root;
    private Vault(Context context) throws Exception {
        file=new AtomicFile(new File(context.getNoBackupFilesDir(),"archive.kha"));
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        String alias="kitty.v1";
        byte[] bytes=null;
        try {bytes=file.readFully();}
        catch(FileNotFoundException e){if(file.getBaseFile().exists()) throw e;}
        if(!ks.containsAlias(alias)){
            if(bytes!=null) throw new IOException();
            KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
            g.generateKey();
        }
        key=(SecretKey)ks.getKey(alias,null);
        root=bytes==null?Book.empty():new JSONObject(new String(Crypto.open(key,bytes),UTF_8));
        Book.check(root);
    }
    synchronized JSONObject snapshot() throws Exception {return new JSONObject(root.toString());}
    interface Action { JSONObject apply(JSONObject db) throws Exception; }
    synchronized JSONObject transact(Action action) throws Exception {
        JSONObject next=snapshot();
        JSONObject result=action.apply(next);
        byte[] data=next.toString().getBytes(UTF_8);
        if(data.length>8000000) throw new IOException();
        byte[] out=Crypto.seal(key,data);
        FileOutputStream stream=file.startWrite();
        try {stream.write(out);file.finishWrite(stream);}
        catch(Exception e){file.failWrite(stream);throw e;}
        root=next;
        return result;
    }
}
