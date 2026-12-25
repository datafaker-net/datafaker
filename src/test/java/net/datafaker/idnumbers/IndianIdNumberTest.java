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
    void validUsesRequestedGenderAndAge() {
        PersonIdNumber female = indianIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.FEMALE));
        assertThat(female.gender()).isEqualTo(FEMALE);
        assertThat(female.age()).isBetween(20, 30);
        assertThat(IndianIdNumber.isValid(female.idNumber())).isTrue();

        PersonIdNumber male = indianIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.MALE));
        assertThat(male.gender()).isEqualTo(MALE);
        assertThat(male.age()).isBetween(20, 30);
        assertThat(IndianIdNumber.isValid(male.idNumber())).isTrue();
    }

    @RepeatedTest(100)
    void invalidIndianIdNumber() {
        String actual = indianIdNumber.generateInvalid(faker);
        assertThat(actual).matches(IdNumberPatterns.INDIAN);
        assertThat(IndianIdNumber.isValid(actual)).isFalse();
    }
}
