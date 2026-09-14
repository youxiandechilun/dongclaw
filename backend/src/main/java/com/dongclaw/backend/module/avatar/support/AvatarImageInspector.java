package com.dongclaw.backend.module.avatar.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.avatar.model.value.AvatarImageInspection;
import com.dongclaw.backend.module.avatar.model.value.AvatarUploadPolicy;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;

@Component
public class AvatarImageInspector {

    public AvatarImageInspection inspect(MultipartFile file, AvatarUploadPolicy policy) {
        if (file == null || file.isEmpty()) {
            throw invalid("头像文件不能为空");
        }
        if (file.getSize() > policy.maxFileSizeBytes()) {
            throw invalid("头像文件大小超过当前限制");
        }
        final byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw invalid("头像文件读取失败");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(
                new ByteArrayInputStream(content))) {
            if (input == null) {
                throw invalid("头像文件不是可识别图片");
            }
            final Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalid("头像文件不是可识别的 PNG 或 JPEG 图片");
            }
            final ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                final String mediaType = mediaType(reader.getFormatName());
                final int width = reader.getWidth(0);
                final int height = reader.getHeight(0);
                validate(policy, mediaType, width, height);
                return new AvatarImageInspection(
                        mediaType, content.length, width, height, sha256(content), content);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalid("头像图片结构损坏或无法读取");
        }
    }

    private String mediaType(String formatName) {
        return switch (formatName.toUpperCase()) {
            case "PNG" -> "image/png";
            case "JPEG", "JPG" -> "image/jpeg";
            default -> throw invalid("仅支持经内容识别的 PNG 或 JPEG 图片");
        };
    }

    private void validate(
            AvatarUploadPolicy policy, String mediaType, int width, int height) {
        if (!policy.allowedMediaTypes().contains(mediaType)) {
            throw invalid("图片类型不在当前允许范围内");
        }
        if (width < policy.minWidth() || width > policy.maxWidth()
                || height < policy.minHeight() || height > policy.maxHeight()) {
            throw invalid("头像图片宽高不符合当前限制");
        }
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AVATAR_UPLOAD_INVALID, message);
    }
}
