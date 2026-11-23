package fr.cinechoix;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class GoogleSession {
    private final String alias;
    private final SharedPreferences data;
    GoogleSession(Context context){this(context,"default");}
    GoogleSession(Context context,String profile){
        data=context.getSharedPreferences(Profiles.storage("google_drive",profile),Context.MODE_PRIVATE);
        alias=Profiles.storage("cinechoix_google_drive",profile);
    }
    boolean connected(){return !data.getString("refresh","").isEmpty() && data.getString("client","").equals(BuildConfig.GOOGLE_CLIENT_ID);}
    String read()throws IOException{
        if(!connected())return "";
        try{
            String[] parts=data.getString("refresh","").split(":",2);if(parts.length!=2)throw new IllegalArgumentException();
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
        }catch(Exception e){throw new IOException("Connexion Google illisible. Déconnectez-vous puis reconnectez-vous.",e);}
    }
    void save(String refresh)throws IOException{
        if(refresh.isEmpty())throw new IOException("Jeton Google manquant.");
        try{
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
            String value=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(refresh.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
            if(!data.edit().putString("refresh",value).putString("client",BuildConfig.GOOGLE_CLIENT_ID).commit()){
                clear();throw new IOException("Impossible d’enregistrer la connexion Google.");
            }
        }catch(IOException e){throw e;}catch(Exception e){throw new IOException("Impossible de protéger la connexion Google sur cet appareil.",e);}
    }
    void clear()throws IOException{if(!data.edit().clear().commit())throw new IOException("Impossible d’enregistrer la déconnexion Google.");}
    private SecretKey key()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(alias))return (SecretKey)store.getKey(alias,null);
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
}
