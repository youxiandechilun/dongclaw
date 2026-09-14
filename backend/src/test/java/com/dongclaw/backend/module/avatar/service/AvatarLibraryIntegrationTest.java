package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.avatar.model.enums.AvatarResourceStatus;
import com.dongclaw.backend.module.avatar.model.enums.AvatarReviewStatus;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarGroupBatchUpdateRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarResourceUpdateRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewDecisionRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewPageQuery;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarSettingsUpdateRequest;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AvatarLibraryIntegrationTest {

    @Autowired
    private AvatarSettingsService settingsService;
    @Autowired
    private AvatarGroupService groupService;
    @Autowired
    private AvatarResourceAdminService resourceService;
    @Autowired
    private AvatarLibraryService libraryService;
    @Autowired
    private AvatarReviewService reviewService;
    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;

    private final PublicIdGenerator ids = new PublicIdGenerator();
    private AdminPrincipal administrator;

    @BeforeEach
    void setUp() {
        administrator = createAdministrator();
    }

    @Test
    void shouldConfigureUploadPublishLibraryAndProtectDefaultAvatar() {
        final UserPrincipal user = createUser();
        assertBusinessCode(
                () -> reviewService.upload(user, pngFile(Color.BLUE)),
                BusinessCode.AVATAR_SETTINGS_NOT_CONFIGURED);

        final AdminAvatarResponses.Settings settings = initializeSettings(2);
        assertThat(settings.allowedMediaTypes()).containsExactly("image/png");
        final AdminAvatarResponses.Group group = createGroup();
        final byte[] expected = pngBytes(Color.BLUE);
        final AdminAvatarResponses.Resource uploaded = resourceService.upload(
                "蓝色头像", 3,
                multipart(expected), administrator, "127.0.0.71");

        assertThat(uploaded.mediaType()).isEqualTo("image/png");
        assertThat(uploaded.width()).isEqualTo(32);
        assertThat(uploaded.height()).isEqualTo(32);
        assertThat(uploaded.byteSize()).isEqualTo(Integer.toString(expected.length));
        assertThat(resourceService.content(uploaded.avatarId()).content())
                .containsExactly(expected);
        assertThat(libraryService.publicContent(uploaded.avatarId()).content())
                .containsExactly(expected);
        assertThat(libraryService.clientLibrary(null).resources())
                .filteredOn(resource -> resource.resourceId().equals(uploaded.avatarId()))
                .singleElement()
                .satisfies(resource ->
                        assertThat(resource.resourceId()).isEqualTo(uploaded.avatarId()));

        final AdminAvatarResponses.Settings defaulted = settingsService.update(
                settingsRequest(2, uploaded.avatarId(), settings.version()),
                administrator, "127.0.0.71");
        assertBusinessCode(
                () -> resourceService.delete(
                        uploaded.avatarId(), administrator, "127.0.0.71"),
                BusinessCode.AVATAR_UPLOAD_INVALID);

        assertBusinessCode(
                () -> resourceService.update(
                        uploaded.avatarId(),
                        new AvatarResourceUpdateRequest(
                                group.groupId(), "蓝色头像", 3, false, uploaded.version()),
                        administrator, "127.0.0.71"),
                BusinessCode.AVATAR_UPLOAD_INVALID);
        settingsService.update(
                settingsRequest(2, null, defaulted.version()),
                administrator, "127.0.0.71");
        final AdminAvatarResponses.Resource disabled = resourceService.update(
                uploaded.avatarId(), new AvatarResourceUpdateRequest(
                        group.groupId(), "蓝色头像", 3, false, uploaded.version()),
                administrator, "127.0.0.71");
        assertThat(disabled.status()).isEqualTo(AvatarResourceStatus.DISABLED);
        assertThat(libraryService.clientLibrary(null).resources())
                .noneMatch(resource -> resource.resourceId().equals(uploaded.avatarId()));
        assertBusinessCode(
                () -> libraryService.publicContent(uploaded.avatarId()),
                BusinessCode.AVATAR_RESOURCE_NOT_FOUND);
        assertThat(defaulted.defaultResourceId()).isEqualTo(uploaded.avatarId());
    }

    @Test
    void shouldKeepPendingPrivateAndPublishOnlyAfterApproval() {
        initializeSettings(2);
        final UserPrincipal user = createUser();
        final byte[] expected = pngBytes(Color.GREEN);
        final var uploaded = reviewService.upload(user, multipart(expected));
        final var pendingPage = reviewService.page(
                new AvatarReviewPageQuery(1, 20, AvatarReviewStatus.PENDING));
        final AdminAvatarResponses.Review pending = pendingPage.items().getFirst();

        assertThat(pending.avatarId()).isEqualTo(uploaded.resourceId());
        assertThat(pending.status()).isEqualTo(AvatarReviewStatus.PENDING);
        assertThat(reviewService.ownedContent(user, uploaded.resourceId()).content())
                .containsExactly(expected);
        assertThat(reviewService.reviewContent(pending.reviewId()).content())
                .containsExactly(expected);
        assertBusinessCode(
                () -> libraryService.publicContent(uploaded.resourceId()),
                BusinessCode.AVATAR_RESOURCE_NOT_FOUND);

        final AdminAvatarResponses.Review approved = reviewService.approve(
                pending.reviewId(), new AvatarReviewDecisionRequest("图片清晰"),
                administrator, "127.0.0.72");
        assertThat(approved.status()).isEqualTo(AvatarReviewStatus.APPROVED);
        assertThat(libraryService.publicContent(uploaded.resourceId()).content())
                .containsExactly(expected);
        assertBusinessCode(
                () -> reviewService.approve(
                        pending.reviewId(), new AvatarReviewDecisionRequest(null),
                        administrator, "127.0.0.72"),
                BusinessCode.AVATAR_REVIEW_STATUS_CONFLICT);
    }

    @Test
    void shouldRequireRejectReasonAndEnforceDailyLimit() {
        initializeSettings(1);
        final UserPrincipal user = createUser();
        reviewService.upload(user, pngFile(Color.RED));
        final AdminAvatarResponses.Review pending = reviewService.page(
                new AvatarReviewPageQuery(1, 20, AvatarReviewStatus.PENDING))
                .items().getFirst();

        assertBusinessCode(
                () -> reviewService.reject(
                        pending.reviewId(), new AvatarReviewDecisionRequest("  "),
                        administrator, "127.0.0.73"),
                BusinessCode.AVATAR_UPLOAD_INVALID);
        final AdminAvatarResponses.Review rejected = reviewService.reject(
                pending.reviewId(), new AvatarReviewDecisionRequest("不符合头像规范"),
                administrator, "127.0.0.73");
        assertThat(rejected.status()).isEqualTo(AvatarReviewStatus.REJECTED);
        assertBusinessCode(
                () -> libraryService.publicContent(rejected.avatarId()),
                BusinessCode.AVATAR_RESOURCE_NOT_FOUND);
        assertBusinessCode(
                () -> reviewService.upload(user, pngFile(Color.YELLOW)),
                BusinessCode.AVATAR_UPLOAD_LIMIT_EXCEEDED);
    }

    private AdminAvatarResponses.Settings initializeSettings(int dailyLimit) {
        return settingsService.update(
                settingsRequest(dailyLimit, null, null),
                administrator, "127.0.0.70");
    }

    private AvatarSettingsUpdateRequest settingsRequest(
            int dailyLimit, String defaultResourceId, String version) {
        return new AvatarSettingsUpdateRequest(
                List.of("image/png"), "1048576",
                16, 64, 16, 64, dailyLimit, defaultResourceId, version);
    }

    private AdminAvatarResponses.Group createGroup() {
        return groupService.update(
                        new AvatarGroupBatchUpdateRequest(List.of(
                                new AvatarGroupBatchUpdateRequest.Item(
                                        null, "默认头像", 1, true, null))),
                        administrator, "127.0.0.71")
                .getFirst();
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = ids.generate();
        final String username = "avatar-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$avatar.integration.hash",
                "头像集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "avatar-integration-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = ids.generate();
        final String phone = "13" + publicId.substring(0, 24);
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user =
                userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), ids.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private MockMultipartFile pngFile(Color color) {
        return multipart(pngBytes(color));
    }

    private MockMultipartFile multipart(byte[] content) {
        return new MockMultipartFile(
                "file", "avatar.bin", "application/octet-stream", content);
    }

    private byte[] pngBytes(Color color) {
        final BufferedImage image = new BufferedImage(
                32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, color.getRGB());
            }
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("测试 PNG 构造失败", exception);
        }
    }

    private void assertBusinessCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
