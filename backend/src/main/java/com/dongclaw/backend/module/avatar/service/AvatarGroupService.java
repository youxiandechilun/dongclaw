package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.avatar.mapper.AvatarGroupMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarRevisionMapper;
import com.dongclaw.backend.module.avatar.model.command.AvatarGroupCreation;
import com.dongclaw.backend.module.avatar.model.command.AvatarGroupUpdate;
import com.dongclaw.backend.module.avatar.model.enums.AvatarGroupStatus;
import com.dongclaw.backend.module.avatar.model.record.AvatarGroupRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarGroupBatchUpdateRequest;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AvatarGroupService {

    private final AvatarGroupMapper groupMapper;
    private final AvatarRevisionMapper revisionMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AvatarGroupService(
            AvatarGroupMapper groupMapper,
            AvatarRevisionMapper revisionMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.groupMapper = groupMapper;
        this.revisionMapper = revisionMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional(readOnly = true)
    public List<AdminAvatarResponses.Group> groups() {
        return groupMapper.listAll().stream().map(this::response).toList();
    }

    @Transactional
    public List<AdminAvatarResponses.Group> update(
            AvatarGroupBatchUpdateRequest request, AdminPrincipal principal, String ipAddress) {
        validate(request.groups());
        for (AvatarGroupBatchUpdateRequest.Item item : request.groups()) {
            final AvatarGroupStatus status = item.enabled()
                    ? AvatarGroupStatus.ACTIVE : AvatarGroupStatus.DISABLED;
            final String resourceId = item.groupId() == null
                    ? create(item, status, principal.administratorId())
                    : change(item, status, principal.administratorId());
            recordRevision(resourceId, principal.administratorId());
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.AVATAR_GROUPS_UPDATED,
                AdminResourceType.AVATAR_GROUP, "AVATAR_GROUPS", ipAddress);
        return groups();
    }

    @Transactional(readOnly = true)
    public AvatarGroupRecord requiredActive(String groupId) {
        final AvatarGroupRecord group = required(groupId);
        if (group.status() != AvatarGroupStatus.ACTIVE) {
            throw invalid("头像资源只能绑定生效分组");
        }
        return group;
    }

    private String create(
            AvatarGroupBatchUpdateRequest.Item item,
            AvatarGroupStatus status,
            long administratorId) {
        if (item.version() != null) {
            throw versionConflict("新头像分组不能携带历史版本");
        }
        final String publicId = publicIdGenerator.generate();
        if (groupMapper.insert(new AvatarGroupCreation(
                publicId, item.label().strip(), item.sortOrder(), status,
                administratorId)) != 1) {
            throw new IllegalStateException("头像分组写入异常");
        }
        return publicId;
    }

    private String change(
            AvatarGroupBatchUpdateRequest.Item item,
            AvatarGroupStatus status,
            long administratorId) {
        final AvatarGroupRecord current = required(item.groupId());
        if (groupMapper.update(new AvatarGroupUpdate(
                current.id(), item.label().strip(), item.sortOrder(), status,
                administratorId, parseVersion(item.version()))) != 1) {
            throw versionConflict("头像分组已经变化，请刷新后重试");
        }
        return current.publicId();
    }

    private void validate(List<AvatarGroupBatchUpdateRequest.Item> groups) {
        final List<AvatarGroupRecord> existing = groupMapper.listAll();
        for (int index = 0; index < groups.size(); index++) {
            final AvatarGroupBatchUpdateRequest.Item item = groups.get(index);
            for (int other = index + 1; other < groups.size(); other++) {
                if (item.label().strip().equalsIgnoreCase(groups.get(other).label().strip())) {
                    throw invalid("头像分组名称不能重复");
                }
            }
            final boolean collides = existing.stream().anyMatch(current -> {
                final boolean same = item.groupId() != null
                        && item.groupId().equals(current.publicId());
                final boolean included = groups.stream().anyMatch(candidate ->
                        current.publicId().equals(candidate.groupId()));
                return !same && !included
                        && item.label().strip().equalsIgnoreCase(current.label());
            });
            if (collides) {
                throw invalid("头像分组名称与现有分组重复");
            }
        }
    }

    private AvatarGroupRecord required(String groupId) {
        final AvatarGroupRecord group = groupMapper.findByPublicId(groupId);
        if (group == null) {
            throw new BusinessException(BusinessCode.AVATAR_GROUP_NOT_FOUND,
                    "头像分组不存在");
        }
        return group;
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException | NullPointerException exception) {
            throw versionConflict("版本号无效，请刷新后重试");
        }
    }

    private void recordRevision(String resourceId, long administratorId) {
        if (revisionMapper.insert("GROUP", resourceId, administratorId) != 1) {
            throw new IllegalStateException("头像库版本流水写入异常");
        }
    }

    private AdminAvatarResponses.Group response(AvatarGroupRecord group) {
        return new AdminAvatarResponses.Group(
                group.publicId(), group.label(), group.sortOrder(),
                group.status() == AvatarGroupStatus.ACTIVE,
                Long.toString(group.version()), group.updatedAt());
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AVATAR_UPLOAD_INVALID, message);
    }

    private BusinessException versionConflict(String message) {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, message);
    }
}
