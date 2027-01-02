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

public class DutchIdNumberTest {
    private final DutchIdNumber dutchIdNumber = new DutchIdNumber();
    private final Faker faker = new Faker(new Locale("nl", "NL"));

    @Test
    void checksumMatchesKnownValues() {
        assertThat(DutchIdNumber.checksum("11122233")).isEqualTo(3);
        assertThat(DutchIdNumber.checksum("12345678")).isEqualTo(2);
    }

    @Test
    void checksumIsTenWhenNoLastDigitFits() {
        assertThat(DutchIdNumber.checksum("10000005")).isEqualTo(8);
        assertThat(DutchIdNumber.checksum("10000006")).isEqualTo(10);
        for (int lastDigit = 0; lastDigit < 10; lastDigit++) {
            assertThat(DutchIdNumber.isValid("10000006" + lastDigit)).isFalse();
        }
    }

    @Test
    void rejectsMalformedNumbers() {
        assertThat(DutchIdNumber.isValid("111222333")).isTrue();
        assertThat(DutchIdNumber.isValid("111222334")).isFalse();
        assertThat(DutchIdNumber.isValid("000000000")).isFalse();
        assertThat(DutchIdNumber.isValid("11122233")).isFalse();
        assertThat(DutchIdNumber.isValid(null)).isFalse();
    }

    @RepeatedTest(100)
    void validDutchIdNumber() {
        String actual = dutchIdNumber.generateValid(faker);
        assertThat(actual).matches(IdNumberPatterns.DUTCH);
        assertThat(DutchIdNumber.isValid(actual)).isTrue();
    }

    @RepeatedTest(100)
    void validUsesRequestedGenderAndAge() {
        PersonIdNumber female = dutchIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.FEMALE));
        assertThat(female.gender()).isEqualTo(FEMALE);
        assertThat(female.age()).isBetween(20, 30);
        assertThat(DutchIdNumber.isValid(female.idNumber())).isTrue();

        PersonIdNumber male = dutchIdNumber.generateValid(faker, new IdNumberRequest(20, 30, GenderRequest.MALE));
        assertThat(male.gender()).isEqualTo(MALE);
        assertThat(male.age()).isBetween(20, 30);
        assertThat(DutchIdNumber.isValid(male.idNumber())).isTrue();
    }

    @RepeatedTest(100)
    void invalidDutchIdNumber() {
        String actual = dutchIdNumber.generateInvalid(faker);
        assertThat(actual).matches(IdNumberPatterns.DUTCH);
        assertThat(DutchIdNumber.isValid(actual)).isFalse();
    }
}
