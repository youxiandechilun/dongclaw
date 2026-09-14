package com.dongclaw.backend.module.ai.integration.mapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AiIntegrationMapperIntegrationTest {

    @Autowired private AiIntegrationMapper integrationMapper;

    @Test
    void shouldAggregateExistingConnectionsAsIntegrationSummaries() {
        final var summaries = integrationMapper.listSummaries();

        assertThat(summaries).allSatisfy(item -> {
            assertThat(item.integrationId()).matches("[0-9A-HJKMNP-TV-Z]{26}");
            assertThat(item.configurationId()).matches("[0-9A-HJKMNP-TV-Z]{26}");
            assertThat(item.displayName()).isNotBlank();
            assertThat(item.baseUri()).startsWith("https://");
            assertThat(item.modelCount()).isGreaterThanOrEqualTo(0);
            assertThat(item.routeCount()).isGreaterThanOrEqualTo(0);
            assertThat(item.pricedModelCount()).isGreaterThanOrEqualTo(0);
        });
    }
}
