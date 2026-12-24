package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.helpers.IdNumberPatterns;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

public class IndianIdNumberTest {
    private final IndianIdNumber indianIdNumber = new IndianIdNumber();
    private final Faker faker = new Faker(new Locale("en", "IN"));

    @Test
    void checksumMatchesKnownVerhoeffValues() {
        assertThat(IndianIdNumber.checksum("236")).isEqualTo(3);
        assertThat(IndianIdNumber.checksum("12345")).isEqualTo(1);
        assertThat(IndianIdNumber.checksum("142857")).isEqualTo(0);
    }

    @RepeatedTest(100)
    void validIndianIdNumber() {
        String actual = indianIdNumber.generateValid(faker);
        assertThat(actual).matches(IdNumberPatterns.INDIAN);
        assertThat(IndianIdNumber.isValid(actual)).isTrue();
    }

    @RepeatedTest(100)
    void invalidIndianIdNumber() {
        String actual = indianIdNumber.generateInvalid(faker);
        assertThat(actual).matches(IdNumberPatterns.INDIAN);
        assertThat(IndianIdNumber.isValid(actual)).isFalse();
    }
}
