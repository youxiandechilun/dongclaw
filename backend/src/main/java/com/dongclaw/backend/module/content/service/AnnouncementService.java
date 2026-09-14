package com.dongclaw.backend.module.content.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.content.mapper.AnnouncementMapper;
import com.dongclaw.backend.module.content.model.ContentCommands;
import com.dongclaw.backend.module.content.model.ContentEnums;
import com.dongclaw.backend.module.content.model.ContentRecords;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.release.service.SemanticVersionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AnnouncementService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AnnouncementMapper announcementMapper;
    private final SemanticVersionService semanticVersionService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AnnouncementService(
            AnnouncementMapper announcementMapper,
            SemanticVersionService semanticVersionService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.announcementMapper = announcementMapper;
        this.semanticVersionService = semanticVersionService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<ContentResponses.AdminAnnouncement> page(PageQuery query) {
        final long total = announcementMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(announcementMapper.page(query.pageSize(), query.offset())
                        .stream().map(this::adminResponse).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public ContentResponses.AdminAnnouncement detail(String announcementId) {
        return adminResponse(required(announcementId));
    }

    @Transactional
    public ContentResponses.AdminAnnouncement create(
            ContentRequests.CreateAnnouncement request,
            AdminPrincipal principal, String ipAddress) {
        validateWindow(request.displayStartsAt(), request.displayEndsAt());
        validateVersion(request.minimumClientVersion());
        final String announcementId = publicIdGenerator.generate();
        final ContentCommands.CreateAnnouncement creation =
                new ContentCommands.CreateAnnouncement(
                        announcementId, request.type(), request.title().strip(),
                        request.body().strip(), request.audience(),
                        request.requiresAcknowledgement(),
                        normalized(request.minimumClientVersion()),
                        request.displayStartsAt(), request.displayEndsAt(),
                        principal.administratorId());
        if (announcementMapper.insert(creation) != 1) {
            throw new IllegalStateException("公告草稿写入异常");
        }
        record(principal, AdminOperationEventType.ANNOUNCEMENT_CREATED,
                announcementId, ipAddress);
        return detail(announcementId);
    }

    @Transactional
    public ContentResponses.AdminAnnouncement update(
            String announcementId, ContentRequests.UpdateAnnouncement request,
            AdminPrincipal principal, String ipAddress) {
        validateWindow(request.displayStartsAt(), request.displayEndsAt());
        validateVersion(request.minimumClientVersion());
        final ContentRecords.Announcement current = required(announcementId);
        if (current.status() != ContentEnums.AnnouncementStatus.DRAFT) {
            throw conflict("只有公告草稿可以修改");
        }
        if (announcementMapper.update(
                current.id(), parseVersion(request.lockVersion()), request.type(),
                request.title().strip(), request.body().strip(), request.audience(),
                request.requiresAcknowledgement(),
                normalized(request.minimumClientVersion()),
                request.displayStartsAt(), request.displayEndsAt()) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.ANNOUNCEMENT_UPDATED,
                announcementId, ipAddress);
        return detail(announcementId);
    }

    @Transactional
    public ContentResponses.AdminAnnouncement publish(
            String announcementId, AdminPrincipal principal, String ipAddress) {
        final ContentRecords.Announcement current = required(announcementId);
        if (current.status() != ContentEnums.AnnouncementStatus.DRAFT) {
            throw conflict("只有公告草稿可以发布");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (current.displayEndsAt() != null && !current.displayEndsAt().isAfter(now)) {
            throw conflict("展示时间已经结束的公告不能发布");
        }
        final long expectedReach = announcementMapper.expectedReach(
                current.audience(), current.displayStartsAt());
        if (announcementMapper.publish(
                current.id(), current.version(), expectedReach, now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.ANNOUNCEMENT_PUBLISHED,
                announcementId, ipAddress);
        return detail(announcementId);
    }

    @Transactional
    public ContentResponses.AdminAnnouncement stop(
            String announcementId, AdminPrincipal principal, String ipAddress) {
        final ContentRecords.Announcement current = required(announcementId);
        if (current.status() != ContentEnums.AnnouncementStatus.PUBLISHED) {
            throw conflict("只有已发布公告可以停止展示");
        }
        if (announcementMapper.stop(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.ANNOUNCEMENT_STOPPED,
                announcementId, ipAddress);
        return detail(announcementId);
    }

    public List<ContentResponses.ClientAnnouncement> active(
            UserPrincipal principal, String currentClientVersion) {
        semanticVersionService.compare(currentClientVersion, currentClientVersion);
        return announcementMapper.activeForUser(
                        principal.userId(), OffsetDateTime.now(BUSINESS_ZONE)).stream()
                .filter(item -> item.minimumClientVersion() == null
                        || semanticVersionService.compare(
                        currentClientVersion, item.minimumClientVersion()) >= 0)
                .map(item -> new ContentResponses.ClientAnnouncement(
                        item.publicId(), item.title(), item.body(), item.publishedAt()))
                .toList();
    }

    private ContentRecords.Announcement required(String announcementId) {
        final ContentRecords.Announcement announcement = announcementMapper.find(announcementId);
        if (announcement == null) {
            throw new BusinessException(BusinessCode.ANNOUNCEMENT_NOT_FOUND, "公告不存在");
        }
        return announcement;
    }

    private ContentResponses.AdminAnnouncement adminResponse(
            ContentRecords.Announcement announcement) {
        return new ContentResponses.AdminAnnouncement(
                announcement.publicId(), announcement.announcementType(),
                announcement.title(), announcement.body(), announcement.audience(),
                announcement.requiresAcknowledgement(), announcement.minimumClientVersion(),
                announcement.displayStartsAt(), announcement.displayEndsAt(),
                Long.toString(announcement.expectedReach()), announcement.status(),
                announcement.publishedAt(), announcement.stoppedAt(),
                Long.toString(announcement.version()), announcement.createdAt(),
                announcement.updatedAt());
    }

    private void validateWindow(OffsetDateTime startsAt, OffsetDateTime endsAt) {
        if (endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED, "公告展示结束时间必须晚于开始时间");
        }
    }

    private void validateVersion(String version) {
        if (version != null && !version.isBlank()) {
            semanticVersionService.compare(version.strip(), version.strip());
        }
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "乐观锁版本无效");
        }
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String announcementId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.ANNOUNCEMENT,
                announcementId, ipAddress);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT, "公告草稿已经发生变化，请刷新后重试");
    }

    private BusinessException conflict(String message) {
        return new BusinessException(BusinessCode.ANNOUNCEMENT_STATUS_CONFLICT, message);
    }
}
