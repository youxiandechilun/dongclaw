package com.dongclaw.backend.module.skill.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.skill.model.value.SkillPackageInspection;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
public class SkillPackageInspector {

    private static final long MAX_PACKAGE_BYTES = 16L * 1024 * 1024 - 1;
    private static final long MAX_UNCOMPRESSED_BYTES = 64L * 1024 * 1024;
    private static final int MAX_ENTRIES = 512;

    public SkillPackageInspection inspect(
            MultipartFile file,
            String algorithm,
            String publicKeyBase64,
            String signatureBase64) {
        final byte[] content = read(file);
        inspectArchive(content);
        final byte[] publicKeyBytes = decode(publicKeyBase64, "签名公钥格式无效");
        final byte[] signatureBytes = decode(signatureBase64, "签名值格式无效");
        verify(content, algorithm, publicKeyBytes, signatureBytes);
        return new SkillPackageInspection(
                content, mediaType(file), content.length,
                sha256(content), sha256(publicKeyBytes));
    }

    private byte[] read(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_PACKAGE_BYTES) {
            throw invalid("Skill 包大小必须在 1 字节至 16 MiB 以内");
        }
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw invalid("Skill 包读取失败");
        }
    }

    private void inspectArchive(byte[] content) {
        boolean manifestFound = false;
        int entryCount = 0;
        long expandedBytes = 0;
        final Set<String> names = new HashSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            final byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                final String name = safeEntryName(entry.getName());
                if (!names.add(name) || ++entryCount > MAX_ENTRIES) {
                    throw invalid("Skill 包包含重复条目或条目数量超限");
                }
                if (!entry.isDirectory()) {
                    int read;
                    while ((read = zip.read(buffer)) >= 0) {
                        expandedBytes = Math.addExact(expandedBytes, read);
                        if (expandedBytes > MAX_UNCOMPRESSED_BYTES) {
                            throw invalid("Skill 包解压后内容超过 64 MiB");
                        }
                    }
                    manifestFound |= name.equals("SKILL.md") || name.endsWith("/SKILL.md");
                }
            }
        } catch (ArithmeticException | IOException exception) {
            throw invalid("Skill 包不是可读取的 ZIP 文件");
        }
        if (!manifestFound) {
            throw invalid("Skill 包缺少 SKILL.md");
        }
    }

    private String safeEntryName(String rawName) {
        final String name = rawName.replace('\\', '/');
        if (name.isBlank() || name.startsWith("/") || name.contains(":")) {
            throw invalid("Skill 包包含不安全路径");
        }
        for (String segment : name.split("/")) {
            if (segment.equals("..") || segment.equals(".")) {
                throw invalid("Skill 包包含不安全路径");
            }
        }
        return name;
    }

    private void verify(
            byte[] content,
            String algorithm,
            byte[] publicKeyBytes,
            byte[] signatureBytes) {
        if (!"Ed25519".equals(algorithm)) {
            throw invalid("仅支持 Ed25519 Skill 包签名");
        }
        try {
            final PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(publicKeyBytes));
            final Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(content);
            if (!verifier.verify(signatureBytes)) {
                throw invalid("Skill 包签名验证失败");
            }
        } catch (GeneralSecurityException exception) {
            throw invalid("Skill 包签名验证失败");
        }
    }

    private byte[] decode(String value, String message) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw invalid(message);
        }
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private String mediaType(MultipartFile file) {
        return file.getContentType() == null || file.getContentType().isBlank()
                ? "application/octet-stream" : file.getContentType();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.SKILL_SIGNATURE_INVALID, message);
    }
}
