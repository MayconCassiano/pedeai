package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.web.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DateRangeTest {

    @Test
    void parsesInclusivePeriod() {
        DateRange range = DateRange.parse("2026-09-01", "2026-09-27");
        assertThat(range.from()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(range.to()).isEqualTo(LocalDate.of(2026, 9, 27));
    }

    @Test
    void rejectsMissingDates() {
        assertThatThrownBy(() -> DateRange.parse("", "2026-09-01"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("período");
    }

    @Test
    void rejectsInvertedPeriod() {
        assertThatThrownBy(() -> DateRange.parse("2026-09-27", "2026-09-01"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("inicial");
    }
}
