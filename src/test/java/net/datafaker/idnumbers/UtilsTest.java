package net.datafaker.idnumbers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static net.datafaker.idnumbers.Utils.digit;
import static net.datafaker.idnumbers.Utils.digitAt;
import static net.datafaker.idnumbers.Utils.mod11TwoStageChecksum;
import static net.datafaker.idnumbers.Utils.multiply;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UtilsTest {
    @Test
    void digit_parsesGivenCharToNumber() {
        assertThat(digit('0')).isEqualTo(0);
        assertThat(digit('1')).isEqualTo(1);
        assertThat(digit('2')).isEqualTo(2);
        assertThat(digit('8')).isEqualTo(8);
        assertThat(digit('9')).isEqualTo(9);
    }

    @Test
    void digitAt_parsesGivenCharToNumber() {
        assertThat(digitAt("12345", 0)).isEqualTo(1);
        assertThat(digitAt("12345", 1)).isEqualTo(2);
        assertThat(digitAt("12345", 2)).isEqualTo(3);
        assertThat(digitAt("12345", 3)).isEqualTo(4);
        assertThat(digitAt("12345", 4)).isEqualTo(5);
    }

    @Test
    void multiply_digits() {
        assertThat(multiply("1", new int[]{1})).isEqualTo(1);
        assertThat(multiply("1", new int[]{2})).isEqualTo(2);
        assertThat(multiply("23", new int[]{4, 5})).isEqualTo(2 * 4 + 3 * 5);
    }

    /**
     * Estonian samples from <a href="https://et.wikipedia.org/wiki/Isikukood">Isikukood</a>
     */
    @Test
    void mod11TwoStageChecksum_estonianSamples() {
        assertThat(mod11TwoStageChecksum("3760503029")).isEqualTo(9);
        assertThat(mod11TwoStageChecksum("3450123421")).isEqualTo(5);
        assertThat(mod11TwoStageChecksum("4940313652")).isEqualTo(6);
        assertThat(mod11TwoStageChecksum("5110712176")).isEqualTo(0);
        assertThat(mod11TwoStageChecksum("6110712176")).isEqualTo(0);
    }

    @Test
    void mod11TwoStageChecksum_firstStage() {
        assertThat(mod11TwoStageChecksum("3900101123")).isEqualTo(7);
        assertThat(mod11TwoStageChecksum("4900101123")).isEqualTo(8);
    }

    @Test
    void mod11TwoStageChecksum_secondStage() {
        // Lithuanian sample "33309240064" from https://en.wikipedia.org/wiki/National_identification_number#Lithuania
        // first stage gives remainder 10, so the second set of weights is used
        assertThat(mod11TwoStageChecksum("3330924006")).isEqualTo(4);
    }

    @Test
    void mod11TwoStageChecksum_bothStagesGiveTen() {
        assertThat(mod11TwoStageChecksum("3001536286")).isEqualTo(0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123456789", "12345678901"})
    void mod11TwoStageChecksum_requiresTenDigits(String digits) {
        assertThatThrownBy(() -> mod11TwoStageChecksum(digits))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Expected 10 digits, but got: \"%s\"".formatted(digits));
    }
}
