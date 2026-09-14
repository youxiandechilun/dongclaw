package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.avatar.mapper.AvatarResourceMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarRevisionMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarSettingsMapper;
import com.dongclaw.backend.module.avatar.model.command.AvatarSettingsUpdate;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;
import com.dongclaw.backend.module.avatar.model.record.AvatarResourceRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarUploadSettingsRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarSettingsUpdateRequest;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.model.value.AvatarUploadPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;

@Service
public class AvatarSettingsService {

    private final AvatarSettingsMapper settingsMapper;
    private final AvatarResourceMapper resourceMapper;
    private final AvatarRevisionMapper revisionMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AvatarSettingsService(
            AvatarSettingsMapper settingsMapper, AvatarResourceMapper resourceMapper,
            AvatarRevisionMapper revisionMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.settingsMapper = settingsMapper;
        this.resourceMapper = resourceMapper;
        this.revisionMapper = revisionMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional(readOnly = true)
    public AdminAvatarResponses.Settings settings() {
        final AvatarUploadSettingsRecord settings = requiredSettings();
        return response(settings, settingsMapper.findAllowedMediaTypes());
    }

    @Transactional
    public AdminAvatarResponses.Settings update(
            AvatarSettingsUpdateRequest request, AdminPrincipal principal, String ipAddress) {
        validateDimensions(request);
        final long maxFileSize = parseLong(request.maxFileSizeBytes());
        if (maxFileSize < 1_024 || maxFileSize > 10_485_760) {
            throw invalid("头像单文件大小必须在 1KB 到 10MB 之间");
        }
        final List<String> mediaTypes = new LinkedHashSet<>(request.allowedMediaTypes())
                .stream().sorted().toList();
        if (mediaTypes.size() != request.allowedMediaTypes().size()) {
            throw invalid("允许的图片类型不能重复");
        }
        final Long defaultResourceId = resolveDefaultResource(request.defaultResourceId());
        final AvatarUploadSettingsRecord current = settingsMapper.find();
        final long version = current == null ? initialVersion(request.version())
                : parseVersion(request.version());
        final AvatarSettingsUpdate update = new AvatarSettingsUpdate(
                maxFileSize, request.minWidth(), request.maxWidth(),
                request.minHeight(), request.maxHeight(), request.maxUserUploadsPerDay(),
                defaultResourceId, principal.administratorId(), version);
        final int changed = current == null ? settingsMapper.insert(update)
                : settingsMapper.update(update);
        if (changed != 1) {
            throw versionConflict();
        }
        settingsMapper.deleteAllowedMediaTypes();
        for (String mediaType : mediaTypes) {
            if (settingsMapper.insertAllowedMediaType(mediaType) != 1) {
                throw new IllegalStateException("头像允许类型写入异常");
            }
        }
        recordRevision("SETTINGS", publicIdGenerator.generate(), principal.administratorId());
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.AVATAR_SETTINGS_UPDATED,
                AdminResourceType.AVATAR_SETTINGS, "AVATAR_SETTINGS", ipAddress);
        return settings();
    }

    @Transactional(readOnly = true)
    public AvatarUploadPolicy requiredPolicy() {
        final AvatarUploadSettingsRecord settings = requiredSettings();
        final List<String> mediaTypes = settingsMapper.findAllowedMediaTypes();
        if (mediaTypes.isEmpty()) {
            throw notConfigured();
        }
        return new AvatarUploadPolicy(
                settings.maxFileSizeBytes(), settings.minWidth(), settings.maxWidth(),
                settings.minHeight(), settings.maxHeight(),
                settings.maxUserUploadsPerDay(), mediaTypes);
    }

    @Transactional(readOnly = true)
    public AvatarUploadSettingsRecord requiredSettings() {
        final AvatarUploadSettingsRecord settings = settingsMapper.find();
        if (settings == null) {
            throw notConfigured();
        }
        return settings;
    }

    private Long resolveDefaultResource(String publicId) {
        if (publicId == null) {
            return null;
        }
        final AvatarResourceRecord resource = resourceMapper.findByPublicId(publicId);
        if (resource == null || resource.status() != AvatarResourceStatus.ACTIVE) {
            throw invalid("默认头像必须是生效资源");
        }
        return resource.id();
    }

    private void validateDimensions(AvatarSettingsUpdateRequest request) {
        if (request.maxWidth() < request.minWidth()
                || request.maxHeight() < request.minHeight()) {
            throw invalid("头像最大宽高不能小于最小宽高");
        }
    }

    private long initialVersion(String value) {
        if (value == null || "0".equals(value)) {
            return 0;
        }
        throw versionConflict();
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw invalid("头像文件大小超出允许范围");
        }
    }

    private long parseVersion(String value) {
        if (value == null) {
            throw versionConflict();
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private void recordRevision(String type, String resourceId, long administratorId) {
        if (revisionMapper.insert(type, resourceId, administratorId) != 1) {
            throw new IllegalStateException("头像库版本流水写入异常");
        }
    }

    private AdminAvatarResponses.Settings response(
            AvatarUploadSettingsRecord settings, List<String> mediaTypes) {
        return new AdminAvatarResponses.Settings(
                mediaTypes, Long.toString(settings.maxFileSizeBytes()),
                settings.minWidth(), settings.maxWidth(),
                settings.minHeight(), settings.maxHeight(),
                settings.maxUserUploadsPerDay(), settings.defaultResourcePublicId(),
                Long.toString(settings.version()), settings.updatedAt());
    }

    private BusinessException notConfigured() {
        return new BusinessException(BusinessCode.AVATAR_SETTINGS_NOT_CONFIGURED,
                "头像上传限制尚未配置");
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AVATAR_UPLOAD_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "头像上传设置已经变化，请刷新后重试");
    }
}
