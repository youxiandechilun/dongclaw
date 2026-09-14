package com.dongclaw.backend.module.skill.support;

import com.dongclaw.backend.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.Base64;
import java.util.HexFormat;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SkillPackageInspectorTest {

    private final SkillPackageInspector inspector = new SkillPackageInspector();

    @Test
    void shouldVerifyRealEd25519SignatureAndDigests() throws Exception {
        final byte[] archive = archive("SKILL.md", "# 安全 Skill");
        final SignedPackage signed = sign(archive);

        final var inspection = inspect(signed, "Ed25519");

        assertThat(inspection.content()).isEqualTo(archive);
        assertThat(inspection.sha256()).isEqualTo(sha256(archive));
        assertThat(inspection.signingKeyFingerprint())
                .isEqualTo(sha256(signed.keyPair().getPublic().getEncoded()));
    }

    @Test
    void shouldRejectTamperedPackageAndUnsupportedAlgorithm() throws Exception {
        final SignedPackage signed = sign(archive("SKILL.md", "# 原内容"));
        final byte[] tampered = archive("SKILL.md", "# 被修改的内容");

        assertThatThrownBy(() -> inspector.inspect(
                file(tampered), "Ed25519", signed.publicKey(), signed.signature()))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Skill 包签名验证失败");
        assertThatThrownBy(() -> inspect(signed, "SHA256withRSA"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("仅支持 Ed25519 Skill 包签名");
    }

    @Test
    void shouldRejectMissingManifestAndUnsafePath() throws Exception {
        assertInvalidArchive(archive("README.md", "说明"), "Skill 包缺少 SKILL.md");
        assertInvalidArchive(archive("../SKILL.md", "越界"), "Skill 包包含不安全路径");
        assertInvalidArchive(archive("C:/SKILL.md", "盘符"), "Skill 包包含不安全路径");
    }

    @Test
    void shouldRejectDuplicateEntriesAndTooManyEntries() throws Exception {
        assertInvalidArchive(rawStoredArchive("SKILL.md", "SKILL.md"),
                "Skill 包包含重复条目或条目数量超限");

        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            for (int index = 0; index < 513; index++) {
                zip.putNextEntry(new ZipEntry(index == 0 ? "SKILL.md" : "entry-" + index));
                zip.closeEntry();
            }
            zip.finish();
            assertInvalidArchive(output.toByteArray(),
                    "Skill 包包含重复条目或条目数量超限");
        }
    }

    @Test
    void shouldRejectExpandedAndOriginalSizeLimits() throws Exception {
        final byte[] expandedArchive;
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("SKILL.md"));
            final byte[] block = new byte[8192];
            for (int index = 0; index <= 8192; index++) {
                zip.write(block);
            }
            zip.closeEntry();
            zip.finish();
            expandedArchive = output.toByteArray();
        }
        assertInvalidArchive(expandedArchive, "Skill 包解压后内容超过 64 MiB");

        final byte[] oversized = new byte[16 * 1024 * 1024];
        assertThatThrownBy(() -> inspector.inspect(
                file(oversized), "Ed25519", "unused", "unused"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Skill 包大小必须在 1 字节至 16 MiB 以内");
    }

    private void assertInvalidArchive(byte[] content, String expectedMessage)
            throws GeneralSecurityException {
        final SignedPackage signed = sign(content);
        assertThatThrownBy(() -> inspect(signed, "Ed25519"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(expectedMessage);
    }

    private com.dongclaw.backend.module.skill.model.value.SkillPackageInspection inspect(
            SignedPackage signed, String algorithm) {
        return inspector.inspect(
                file(signed.content()), algorithm, signed.publicKey(), signed.signature());
    }

    private MockMultipartFile file(byte[] content) {
        return new MockMultipartFile(
                "file", "skill.zip", "application/zip", content);
    }

    private SignedPackage sign(byte[] content) throws GeneralSecurityException {
        final KeyPair keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        final Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(keyPair.getPrivate());
        signer.update(content);
        return new SignedPackage(
                content,
                Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()),
                Base64.getEncoder().encodeToString(signer.sign()),
                keyPair);
    }

    private byte[] archive(String name, String content) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        }
    }

    private byte[] rawStoredArchive(String... names) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] content = "content".getBytes(StandardCharsets.UTF_8);
        final CRC32 crc = new CRC32();
        crc.update(content);
        for (String name : names) {
            final byte[] encodedName = name.getBytes(StandardCharsets.UTF_8);
            littleEndian(output, 0x04034b50, 4);
            littleEndian(output, 20, 2);
            littleEndian(output, 0, 2);
            littleEndian(output, 0, 2);
            littleEndian(output, 0, 2);
            littleEndian(output, 0, 2);
            littleEndian(output, crc.getValue(), 4);
            littleEndian(output, content.length, 4);
            littleEndian(output, content.length, 4);
            littleEndian(output, encodedName.length, 2);
            littleEndian(output, 0, 2);
            output.write(encodedName);
            output.write(content);
        }
        return output.toByteArray();
    }

    private void littleEndian(ByteArrayOutputStream output, long value, int bytes) {
        for (int index = 0; index < bytes; index++) {
            output.write((int) (value >>> (index * 8)) & 0xff);
        }
    }

    private String sha256(byte[] content) throws GeneralSecurityException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }

    private record SignedPackage(
            byte[] content, String publicKey, String signature, KeyPair keyPair) {
    }
}
