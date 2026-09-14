package com.dongclaw.backend.module.system.service;

import com.dongclaw.backend.module.system.mapper.SystemStatusMapper;
import com.dongclaw.backend.module.system.model.SystemStatusEnums;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SystemStatusIntegrationTest {

    @Autowired private SystemStatusService statusService;
    @Autowired private SystemStatusMapper statusMapper;

    @Test
    void shouldProbeDatabaseAndReturnAllDeclaredDependencies() {
        assertThat(statusMapper.dependencyEvidence()).isNotEmpty();
        final var statuses = statusService.status();

        assertThat(statuses)
                .hasSize(SystemStatusEnums.Dependency.values().length)
                .extracting(item -> item.dependency())
                .doesNotHaveDuplicates();
        assertThat(statuses)
                .filteredOn(item -> item.dependency() == SystemStatusEnums.Dependency.MYSQL)
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.status()).isEqualTo(SystemStatusEnums.Status.UP);
                    assertThat(item.latency()).isNotNull();
                    assertThat(item.lastSucceededAt()).isNotNull();
                });
        assertThat(statuses)
                .filteredOn(item -> item.dependency()
                        == SystemStatusEnums.Dependency.SKILL_MARKETPLACE)
                .singleElement()
                .extracting(item -> item.status())
                .isEqualTo(SystemStatusEnums.Status.UP);
        assertThat(statuses)
                .allSatisfy(item -> {
                    assertThat(item.checkedAt()).isNotNull();
                    assertThat(item.continuousFailures()).isNotBlank();
                    assertThat(item.backendVersion()).isEqualTo("0.1.0-SNAPSHOT");
                });
        assertThat(statuses)
                .filteredOn(item -> item.dependency()
                        != SystemStatusEnums.Dependency.RECENT_ERRORS)
                .allSatisfy(item -> assertThat(item.exceptionId()).isNull());
        assertThat(statuses)
                .filteredOn(item -> item.dependency()
                        == SystemStatusEnums.Dependency.RECENT_ERRORS)
                .singleElement()
                .satisfies(item -> {
                    if (item.exceptionId() != null) {
                        assertThat(item.exceptionId())
                                .matches("[0-9A-HJKMNP-TV-Z]{26}");
                    }
                });
    }
}
