package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.helpers.IdNumberPatterns;
import net.datafaker.providers.base.IdNumber.GenderRequest;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static net.datafaker.providers.base.PersonIdNumber.Gender.FEMALE;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
import static org.assertj.core.api.Assertions.assertThat;

public class TurkishIdNumberTest {
    private final TurkishIdNumber turkishIdNumber = new TurkishIdNumber();
    private final Faker faker = new Faker(new Locale("tr", "TR"));

    @Test
    void checksumMatchesKnownValues() {
        assertThat(TurkishIdNumber.checksum("100000001")).isEqualTo("46");
        assertThat(TurkishIdNumber.checksum("123456789")).isEqualTo("50");
    }

    @Test
    void checksumWhenWeightedDifferenceIsNegative() {
        // (1 + 0 + 0 + 0 + 0) * 7 - (9 + 9 + 9 + 9) = -29, and -29 modulo 10 is 1
        assertThat(TurkishIdNumber.checksum("190909090")).isEqualTo("18");
    }

    @Test
    void rejectsMalformedNumbers() {
        assertThat(TurkishIdNumber.isValid("10000000146")).isTrue();
        assertThat(TurkishIdNumber.isValid("10000000145")).isFalse();
        assertThat(TurkishIdNumber.isValid("10000000156")).isFalse();
        assertThat(TurkishIdNumber.isValid("00000000000")).isFalse();
        assertThat(TurkishIdNumber.isValid("1000000014")).isFalse();
        assertThat(TurkishIdNumber.isValid(null)).isFalse();
    }

    @RepeatedTest(100)
    void validTurkishIdNumber() {
        String actual = turkishIdNumber.generateValid(faker);
        assertThat(actual).matches(IdNumberPatterns.TURKISH);
        assertThat(TurkishIdNumber.isValid(actual)).isTrue();
    }

    @RepeatedTest(100)
    void validUsesRequestedGenderAndAge() {
        PersonIdNumber female = turkishIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.FEMALE));
        assertThat(female.gender()).isEqualTo(FEMALE);
        assertThat(female.age()).isBetween(20, 30);
        assertThat(TurkishIdNumber.isValid(female.idNumber())).isTrue();

        PersonIdNumber male = turkishIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.MALE));
        assertThat(male.gender()).isEqualTo(MALE);
        assertThat(male.age()).isBetween(20, 30);
        assertThat(TurkishIdNumber.isValid(male.idNumber())).isTrue();
    }

    @RepeatedTest(100)
    void invalidTurkishIdNumber() {
        String actual = turkishIdNumber.generateInvalid(faker);
        assertThat(actual).matches(IdNumberPatterns.TURKISH);
        assertThat(TurkishIdNumber.isValid(actual)).isFalse();
    }
}
