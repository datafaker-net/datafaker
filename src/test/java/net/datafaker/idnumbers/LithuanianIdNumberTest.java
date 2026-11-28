package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.providers.base.IdNumber.GenderRequest;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Locale;

import static java.time.format.DateTimeFormatter.ofPattern;
import static net.datafaker.idnumbers.LithuanianIdNumber.firstDigit;
import static net.datafaker.idnumbers.LithuanianIdNumber.serialNumber;
import static net.datafaker.idnumbers.Utils.mod11TwoStageChecksum;
import static net.datafaker.providers.base.IdNumber.GenderRequest.ANY;
import static net.datafaker.providers.base.PersonIdNumber.Gender.FEMALE;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LithuanianIdNumberTest {
    private final Faker faker = new Faker(new Locale("lt", "LT"));
    private final LithuanianIdNumber generator = new LithuanianIdNumber();

    @RepeatedTest(100)
    void valid() {
        PersonIdNumber person = generator.generateValid(faker, new IdNumberRequest(0, 100, ANY));
        String pin = person.idNumber();

        assertThat(pin).matches("[1-6]\\d{10}");
        assertThat(pin.charAt(0) - '0').isEqualTo(firstDigit(person.birthDate().getYear(), person.gender()));
        assertThat(pin.substring(1, 7)).isEqualTo(person.birthDate().format(ofPattern("yyMMdd")));
        assertThat(pin.substring(7, 10)).isNotEqualTo("000");
        assertThat(pin.charAt(10) - '0').as(pin).isEqualTo(mod11TwoStageChecksum(pin.substring(0, 10)));
    }

    @ParameterizedTest
    @EnumSource(value = GenderRequest.class, names = {"FEMALE", "MALE"})
    void valid_respectsRequest(GenderRequest gender) {
        for (int i = 0; i < 20; i++) {
            PersonIdNumber person = generator.generateValid(faker, new IdNumberRequest(20, 30, gender));
            assertThat(person.age()).isBetween(20, 30);
            assertThat(person.gender().name()).isEqualTo(gender.name());
        }
    }

    @RepeatedTest(100)
    void invalid() {
        String pin = generator.generateInvalid(faker);

        assertThat(pin).matches("[1-6]\\d{10}");
        assertThat(LocalDate.parse(pin.substring(1, 7), ofPattern("yyMMdd"))).isNotNull();
        assertThat(pin.charAt(10) - '0').as(pin).isNotEqualTo(mod11TwoStageChecksum(pin.substring(0, 10)));
    }

    @RepeatedTest(100)
    void viaFakerApi() {
        String valid = faker.idNumber().valid();
        assertThat(valid.charAt(10) - '0').as(valid).isEqualTo(mod11TwoStageChecksum(valid.substring(0, 10)));

        String invalid = faker.idNumber().invalid();
        assertThat(invalid.charAt(10) - '0').as(invalid).isNotEqualTo(mod11TwoStageChecksum(invalid.substring(0, 10)));
    }

    @RepeatedTest(100)
    void serialNumber_isBetween001and999() {
        assertThat(serialNumber(faker)).matches("\\d{3}").isNotEqualTo("000");
    }

    @ParameterizedTest
    @ValueSource(ints = {1800, 1801, 1888, 1899})
    void firstDigit_18xx(int year) {
        assertThat(firstDigit(year, MALE)).isEqualTo(1);
        assertThat(firstDigit(year, FEMALE)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(ints = {1900, 1901, 1988, 1999})
    void firstDigit_19xx(int year) {
        assertThat(firstDigit(year, MALE)).isEqualTo(3);
        assertThat(firstDigit(year, FEMALE)).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(ints = {2000, 2001, 2088, 2099})
    void firstDigit_20xx(int year) {
        assertThat(firstDigit(year, MALE)).isEqualTo(5);
        assertThat(firstDigit(year, FEMALE)).isEqualTo(6);
    }

    @ParameterizedTest
    @ValueSource(ints = {1799, 2100})
    void firstDigit_outOfRange(int year) {
        assertThatThrownBy(() -> firstDigit(year, MALE))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Birth year %s is out of allowed range [1800, 2099]".formatted(year));
    }
}
