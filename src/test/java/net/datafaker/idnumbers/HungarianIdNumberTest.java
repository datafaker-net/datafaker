package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.IdNumber.GenderRequest;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static net.datafaker.providers.base.PersonIdNumber.Gender.FEMALE;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
import static org.assertj.core.api.Assertions.assertThat;

class HungarianIdNumberTest {
    private final BaseFaker faker = new BaseFaker();
    private final HungarianIdNumber hungarianIdNumber = new HungarianIdNumber();

    @RepeatedTest(10)
    void validUsesRequestedAgeAndGender() {
        PersonIdNumber female = hungarianIdNumber.generateValid(faker, new IdNumberRequest(1, 10, GenderRequest.FEMALE));
        assertThat(female.gender()).isEqualTo(FEMALE);
        assertThat(female.age()).isBetween(1, 10);
        assertThat(female.idNumber()).startsWith("4" + DateTimeFormatter.ofPattern("yyMMdd").format(female.birthDate()));

        PersonIdNumber male = hungarianIdNumber.generateValid(faker, new IdNumberRequest(30, 40, GenderRequest.MALE));
        assertThat(male.gender()).isEqualTo(MALE);
        assertThat(male.age()).isBetween(30, 40);
        assertThat(male.idNumber()).startsWith(HungarianIdNumber.firstDigit(male.birthDate().getYear(), MALE) + DateTimeFormatter.ofPattern("yyMMdd").format(male.birthDate()));
    }

    @Test
    void firstDigit() {
        assertThat(HungarianIdNumber.firstDigit(1899, MALE)).isEqualTo(3);
        assertThat(HungarianIdNumber.firstDigit(1900, MALE)).isEqualTo(1);
        assertThat(HungarianIdNumber.firstDigit(1901, MALE)).isEqualTo(1);
        assertThat(HungarianIdNumber.firstDigit(1899, FEMALE)).isEqualTo(4);
        assertThat(HungarianIdNumber.firstDigit(1900, FEMALE)).isEqualTo(2);
        assertThat(HungarianIdNumber.firstDigit(1901, FEMALE)).isEqualTo(2);
        assertThat(HungarianIdNumber.firstDigit(1999, MALE)).isEqualTo(1);
        assertThat(HungarianIdNumber.firstDigit(2000, MALE)).isEqualTo(3);
        assertThat(HungarianIdNumber.firstDigit(1999, FEMALE)).isEqualTo(2);
        assertThat(HungarianIdNumber.firstDigit(2000, FEMALE)).isEqualTo(4);
    }

    @Test
    void checkDigit() {
        // born before 1997: (1*k1 + 2*k2 + ... + 10*k10) mod 11
        assertThat(HungarianIdNumber.getCheckDigit("1800330123", LocalDate.of(1980, 3, 30))).isEqualTo(7);
        assertThat(HungarianIdNumber.getCheckDigit("1650505789", LocalDate.of(1965, 5, 5))).isEqualTo(9);
        assertThat(HungarianIdNumber.getCheckDigit("2961231456", LocalDate.of(1996, 12, 31))).isEqualTo(5);
        assertThat(HungarianIdNumber.getCheckDigit("1961231000", LocalDate.of(1996, 12, 31))).isEqualTo(10);
        // born after 1996: (10*k1 + 9*k2 + ... + 1*k10) mod 11
        assertThat(HungarianIdNumber.getCheckDigit("2970101001", LocalDate.of(1997, 1, 1))).isEqualTo(3);
        assertThat(HungarianIdNumber.getCheckDigit("4060627123", LocalDate.of(2006, 6, 27))).isEqualTo(7);
        assertThat(HungarianIdNumber.getCheckDigit("3200229042", LocalDate.of(2020, 2, 29))).isEqualTo(6);
    }

    @RepeatedTest(10)
    void validHasElevenDigitsWithCheckDigit() {
        assertValidIdNumber(hungarianIdNumber.generateValid(faker, new IdNumberRequest(60, 80, GenderRequest.ANY)));
        assertValidIdNumber(hungarianIdNumber.generateValid(faker, new IdNumberRequest(1, 20, GenderRequest.ANY)));
    }

    private static void assertValidIdNumber(PersonIdNumber person) {
        String idNumber = person.idNumber();
        assertThat(idNumber).matches("[1-4]\\d{10}");
        assertThat(idNumber.substring(1, 7)).isEqualTo(DateTimeFormatter.ofPattern("yyMMdd").format(person.birthDate()));

        boolean bornBefore1997 = person.birthDate().isBefore(LocalDate.of(1997, 1, 1));
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            int weight = bornBefore1997 ? i + 1 : 10 - i;
            sum += Character.getNumericValue(idNumber.charAt(i)) * weight;
        }
        assertThat(sum % 11).isLessThan(10);
        assertThat(Character.getNumericValue(idNumber.charAt(10))).isEqualTo(sum % 11);
    }
}
