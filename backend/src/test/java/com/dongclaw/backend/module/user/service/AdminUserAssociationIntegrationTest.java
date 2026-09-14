package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AdminUserAssociationIntegrationTest {

    @Autowired private UserAccountMapper userAccountMapper;
    @Autowired private AdminUserAssociationService associationService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldReturnScopedTaskPageAndPrivacySafeAssistantSummary() {
        final String userId = publicIdGenerator.generate();
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                userId, "15" + userId.substring(0, 24), UserStatus.ACTIVE))).isEqualTo(1);

        assertThat(associationService.tasks(
                userId, new AiTaskPageQuery(1, 20, null, null, null)).items()).isEmpty();
        final var summary = associationService.customAssistantSummary(userId);
        assertThat(summary.userId()).isEqualTo(userId);
        assertThat(summary.totalAssistants()).isEqualTo("0");
        assertThat(summary.activeInstalledSkills()).isEqualTo("0");
        assertThat(summary.taskSuccessRate()).isEqualTo("0");
        assertThat(summary.lastAssistantCreatedAt()).isNull();
    }
}
