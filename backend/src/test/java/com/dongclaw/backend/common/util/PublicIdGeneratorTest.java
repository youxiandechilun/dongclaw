package com.dongclaw.backend.common.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PublicIdGeneratorTest {

    private final PublicIdGenerator generator = new PublicIdGenerator();

    @Test
    void shouldGenerateUniqueUlidValues() {
        final String first = generator.generate();
        final String second = generator.generate();

        assertThat(first).matches("[0-7][0-9A-HJKMNP-TV-Z]{25}");
        assertThat(second).matches("[0-7][0-9A-HJKMNP-TV-Z]{25}");
        assertThat(second).isNotEqualTo(first);
    }
}
