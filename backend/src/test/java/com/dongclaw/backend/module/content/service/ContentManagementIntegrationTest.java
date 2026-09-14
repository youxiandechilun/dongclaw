package com.dongclaw.backend.module.content.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.content.model.ContentEnums;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ContentManagementIntegrationTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired private LegalDocumentService legalDocumentService;
    @Autowired private AnnouncementService announcementService;
    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private UserAccountMapper userAccountMapper;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldManageImmutableLegalVersionsAndIdempotentAcceptances() {
        final AdminPrincipal administrator = createAdministrator();
        final UserPrincipal user = createUser();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String documentKey = "LEGAL_" + publicIdGenerator.generate().substring(18);

        assertThatThrownBy(() -> legalDocumentService.create(
                legalRequest(documentKey, "danger", now.minusMinutes(1), false,
                        "<p onclick=\"run()\">危险正文</p>"),
                administrator, "127.0.0.91"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_VALIDATION_FAILED));

        final var draft = legalDocumentService.create(
                legalRequest(documentKey, "1.0", now.minusMinutes(2), false,
                        "<h1>第一版</h1><p>有效正文</p>"),
                administrator, "127.0.0.91");
        final var updated = legalDocumentService.update(
                draft.documentId(), new ContentRequests.UpdateLegal(
                        "第一版协议", "第一版摘要", "<h1>第一版更新</h1>",
                        false, null, ContentEnums.Audience.ALL_USERS,
                        now.minusMinutes(2), draft.lockVersion()),
                administrator, "127.0.0.91");
        final var published = legalDocumentService.publish(
                updated.documentId(), administrator, "127.0.0.91");
        assertThat(published.status()).isEqualTo(ContentEnums.LegalStatus.PUBLISHED);
        assertThat(legalDocumentService.published(documentKey).bodyHtml())
                .contains("第一版更新");

        assertThat(legalDocumentService.requiredAgreements(user))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.version()).isEqualTo("1.0");
                    assertThat(item.required()).isTrue();
                });
        final ContentRequests.AcceptAgreements acceptance =
                new ContentRequests.AcceptAgreements(List.of(
                        new ContentRequests.Acceptance(documentKey, "1.0")));
        legalDocumentService.accept(user, acceptance);
        legalDocumentService.accept(user, acceptance);
        assertThat(legalDocumentService.requiredAgreements(user))
                .singleElement()
                .extracting(item -> item.required())
                .isEqualTo(false);

        final var secondDraft = legalDocumentService.create(
                legalRequest(documentKey, "2.0", now.minusMinutes(1), true,
                        "<h1>第二版</h1>"),
                administrator, "127.0.0.91");
        final var secondPublished = legalDocumentService.publish(
                secondDraft.documentId(), administrator, "127.0.0.91");
        assertThat(secondPublished.status()).isEqualTo(ContentEnums.LegalStatus.PUBLISHED);
        assertThat(legalDocumentService.detail(published.documentId()).status())
                .isEqualTo(ContentEnums.LegalStatus.SUPERSEDED);
        assertThat(legalDocumentService.requiredAgreements(user))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.version()).isEqualTo("2.0");
                    assertThat(item.required()).isTrue();
                });

        final String futureKey = "FUTURE_" + publicIdGenerator.generate().substring(18);
        final var future = legalDocumentService.create(
                legalRequest(futureKey, "1.0", now.plusDays(1), false,
                        "<p>未来生效</p>"), administrator, "127.0.0.91");
        assertThat(legalDocumentService.publish(
                future.documentId(), administrator, "127.0.0.91").status())
                .isEqualTo(ContentEnums.LegalStatus.READY_TO_PUBLISH);
    }

    @Test
    void shouldPublishVersionFilteredAnnouncementAndStopIt() {
        final AdminPrincipal administrator = createAdministrator();
        final UserPrincipal user = createUser();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);

        assertThatThrownBy(() -> announcementService.create(
                new ContentRequests.CreateAnnouncement(
                        ContentEnums.AnnouncementType.GENERAL, "错误窗口", "正文",
                        ContentEnums.Audience.ALL_USERS, false, null,
                        now.plusHours(2), now.plusHours(1)),
                administrator, "127.0.0.92"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_VALIDATION_FAILED));

        final var draft = announcementService.create(
                new ContentRequests.CreateAnnouncement(
                        ContentEnums.AnnouncementType.MAINTENANCE,
                        "维护预告", "初始正文", ContentEnums.Audience.ALL_USERS,
                        true, "2.0.0", now.minusHours(1), now.plusHours(2)),
                administrator, "127.0.0.92");
        final var updated = announcementService.update(
                draft.announcementId(), new ContentRequests.UpdateAnnouncement(
                        ContentEnums.AnnouncementType.MAINTENANCE,
                        "维护预告更新", "数据库中的真实公告正文",
                        ContentEnums.Audience.ALL_USERS, true, "2.0.0",
                        now.minusHours(1), now.plusHours(2), draft.lockVersion()),
                administrator, "127.0.0.92");
        final var published = announcementService.publish(
                updated.announcementId(), administrator, "127.0.0.92");
        assertThat(published.status()).isEqualTo(ContentEnums.AnnouncementStatus.PUBLISHED);
        assertThat(Long.parseLong(published.expectedReach())).isGreaterThanOrEqualTo(1L);

        assertThat(announcementService.active(user, "1.9.9")).isEmpty();
        assertThat(announcementService.active(user, "2.0.0"))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.announcementId()).isEqualTo(published.announcementId());
                    assertThat(item.title()).isEqualTo("维护预告更新");
                    assertThat(item.body()).isEqualTo("数据库中的真实公告正文");
                });

        assertThat(announcementService.stop(
                published.announcementId(), administrator, "127.0.0.92").status())
                .isEqualTo(ContentEnums.AnnouncementStatus.STOPPED);
        assertThat(announcementService.active(user, "2.0.0")).isEmpty();
    }

    private ContentRequests.CreateLegal legalRequest(
            String key, String version, OffsetDateTime effectiveAt,
            boolean reconfirmation, String bodyHtml) {
        return new ContentRequests.CreateLegal(
                key, ContentEnums.LegalType.USER_AGREEMENT, version,
                "用户协议", "协议摘要", bodyHtml, reconfirmation,
                null, ContentEnums.Audience.ALL_USERS, effectiveAt);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "content-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$content.integration.hash",
                "内容管理测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "content-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "139" + String.format("%08d", Math.floorMod(
                System.nanoTime(), 100_000_000L));
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), "content-user-session",
                OffsetDateTime.now().plusHours(1));
    }
}
