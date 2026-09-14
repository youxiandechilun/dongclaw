package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.client.ClientTaskMediaInputMapper;
import com.dongclaw.backend.module.ai.model.request.client.ClientTaskMediaInputRequest;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputCreation;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputRecord;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;

@Service
public class ClientTaskMediaInputService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final int MAX_DIMENSION = 16_384;
    private final ClientTaskMediaInputMapper mapper;

    public ClientTaskMediaInputService(ClientTaskMediaInputMapper mapper) {
        this.mapper = mapper;
    }

    public void store(long taskId, List<ClientTaskMediaInputRequest> requests) {
        for (ClientTaskMediaInputRequest request : requests) {
            final InspectedMedia media = inspect(request);
            if (mapper.insert(new ClientTaskMediaInputCreation(
                    taskId, request.materialId(), request.fileName(), media.mimeType(),
                    media.content(), sha256(media.content()), request.sizeBytes())) != 1) {
                throw new IllegalStateException("任务媒体输入写入异常");
            }
        }
    }

    public List<ClientTaskMediaInputRecord> active(long taskId) {
        return mapper.findActiveByTaskId(taskId);
    }

    public void clear(long taskId) {
        mapper.clearByTaskId(taskId, OffsetDateTime.now(BUSINESS_ZONE));
    }

    public void copy(long sourceTaskId, long targetTaskId) {
        mapper.copyActive(sourceTaskId, targetTaskId);
    }

    private InspectedMedia inspect(ClientTaskMediaInputRequest request) {
        if (!request.mimeType().startsWith("image/")) {
            if (!request.dataBase64().isEmpty()) {
                throw invalid("音频和视频素材只保留 U 盘本地引用，不能上传媒体正文");
            }
            return new InspectedMedia(request.mimeType(), new byte[0]);
        }
        final byte[] content;
        try {
            content = Base64.getDecoder().decode(request.dataBase64());
        } catch (IllegalArgumentException exception) {
            throw invalid("参考图片不是有效的 Base64 内容");
        }
        if (content.length == 0 || content.length > MAX_BYTES
                || content.length != request.sizeBytes()) {
            throw invalid("单张参考图片必须在 1 字节到 8 MB 之间");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(
                new ByteArrayInputStream(content))) {
            if (input == null) throw invalid("参考图片内容无法识别");
            final Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid("参考图片内容无法识别");
            final ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                final String detected = mimeType(reader.getFormatName());
                if (!detected.equals(request.mimeType())) {
                    throw invalid("参考图片扩展类型与实际内容不一致");
                }
                final int width = reader.getWidth(0);
                final int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw invalid("参考图片像素尺寸超出允许范围");
                }
                return new InspectedMedia(detected, content);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw invalid("参考图片结构损坏或无法读取");
        }
    }

    private String mimeType(String formatName) {
        return switch (formatName.toUpperCase()) {
            case "PNG" -> "image/png";
            case "JPEG", "JPG" -> "image/jpeg";
            case "WEBP" -> "image/webp";
            case "GIF" -> "image/gif";
            default -> throw invalid("仅支持 PNG、JPEG、WebP 或 GIF 图片");
        };
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private record InspectedMedia(String mimeType, byte[] content) {
    }
}
