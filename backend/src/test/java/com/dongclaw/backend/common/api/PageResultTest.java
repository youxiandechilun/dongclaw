package com.dongclaw.backend.common.api;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResultTest {

    @Test
    void shouldCreatePageAndReturnTotalAsString() {
        final PageResult<String> result = PageResult.of(List.of("one", "two"), 2, 2, 5);

        assertThat(result.items()).containsExactly("one", "two");
        assertThat(result.pageNo()).isEqualTo(2);
        assertThat(result.pageSize()).isEqualTo(2);
        assertThat(result.total()).isEqualTo("5");
        assertThat(result.totalPages()).isEqualTo(3);
    }

    @Test
    void shouldCreateEmptyPage() {
        final PageResult<String> result = PageResult.empty(1, PageQuery.DEFAULT_PAGE_SIZE);

        assertThat(result.items()).isEmpty();
        assertThat(result.pageNo()).isEqualTo(1);
        assertThat(result.pageSize()).isEqualTo(20);
        assertThat(result.total()).isEqualTo("0");
        assertThat(result.totalPages()).isZero();
    }
}
