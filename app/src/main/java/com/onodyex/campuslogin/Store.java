package com.onodyex.campuslogin;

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
 * 账号配置：密码用 Android Keystore 的 AES-GCM 加密后再存 SharedPreferences。
 */
public final class Store {

    private static final String PREFS = "campus_login";
    private static final String KEY_ALIAS = "campus_login_key";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";

    private final SharedPreferences prefs;

    public Store(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getAccount() {
        return prefs.getString("account", "");
    }

    public String getSuffix() {
        return prefs.getString("suffix", "");
    }

    public boolean getRemember() {
        return prefs.getBoolean("remember", true);
    }

    public boolean getAutoLogin() {
        return prefs.getBoolean("auto_login", true);
    }

    public boolean getAutoFinish() {
        return prefs.getBoolean("auto_finish", true);
    }

    public void setAutoOptions(boolean autoLogin, boolean autoFinish) {
        prefs.edit()
                .putBoolean("auto_login", autoLogin)
                .putBoolean("auto_finish", autoFinish)
                .apply();
    }

    public String getPortal() {
        String s = prefs.getString("portal", "");
        return s.isEmpty() ? Portal.DEFAULT_IP : s;
    }

    public String getPassword() {
        String data = prefs.getString("password", "");
        if (data.isEmpty()) {
            return "";
        }
        try {
            return decrypt(data);
        } catch (Exception e) {
            return "";
        }
    }

    public void save(String account, String suffix, String password, boolean remember, String portal) {
        SharedPreferences.Editor e = prefs.edit();
        e.putString("account", account);
        e.putString("suffix", suffix);
        e.putBoolean("remember", remember);
        e.putString("portal", portal);
        if (remember && !password.isEmpty()) {
            try {
                e.putString("password", encrypt(password));
            } catch (Exception ex) {
                e.remove("password");
            }
        } else {
            e.remove("password");
        }
        e.apply();
    }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    private static String encrypt(String plain) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] iv = cipher.getIV();
        byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[iv.length + body.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(body, 0, all, iv.length, body.length);
        return Base64.encodeToString(all, Base64.NO_WRAP);
    }

    private static String decrypt(String data) throws Exception {
        byte[] all = Base64.decode(data, Base64.NO_WRAP);
        byte[] iv = new byte[12];
        System.arraycopy(all, 0, iv, 0, 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        byte[] plain = cipher.doFinal(all, 12, all.length - 12);
        return new String(plain, StandardCharsets.UTF_8);
    }
}
