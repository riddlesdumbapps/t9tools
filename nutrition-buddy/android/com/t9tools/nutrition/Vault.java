package com.t9tools.nutrition;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the Gemini key encrypted, the same way as in Sidekick. The secret that unlocks them is made by the phone's own key store and can't be copied off it. */
final class Vault {
    private static final String NAME = "nutrition"; private final SharedPreferences p;
    Vault(Context c) { p = c.getSharedPreferences("vault", Context.MODE_PRIVATE); }
    private static SecretKey secret() throws Exception {
        KeyStore s = KeyStore.getInstance("AndroidKeyStore"); s.load(null); if (s.containsAlias(NAME)) return (SecretKey) s.getKey(NAME, null);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()); return g.generateKey();
    }
    /** Empty when there is none, or when it can't be read any more. */
    String get(int i) {
        String v = p.getString("k" + i, null); if (v == null) return "";
        try { byte[] b = Base64.decode(v, Base64.NO_WRAP); Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, secret(), new GCMParameterSpec(128, b, 0, 12)); return new String(c.doFinal(b, 12, b.length - 12), "UTF-8"); } catch (Exception e) { return ""; }
    }
    boolean put(int i, String key) {
        if (key.isEmpty()) return p.edit().remove("k" + i).commit();
        try { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, secret()); byte[] iv = c.getIV(), e = c.doFinal(key.getBytes("UTF-8")), b = new byte[12 + e.length]; if (iv.length != 12) return false; System.arraycopy(iv, 0, b, 0, 12); System.arraycopy(e, 0, b, 12, e.length); return p.edit().putString("k" + i, Base64.encodeToString(b, Base64.NO_WRAP)).commit(); } catch (Exception e) { return false; }
    }
}
