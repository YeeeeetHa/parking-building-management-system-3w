package com.parking_service.parking_service.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InputPatternsTest {

    @Test
    void acceptsEnglishAndVietnameseNamesOnly() {
        assertThat(InputPatterns.isValidEnglishVietnameseName("John O'Connor")).isTrue();
        assertThat(InputPatterns.isValidEnglishVietnameseName("Mary-Jane Watson")).isTrue();
        assertThat(InputPatterns.isValidEnglishVietnameseName("Nguyễn Văn An")).isTrue();
        assertThat(InputPatterns.isValidEnglishVietnameseName("Trần Thị Phương Thảo")).isTrue();

        assertThat(InputPatterns.isValidEnglishVietnameseName("An123")).isFalse();
        assertThat(InputPatterns.isValidEnglishVietnameseName("An 😀")).isFalse();
        assertThat(InputPatterns.isValidEnglishVietnameseName("Алексей")).isFalse();
        assertThat(InputPatterns.isValidEnglishVietnameseName("田中")).isFalse();
        assertThat(InputPatterns.isValidEnglishVietnameseName("A")).isFalse();
    }
}
