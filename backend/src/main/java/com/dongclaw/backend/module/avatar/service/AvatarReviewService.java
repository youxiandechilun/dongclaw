package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.avatar.mapper.AvatarResourceMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarReviewMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarRevisionMapper;
import com.dongclaw.backend.module.avatar.model.command.AvatarResourceCreation;
import com.dongclaw.backend.module.avatar.model.command.AvatarReviewCreation;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceSource;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;
import com.dongclaw.backend.module.avatar.model.enums.AvatarReviewStatus;
import com.dongclaw.backend.module.avatar.model.record.AvatarContentRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarResourceRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarReviewRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewDecisionRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewPageQuery;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.model.response.ClientAvatarResponses;
import com.dongclaw.backend.module.avatar.model.value.AvatarImageInspection;
import com.dongclaw.backend.module.avatar.model.value.AvatarUploadPolicy;
import com.dongclaw.backend.module.avatar.support.AvatarImageInspector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AvatarReviewService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String USER_AVATAR_LABEL = "用户上传头像";

    private final AvatarResourceMapper resourceMapper;
    private final AvatarReviewMapper reviewMapper;
    private final AvatarRevisionMapper revisionMapper;
    private final AvatarSettingsService settingsService;
    private final AvatarImageInspector imageInspector;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AvatarReviewService(
            AvatarResourceMapper resourceMapper,
            AvatarReviewMapper reviewMapper,
            AvatarRevisionMapper revisionMapper,
            AvatarSettingsService settingsService,
            AvatarImageInspector imageInspector,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.resourceMapper = resourceMapper;
        this.reviewMapper = reviewMapper;
        this.revisionMapper = revisionMapper;
        this.settingsService = settingsService;
        this.imageInspector = imageInspector;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ClientAvatarResponses.Resource upload(UserPrincipal principal, MultipartFile file) {
        final AvatarUploadPolicy policy = settingsService.requiredPolicy();
        if (resourceMapper.lockOwner(principal.userId()) == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        enforceDailyLimit(principal.userId(), policy.maxUserUploadsPerDay());
        final AvatarImageInspection image = imageInspector.inspect(file, policy);
        final String resourcePublicId = publicIdGenerator.generate();
        if (resourceMapper.insert(new AvatarResourceCreation(
                resourcePublicId, principal.userId(), null, AvatarResourceSource.USER_UPLOAD,
                USER_AVATAR_LABEL, image.mediaType(), image.byteSize(),
                image.width(), image.height(), image.sha256(), image.content(),
                AvatarResourceStatus.PENDING_REVIEW, 0, null)) != 1) {
            throw new IllegalStateException("用户头像资源写入异常");
        }
        final Long resourceId = resourceMapper.findId(resourcePublicId);
        if (resourceId == null || reviewMapper.insert(new AvatarReviewCreation(
                publicIdGenerator.generate(), resourceId, principal.userId())) != 1) {
            throw new IllegalStateException("用户头像审核记录写入异常");
        }
        return new ClientAvatarResponses.Resource(
                resourcePublicId, ownedContentUrl(resourcePublicId), USER_AVATAR_LABEL);
    }

    @Transactional(readOnly = true)
    public PageResult<AdminAvatarResponses.Review> page(AvatarReviewPageQuery query) {
        final long total = reviewMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(reviewMapper.page(query).stream()
                        .map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public AdminAvatarResponses.Review approve(
            String reviewId,
            AvatarReviewDecisionRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        return decide(reviewId, AvatarReviewStatus.APPROVED,
                normalizeOptionalReason(request.reason()), principal, ipAddress);
    }

    @Transactional
    public AdminAvatarResponses.Review reject(
            String reviewId,
            AvatarReviewDecisionRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        if (request.reason() == null || request.reason().isBlank()) {
            throw invalid("驳回头像必须填写原因");
        }
        return decide(reviewId, AvatarReviewStatus.REJECTED,
                request.reason().strip(), principal, ipAddress);
    }

    @Transactional(readOnly = true)
    public AvatarContentRecord ownedContent(UserPrincipal principal, String avatarId) {
        final AvatarContentRecord content = resourceMapper.findOwnedContent(
                avatarId, principal.userId());
        if (content == null) {
            throw resourceNotFound();
        }
        return content;
    }

    @Transactional(readOnly = true)
    public AvatarContentRecord reviewContent(String reviewId) {
        final AvatarReviewRecord review = required(reviewId);
        final AvatarContentRecord content = resourceMapper.findContentById(review.resourceId());
        if (content == null) {
            throw resourceNotFound();
        }
        return content;
    }

    private AdminAvatarResponses.Review decide(
            String reviewId,
            AvatarReviewStatus status,
            String reason,
            AdminPrincipal principal,
            String ipAddress) {
        final AvatarReviewRecord review = requiredForUpdate(reviewId);
        if (review.status() != AvatarReviewStatus.PENDING) {
            throw statusConflict();
        }
        final AvatarResourceRecord resource =
                requiredResourceForUpdate(review.resourcePublicId());
        if (resource.status() != AvatarResourceStatus.PENDING_REVIEW) {
            throw statusConflict();
        }
        final OffsetDateTime reviewedAt = OffsetDateTime.now(BUSINESS_ZONE);
        if (reviewMapper.decide(
                review.id(), review.version(), status.name(), reason,
                principal.administratorId(), reviewedAt) != 1) {
            throw statusConflict();
        }
        final AvatarResourceStatus resourceStatus = status == AvatarReviewStatus.APPROVED
                ? AvatarResourceStatus.ACTIVE : AvatarResourceStatus.REJECTED;
        if (resourceMapper.decideReview(
                resource.id(), resource.version(), resourceStatus.name(),
                principal.administratorId(), reason, reviewedAt) != 1) {
            throw statusConflict();
        }
        if (revisionMapper.insert("REVIEW", review.publicId(),
                principal.administratorId()) != 1) {
            throw new IllegalStateException("头像审核版本流水写入异常");
        }
        operationLogService.recordSuccess(
                principal.administratorId(),
                status == AvatarReviewStatus.APPROVED
                        ? AdminOperationEventType.AVATAR_REVIEW_APPROVED
                        : AdminOperationEventType.AVATAR_REVIEW_REJECTED,
                AdminResourceType.AVATAR_REVIEW, review.publicId(), ipAddress);
        return response(required(reviewId));
    }

    private void enforceDailyLimit(long userId, int limit) {
        final LocalDate today = LocalDate.now(BUSINESS_ZONE);
        final OffsetDateTime startAt = today.atStartOfDay(BUSINESS_ZONE).toOffsetDateTime();
        final OffsetDateTime endAt = today.plusDays(1)
                .atStartOfDay(BUSINESS_ZONE).toOffsetDateTime();
        if (resourceMapper.countUserUploads(userId, startAt, endAt) >= limit) {
            throw new BusinessException(BusinessCode.AVATAR_UPLOAD_LIMIT_EXCEEDED,
                    "今日头像上传次数已达到上限");
        }
    }

    private AvatarReviewRecord required(String reviewId) {
        final AvatarReviewRecord review = reviewMapper.findByPublicId(reviewId);
        if (review == null) {
            throw new BusinessException(BusinessCode.AVATAR_REVIEW_NOT_FOUND,
                    "头像审核记录不存在");
        }
        return review;
    }

    private AvatarReviewRecord requiredForUpdate(String reviewId) {
        final AvatarReviewRecord review = reviewMapper.findByPublicIdForUpdate(reviewId);
        if (review == null) {
            throw new BusinessException(BusinessCode.AVATAR_REVIEW_NOT_FOUND,
                    "头像审核记录不存在");
        }
        return review;
    }

    private AvatarResourceRecord requiredResourceForUpdate(String avatarId) {
        final AvatarResourceRecord resource = resourceMapper.findByPublicIdForUpdate(avatarId);
        if (resource == null || resource.status() == AvatarResourceStatus.DELETED) {
            throw resourceNotFound();
        }
        return resource;
    }

    private AdminAvatarResponses.Review response(AvatarReviewRecord review) {
        return new AdminAvatarResponses.Review(
                review.publicId(), review.resourcePublicId(), review.userPublicId(),
                review.userAccount(), review.status(), reviewContentUrl(review.publicId()),
                review.mediaType(), Long.toString(review.byteSize()),
                review.width(), review.height(), review.decisionReason(),
                review.reviewedAt(), Long.toString(review.version()),
                review.createdAt(), review.updatedAt());
    }

    private String ownedContentUrl(String avatarId) {
        return "/api/client/v1/avatars/uploads/" + avatarId + "/content";
    }

    private String reviewContentUrl(String reviewId) {
        return "/api/admin/v1/avatar-reviews/" + reviewId + "/content";
    }

    private String normalizeOptionalReason(String reason) {
        return reason == null || reason.isBlank() ? null : reason.strip();
    }

    private BusinessException resourceNotFound() {
        return new BusinessException(BusinessCode.AVATAR_RESOURCE_NOT_FOUND,
                "头像资源不存在");
    }

    private BusinessException statusConflict() {
        return new BusinessException(BusinessCode.AVATAR_REVIEW_STATUS_CONFLICT,
                "头像审核状态已经变化，请刷新后重试");
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AVATAR_UPLOAD_INVALID, message);
    }
}
