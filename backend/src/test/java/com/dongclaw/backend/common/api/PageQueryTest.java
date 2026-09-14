package com.dongclaw.backend.common.api;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PageQueryTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void shouldApplyDefaultPageSize() {
        final PageQuery query = new PageQuery(2, null, "createdAt", SortDirection.DESC);

        assertThat(query.pageSize()).isEqualTo(PageQuery.DEFAULT_PAGE_SIZE);
        assertThat(query.offset()).isEqualTo(20);
        assertThat(validator.validate(query)).isEmpty();
    }

    @Test
    void shouldRejectPageSizeOverLimit() {
        final PageQuery query = new PageQuery(1, 101, null, null);

        assertThat(validator.validate(query))
                .singleElement()
                .satisfies(violation -> {
                    assertThat(violation.getPropertyPath().toString()).isEqualTo("pageSize");
                    assertThat(violation.getMessage()).isEqualTo("每页条数最多 100");
                });
    }
}
