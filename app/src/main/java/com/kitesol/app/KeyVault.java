package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * 1.9.4：接口密钥（apiKey、各免费线路的 Key）不再以明文写入 SharedPreferences，
 * 而是用 Android Keystore 里的 AES-256-GCM 密钥加密后保存（前缀 k1:）。
 * 旧版本留下的明文值仍可直接读取；下次在设置里保存后即改写为密文。
 * 极端情况下 Keystore 不可用（部分改装机），自动退回原样保存，不影响使用。
 */
public final class KeyVault {
    private static final String PREFIX = "k1:";
    private static final String ALIAS = "kitesol_vault_v1";
    private static final String TRANSFORM = "AES/GCM/NoPadding";
    /** 1.9.5：降级 / 解密失败不再无声无息，用这个标记让设置页给出提示。 */
    private static final String PREF_NOTE = "kv_note";

    private KeyVault() {}

    public static String get(Context c, String prefKey) {
        SharedPreferences sp = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(prefKey, "");
        if (raw == null || raw.isEmpty()) return "";
        if (!raw.startsWith(PREFIX)) return raw; // 旧版本明文
        try {
            String v = decrypt(raw.substring(PREFIX.length()));
            if (note(c).startsWith("decrypt")) sp.edit().remove(PREF_NOTE).apply();
            return v;
        } catch (Exception e) {
            sp.edit().putString(PREF_NOTE, "decrypt:" + prefKey).apply();
            return "";
        }
    }

    /** 密钥库状态说明："" 正常；"fallback" 只能明文保存；"decrypt:<key>" 密文解不开。 */
    public static String note(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getString(PREF_NOTE, "");
    }

    public static void set(Context c, String prefKey, String value) {
        String v = value == null ? "" : value.trim();
        SharedPreferences.Editor ed = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit();
        if (v.isEmpty()) {
            ed.remove(prefKey).apply();
            return;
        }
        try {
            ed.putString(prefKey, PREFIX + encrypt(v)).remove(PREF_NOTE).apply();
        } catch (Exception e) {
            ed.putString(prefKey, v).putString(PREF_NOTE, "fallback").apply();
        }
    }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return kg.generateKey();
    }

    private static String encrypt(String plain) throws Exception {
        Cipher c = Cipher.getInstance(TRANSFORM);
        c.init(Cipher.ENCRYPT_MODE, key());
        byte[] iv = c.getIV();
        byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[1 + iv.length + ct.length];
        out[0] = (byte) iv.length;
        System.arraycopy(iv, 0, out, 1, iv.length);
        System.arraycopy(ct, 0, out, 1 + iv.length, ct.length);
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    private static String decrypt(String b64) throws Exception {
        byte[] in = Base64.decode(b64, Base64.NO_WRAP);
        int ivLen = in[0] & 0xFF;
        byte[] iv = new byte[ivLen];
        System.arraycopy(in, 1, iv, 0, ivLen);
        Cipher c = Cipher.getInstance(TRANSFORM);
        c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        return new String(c.doFinal(in, 1 + ivLen, in.length - 1 - ivLen), StandardCharsets.UTF_8);
    }
}
