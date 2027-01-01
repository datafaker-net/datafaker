package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.helpers.IdNumberPatterns;
import net.datafaker.providers.base.IdNumber.GenderRequest;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static net.datafaker.providers.base.PersonIdNumber.Gender.FEMALE;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
import static org.assertj.core.api.Assertions.assertThat;

class PakistaniIdNumberTest {
    private final PakistaniIdNumber pakistaniIdNumber = new PakistaniIdNumber();
    private final Faker faker = new Faker(new Locale("en", "PK"));

    @RepeatedTest(100)
    void validPakistaniIdNumber() {
        String actual = pakistaniIdNumber.generateValid(faker);
        assertThat(actual).matches(IdNumberPatterns.PAKISTANI);
        assertThat(PakistaniIdNumber.isValid(actual)).isTrue();
    }

    @RepeatedTest(100)
    void lastDigitMatchesRequestedGender() {
        PersonIdNumber female = pakistaniIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.FEMALE));
        assertThat(female.gender()).isEqualTo(FEMALE);
        assertThat(female.age()).isBetween(20, 30);
        assertThat(female.idNumber()).matches(".*-[02468]");

        PersonIdNumber male = pakistaniIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.MALE));
        assertThat(male.gender()).isEqualTo(MALE);
        assertThat(male.age()).isBetween(20, 30);
        assertThat(male.idNumber()).matches(".*-[13579]");
    }

    @RepeatedTest(100)
    void invalidPakistaniIdNumber() {
        String actual = pakistaniIdNumber.generateInvalid(faker);
        assertThat(actual).matches(IdNumberPatterns.PAKISTANI).matches("[09].*");
        assertThat(PakistaniIdNumber.isValid(actual)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PK", "PAK"})
    void idNumberProviderUsesCnicForPakistaniLocales(String country) {
        Faker pkFaker = new Faker(new Locale("en", country));
        assertThat(pkFaker.idNumber().valid()).matches(IdNumberPatterns.PAKISTANI).satisfies(
            cnic -> assertThat(PakistaniIdNumber.isValid(cnic)).isTrue());
        assertThat(pkFaker.idNumber().invalid()).matches(IdNumberPatterns.PAKISTANI).satisfies(
            cnic -> assertThat(PakistaniIdNumber.isValid(cnic)).isFalse());
        assertThat(pkFaker.idNumber().valid(new IdNumberRequest(20, 30, GenderRequest.ANY)).idNumber())
            .matches(IdNumberPatterns.PAKISTANI);
    }

    @ParameterizedTest
    @ValueSource(strings = {"34201-0891231-8", "42201-0397640-8", "34201-0891231-0", "82101-0891231-7"})
    void acceptsValidNumbers(String cnic) {
        assertThat(PakistaniIdNumber.isValid(cnic)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "3420108912318", "04201-0891231-8", "94201-0891231-8", "34201-0891231-88"})
    void rejectsOtherNumbers(String cnic) {
        assertThat(PakistaniIdNumber.isValid(cnic)).isFalse();
    }
}
