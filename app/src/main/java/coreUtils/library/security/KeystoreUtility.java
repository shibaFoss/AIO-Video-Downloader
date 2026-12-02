package coreUtils.library.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import coreUtils.library.process.LoggerUtils;

public final class KeystoreUtility {

  private static final LoggerUtils logger = LoggerUtils.from(KeystoreUtility.class);
  private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";
  private static final int GCM_TAG_BITS = 128;
  private static final int IV_BYTES = 12;

  private KeystoreUtility() {}

  @NonNull
  public static SecretKey getOrCreateAesKey(@NonNull String alias)
    throws GeneralSecurityException, IOException {
    logger.debug("getOrCreateAesKey", "Getting or creating AES key for alias: " + alias);
    KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
    keyStore.load(null);
    KeyStore.Entry entry = keyStore.getEntry(alias, null);
    if (entry instanceof KeyStore.SecretKeyEntry) {
      return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
    }
    KeyGenerator generator = KeyGenerator.getInstance(
      KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
    generator.init(new KeyGenParameterSpec.Builder(alias,
      KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build());
    return generator.generateKey();
  }

  @NonNull
  public static byte[] encrypt(@NonNull SecretKey key,
                               @NonNull byte[] data) throws GeneralSecurityException {
    logger.debug("encrypt", "Encrypting data, size=" + data.length);
    Cipher cipher = Cipher.getInstance(TRANSFORMATION);
    cipher.init(Cipher.ENCRYPT_MODE, key);
    byte[] iv = cipher.getIV();
    byte[] encrypted = cipher.doFinal(data);
    byte[] out = new byte[iv.length + encrypted.length];
    System.arraycopy(iv, 0, out, 0, iv.length);
    System.arraycopy(encrypted, 0, out, iv.length, encrypted.length);
    return out;
  }

  @NonNull
  public static byte[] decrypt(@NonNull SecretKey key,
                               @NonNull byte[] data) throws GeneralSecurityException {
    logger.debug("decrypt", "Decrypting data, size=" + data.length);
    byte[] iv = new byte[IV_BYTES];
    System.arraycopy(data, 0, iv, 0, IV_BYTES);
    Cipher cipher = Cipher.getInstance(TRANSFORMATION);
    cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
    byte[] encrypted = new byte[data.length - IV_BYTES];
    System.arraycopy(data, IV_BYTES, encrypted, 0, encrypted.length);
    return cipher.doFinal(encrypted);
  }
}
