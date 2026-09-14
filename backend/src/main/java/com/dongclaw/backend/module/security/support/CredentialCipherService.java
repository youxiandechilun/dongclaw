package com.dongclaw.backend.module.security.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.security.model.enums.SecurityCipherAlgorithm;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Service
public class CredentialCipherService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    private static final String KEY_VERSION = "v1";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int AUTHENTICATION_TAG_BITS = 128;

    private final String encodedMasterKey;
    private final SecureRandom secureRandom;

    public CredentialCipherService(@Value("${DONGCLAW_CREDENTIAL_MASTER_KEY:}") String encodedMasterKey) {
        this.encodedMasterKey = encodedMasterKey == null ? "" : encodedMasterKey.strip();
        this.secureRandom = new SecureRandom();
    }

    public EncryptedCredential encrypt(
            String credentialPublicId,
            SecurityCredentialPurpose purpose,
            String plaintext) {
        final byte[] keyBytes = requireKey();
        final byte[] nonce = new byte[NONCE_BYTES];
        secureRandom.nextBytes(nonce);
        try {
            final Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(keyBytes, KEY_ALGORITHM),
                    new GCMParameterSpec(AUTHENTICATION_TAG_BITS, nonce));
            cipher.updateAAD(associatedData(credentialPublicId, purpose));
            final byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return new EncryptedCredential(
                    SecurityCipherAlgorithm.AES_GCM_256,
                    KEY_VERSION,
                    nonce,
                    encrypted);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("安全凭据加密失败", exception);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }
    }

    public char[] decrypt(
            String credentialPublicId,
            SecurityCredentialPurpose purpose,
            SecurityCipherAlgorithm algorithm,
            String keyVersion,
            byte[] nonce,
            byte[] encryptedValue) {
        if (algorithm != SecurityCipherAlgorithm.AES_GCM_256 || !KEY_VERSION.equals(keyVersion)) {
            throw new IllegalStateException("安全凭据使用了当前服务不支持的加密版本");
        }
        final byte[] keyBytes = requireKey();
        try {
            final Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(keyBytes, KEY_ALGORITHM),
                    new GCMParameterSpec(AUTHENTICATION_TAG_BITS, nonce));
            cipher.updateAAD(associatedData(credentialPublicId, purpose));
            return new String(cipher.doFinal(encryptedValue), StandardCharsets.UTF_8).toCharArray();
        } catch (AEADBadTagException exception) {
            throw new IllegalStateException("安全凭据完整性校验失败", exception);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("安全凭据解密失败", exception);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }
    }

    public String keyVersion() {
        return KEY_VERSION;
    }

    private byte[] requireKey() {
        if (encodedMasterKey.isEmpty()) {
            throw new BusinessException(
                    BusinessCode.SECURITY_CREDENTIAL_MASTER_KEY_UNAVAILABLE,
                    "安全凭据主密钥尚未配置");
        }
        final byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encodedMasterKey);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    BusinessCode.SECURITY_CREDENTIAL_MASTER_KEY_UNAVAILABLE,
                    "安全凭据主密钥配置格式错误");
        }
        if (decoded.length != KEY_BYTES) {
            Arrays.fill(decoded, (byte) 0);
            throw new BusinessException(
                    BusinessCode.SECURITY_CREDENTIAL_MASTER_KEY_UNAVAILABLE,
                    "安全凭据主密钥必须是 32 字节 Base64 值");
        }
        return decoded;
    }

    private byte[] associatedData(String credentialPublicId, SecurityCredentialPurpose purpose) {
        return (credentialPublicId + "\n" + purpose.name()).getBytes(StandardCharsets.UTF_8);
    }
}
