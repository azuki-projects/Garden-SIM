package com.azuki.gardensim;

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
 * Encrypts and persists the server-issued admin bearer session token and expiry time
 * using AndroidKeyStore AES-256-GCM so admins stay unlocked across app restarts without
 * ever storing the plaintext admin password on disk.
 */
public final class AdminSessionStore {

    private static final String PREFS_NAME = "garden_admin_session_store";
    private static final String KEY_TOKEN_CT = "token_ct";
    private static final String KEY_TOKEN_IV = "token_iv";
    private static final String KEY_EXPIRES_AT = "expires_at_ms";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "garden_admin_session_aes_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;

    private final SharedPreferences prefs;

    public static final class Session {
        public final String token;
        public final long expiresAtMs;

        public Session(String token, long expiresAtMs) {
            this.token = token;
            this.expiresAtMs = expiresAtMs;
        }
    }

    public AdminSessionStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    public void save(String token, long expiresAtMs) {
        if (token == null || token.trim().isEmpty()) {
            clear();
            return;
        }
        long exp = expiresAtMs > 0L ? expiresAtMs : (System.currentTimeMillis() + 4L * 60L * 60L * 1000L);
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(token.trim().getBytes(StandardCharsets.UTF_8));
            prefs.edit()
                    .putString(KEY_TOKEN_CT, Base64.encodeToString(ct, Base64.NO_WRAP))
                    .putString(KEY_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .putLong(KEY_EXPIRES_AT, exp)
                    .apply();
        } catch (Exception ignored) {
            clear();
        }
    }

    public Session loadValid() {
        String ctB64 = prefs.getString(KEY_TOKEN_CT, null);
        String ivB64 = prefs.getString(KEY_TOKEN_IV, null);
        long exp = prefs.getLong(KEY_EXPIRES_AT, 0L);
        if (ctB64 == null || ivB64 == null || exp <= System.currentTimeMillis()) {
            if (ctB64 != null || ivB64 != null || exp != 0L) {
                clear();
            }
            return null;
        }
        try {
            SecretKey key = getOrCreateKey();
            byte[] ct = Base64.decode(ctB64, Base64.NO_WRAP);
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            String token = new String(cipher.doFinal(ct), StandardCharsets.UTF_8).trim();
            if (token.isEmpty()) {
                clear();
                return null;
            }
            return new Session(token, exp);
        } catch (Exception ignored) {
            clear();
            return null;
        }
    }

    public void clear() {
        prefs.edit()
                .remove(KEY_TOKEN_CT)
                .remove(KEY_TOKEN_IV)
                .remove(KEY_EXPIRES_AT)
                .apply();
    }
}
