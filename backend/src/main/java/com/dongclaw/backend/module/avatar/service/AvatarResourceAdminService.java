package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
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
import com.dongclaw.backend.module.avatar.model.command.AvatarResourceCreation;
import com.dongclaw.backend.module.avatar.model.command.AvatarResourceUpdate;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceSource;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;
import com.dongclaw.backend.module.avatar.model.record.AvatarContentRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarResourceRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarUploadSettingsRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarResourceUpdateRequest;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.model.value.AvatarImageInspection;
import com.dongclaw.backend.module.avatar.model.value.AvatarUploadPolicy;
import com.dongclaw.backend.module.avatar.support.AvatarImageInspector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class AvatarResourceAdminService {

    private static final AvatarUploadPolicy ADMIN_IMAGE_POLICY = new AvatarUploadPolicy(
            10L * 1024 * 1024, 32, 4096, 32, 4096, 0,
            List.of("image/png", "image/jpeg"));

    private final AvatarResourceMapper resourceMapper;
    private final AvatarSettingsMapper settingsMapper;
    private final AvatarRevisionMapper revisionMapper;
    private final AvatarImageInspector imageInspector;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AvatarResourceAdminService(
            AvatarResourceMapper resourceMapper,
            AvatarSettingsMapper settingsMapper,
            AvatarRevisionMapper revisionMapper,
            AvatarImageInspector imageInspector,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.resourceMapper = resourceMapper;
        this.settingsMapper = settingsMapper;
        this.revisionMapper = revisionMapper;
        this.imageInspector = imageInspector;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminAvatarResponses.Resource> page(PageQuery query) {
        final long total = resourceMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(resourceMapper.page(query).stream()
                        .map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public AdminAvatarResponses.Resource upload(
            String label, int sortOrder, MultipartFile file,
            AdminPrincipal principal, String ipAddress) {
        final AvatarImageInspection image = imageInspector.inspect(file, ADMIN_IMAGE_POLICY);
        final String publicId = publicIdGenerator.generate();
        if (resourceMapper.insert(new AvatarResourceCreation(
                publicId, null, null, AvatarResourceSource.ADMIN_UPLOAD,
                requiredLabel(label), image.mediaType(), image.byteSize(),
                image.width(), image.height(), image.sha256(), image.content(),
                AvatarResourceStatus.ACTIVE, sortOrder, principal.administratorId())) != 1) {
            throw new IllegalStateException("头像资源写入异常");
        }
        recordRevision(publicId, principal.administratorId());
        record(principal, AdminOperationEventType.AVATAR_RESOURCE_UPLOADED,
                publicId, ipAddress);
        return response(required(publicId));
    }

    @Transactional
    public AdminAvatarResponses.Resource update(
            String avatarId, AvatarResourceUpdateRequest request,
            AdminPrincipal principal, String ipAddress) {
        final AvatarResourceRecord current = requiredForUpdate(avatarId);
        if (current.status() == AvatarResourceStatus.PENDING_REVIEW
                || current.status() == AvatarResourceStatus.REJECTED) {
            throw invalid("待审或已驳回头像不能通过资源编辑接口启用");
        }
        final Long groupId = current.groupId();
        final AvatarResourceStatus status = request.enabled()
                ? AvatarResourceStatus.ACTIVE : AvatarResourceStatus.DISABLED;
        final AvatarUploadSettingsRecord settings = settingsMapper.find();
        if (status == AvatarResourceStatus.DISABLED
                && settings != null
                && settings.defaultResourceId() != null
                && settings.defaultResourceId() == current.id()) {
            throw invalid("默认头像不能停用，请先修改上传设置");
        }
        if (resourceMapper.update(new AvatarResourceUpdate(
                current.id(), groupId, request.label().strip(), request.sortOrder(),
                status, parseVersion(request.version()))) != 1) {
            throw versionConflict("头像资源已经变化，请刷新后重试");
        }
        recordRevision(avatarId, principal.administratorId());
        record(principal, AdminOperationEventType.AVATAR_RESOURCE_UPDATED,
                avatarId, ipAddress);
        return response(required(avatarId));
    }

    @Transactional
    public void delete(String avatarId, AdminPrincipal principal, String ipAddress) {
        final AvatarResourceRecord current = requiredForUpdate(avatarId);
        final AvatarUploadSettingsRecord settings = settingsMapper.find();
        if (settings != null && settings.defaultResourceId() != null
                && settings.defaultResourceId() == current.id()) {
            throw invalid("默认头像不能删除，请先修改上传设置");
        }
        if (resourceMapper.softDelete(current.id(), current.version()) != 1) {
            throw versionConflict("头像资源已经变化，请刷新后重试");
        }
        recordRevision(avatarId, principal.administratorId());
        record(principal, AdminOperationEventType.AVATAR_RESOURCE_DELETED,
                avatarId, ipAddress);
    }

    @Transactional(readOnly = true)
    public AvatarContentRecord content(String avatarId) {
        final AvatarContentRecord content = resourceMapper.findAdministrativeContent(avatarId);
        if (content == null) {
            throw notFound();
        }
        return content;
    }

    private AvatarResourceRecord required(String avatarId) {
        final AvatarResourceRecord resource = resourceMapper.findByPublicId(avatarId);
        if (resource == null || resource.status() == AvatarResourceStatus.DELETED) {
            throw notFound();
        }
        return resource;
    }

    private AvatarResourceRecord requiredForUpdate(String avatarId) {
        final AvatarResourceRecord resource = resourceMapper.findByPublicIdForUpdate(avatarId);
        if (resource == null || resource.status() == AvatarResourceStatus.DELETED) {
            throw notFound();
        }
        return resource;
    }

    private String requiredLabel(String value) {
        if (value == null || value.isBlank() || value.strip().length() > 100) {
            throw invalid("头像标签长度必须在 1 到 100 之间");
        }
        return value.strip();
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException | NullPointerException exception) {
            throw versionConflict("版本号无效，请刷新后重试");
        }
    }

    private void recordRevision(String resourceId, long administratorId) {
        if (revisionMapper.insert("RESOURCE", resourceId, administratorId) != 1) {
            throw new IllegalStateException("头像库版本流水写入异常");
        }
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String resourceId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AVATAR_RESOURCE,
                resourceId, ipAddress);
    }

    private AdminAvatarResponses.Resource response(AvatarResourceRecord resource) {
        return new AdminAvatarResponses.Resource(
                resource.publicId(), resource.groupPublicId(), resource.groupLabel(),
                resource.source(), resource.label(), administrativeUrl(resource.publicId()),
                resource.mediaType(), Long.toString(resource.byteSize()),
                resource.width(), resource.height(), resource.status(), resource.sortOrder(),
                Long.toString(resource.resourceVersion()), Long.toString(resource.version()),
                resource.createdAt(), resource.updatedAt());
    }

    private String administrativeUrl(String avatarId) {
        return "/api/admin/v1/avatar-library/" + avatarId + "/content";
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.AVATAR_RESOURCE_NOT_FOUND,
                "头像资源不存在");
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AVATAR_UPLOAD_INVALID, message);
    }

    private BusinessException versionConflict(String message) {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, message);
    }
}
