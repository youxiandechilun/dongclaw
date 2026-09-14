package com.dongclaw.backend.module.system.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.system.model.SystemMetadataModels;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SystemMetadataIntegrationTest {

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private AdminOperationLogMapper operationLogMapper;
    @Autowired private SystemMetadataService metadataService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldCreateUpdateAndAuditSettingsWithOptimisticLock() {
        final AdminPrincipal principal = createAdministrator();
        final String group = "TEST_" + principal.administratorPublicId();
        final String key = "runtime.timeout";

        assertThat(metadataService.settings())
                .noneMatch(item -> item.group().equals(group) && item.key().equals(key));

        final List<SystemMetadataModels.Setting> created = metadataService.updateSettings(
                update(group, key, "30", "运行超时秒数", "0"), principal, "127.0.0.71");
        final SystemMetadataModels.Setting first = created.stream()
                .filter(item -> item.group().equals(group) && item.key().equals(key))
                .findFirst().orElseThrow();
        assertThat(first.value()).isEqualTo("30");
        assertThat(first.version()).isEqualTo("0");

        final List<SystemMetadataModels.Setting> updated = metadataService.updateSettings(
                update(group, key, "45", "运行超时秒数", first.version()),
                principal, "127.0.0.71");
        assertThat(updated)
                .filteredOn(item -> item.group().equals(group) && item.key().equals(key))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.value()).isEqualTo("45");
                    assertThat(item.version()).isEqualTo("1");
                });

        assertThatThrownBy(() -> metadataService.updateSettings(
                update(group, key, "60", "运行超时秒数", "0"),
                principal, "127.0.0.71"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_VERSION_CONFLICT));

        assertThat(operationLogMapper.page(20, 0))
                .filteredOn(log -> log.administratorPublicId()
                        .equals(principal.administratorPublicId()))
                .hasSize(2)
                .allSatisfy(log -> {
                    assertThat(log.eventType())
                            .isEqualTo(AdminOperationEventType.SYSTEM_SETTINGS_UPDATED);
                    assertThat(log.resourceType()).isEqualTo(AdminResourceType.SYSTEM_SETTING);
                    assertThat(log.ipAddress()).isEqualTo("127.0.0.71");
                });
    }

    @Test
    void shouldExecuteCapabilityCountsAndReturnDeclaredDictionaries() {
        assertThat(metadataService.capabilities())
                .hasSize(9)
                .extracting(SystemMetadataModels.Capability::key)
                .containsExactly(
                        "USER_AUTH", "AI_SERVICE", "PAYMENT", "MESSAGE", "CHAT_CHANNEL",
                        "CLIENT_RELEASE", "SKILL_MARKETPLACE", "OFFICIAL_ASSISTANT",
                        "LEGAL_CONTENT");

        assertThat(metadataService.dictionaries())
                .filteredOn(dictionary -> dictionary.key().equals("USER_STATUS"))
                .singleElement()
                .satisfies(dictionary -> assertThat(dictionary.entries())
                        .extracting(SystemMetadataModels.DictionaryEntry::code)
                        .containsExactlyInAnyOrder(
                                java.util.Arrays.stream(UserStatus.values())
                                        .map(Enum::name)
                                        .toArray(String[]::new)));
    }

    private SystemMetadataModels.UpdateSettings update(
            String group, String key, String value, String description, String version) {
        return new SystemMetadataModels.UpdateSettings(List.of(
                new SystemMetadataModels.SettingMutation(
                        group, key, value, description, version)));
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "system-metadata-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$system.metadata.test.hash",
                "系统元数据集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "system-metadata-token", OffsetDateTime.now().plusHours(1));
    }
}
