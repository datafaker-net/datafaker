package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

import static net.datafaker.idnumbers.SouthKoreanIdNumber.get7thDigit;
import static net.datafaker.providers.base.IdNumber.GenderRequest.ANY;
import static org.assertj.core.api.Assertions.assertThat;

class SouthKoreanIdNumberTest {

    private static final DateTimeFormatter YYMMDD = DateTimeFormatter.ofPattern("yyMMdd");
    private static final Pattern D_6_D_7 = Pattern.compile("\\d{6}-\\d{7}");

    @RepeatedTest(100)
    void testValidKoKrRrn() {
        Faker f = new Faker(new Locale("en", "KR"));
        String rrn = f.idNumber().valid();

        // Check if contains other character than digit
        assertThat(rrn).matches(D_6_D_7);
        // Check date
        LocalDate date = LocalDate.parse(rrn.substring(0, 6), YYMMDD);
        int currentYear = LocalDate.now().getYear();
        assertThat(date.getYear()).isBetween(currentYear - 80, currentYear + 80);
    }

    @ParameterizedTest
    @CsvSource({
        "1890, MALE, false, 9", "1890, FEMALE, false, 0",
        "1899, MALE, false, 9", "1899, FEMALE, false, 0",
        "1900, MALE, false, 1", "1900, FEMALE, false, 2",
        "1985, MALE, false, 1", "1985, FEMALE, false, 2",
        "1999, MALE, false, 1", "1999, FEMALE, false, 2",
        "2000, MALE, false, 3", "2000, FEMALE, false, 4",
        "2005, MALE, false, 3", "2005, FEMALE, false, 4",
        "1890, MALE, true, 9", "1890, FEMALE, true, 0",
        "1900, MALE, true, 5", "1900, FEMALE, true, 6",
        "1985, MALE, true, 5", "1985, FEMALE, true, 6",
        "1999, MALE, true, 5", "1999, FEMALE, true, 6",
        "2000, MALE, true, 7", "2000, FEMALE, true, 8",
        "2005, MALE, true, 7", "2005, FEMALE, true, 8",
    })
    void seventhDigit(int year, Gender gender, boolean foreigner, int expected) {
        assertThat(get7thDigit(year, gender, foreigner)).isEqualTo(expected);
    }

    @Test
    void generatesMostlyCitizenNumbersAndSometimesForeignerNumbers() {
        BaseFaker faker = new BaseFaker(new Random(42));
        SouthKoreanIdNumber generator = new SouthKoreanIdNumber();
        int citizens = 0;
        int foreigners = 0;

        for (int i = 0; i < 1000; i++) {
            PersonIdNumber person = generator.generateValid(faker, new IdNumberRequest(0, 100, ANY));
            char digit = person.idNumber().charAt(7);
            if (isCitizenDigit(digit, person)) {
                citizens++;
            } else {
                assertThat(digit).as(person.idNumber()).isEqualTo(foreignerDigit(person));
                foreigners++;
            }
        }

        assertThat(citizens).isGreaterThan(900);
        assertThat(foreigners).isPositive();
    }

    @Test
    void generatesForeignerNumbersOnRequest() {
        BaseFaker faker = new BaseFaker(new Random(42));
        SouthKoreanIdNumber generator = new SouthKoreanIdNumber();

        for (int i = 0; i < 100; i++) {
            PersonIdNumber person = generator.generateValidForeigner(faker, new IdNumberRequest(0, 100, ANY));
            assertThat(person.idNumber()).matches(D_6_D_7);
            assertThat(person.idNumber().charAt(7)).as(person.idNumber()).isEqualTo(foreignerDigit(person));
        }
    }

    @RepeatedTest(10)
    void southKoreanForeignerRegistrationNumber() {
        String number = new BaseFaker().idNumber().southKoreanForeignerRegistrationNumber();

        assertThat(number).matches(D_6_D_7);
        assertThat(number.charAt(7)).as(number).isIn('5', '6', '7', '8');
    }

    private static boolean isCitizenDigit(char digit, PersonIdNumber person) {
        int year = person.birthDate().getYear();
        boolean male = person.gender() == Gender.MALE;
        char expected;
        if (year < 1900) expected = male ? '9' : '0';
        else if (year < 2000) expected = male ? '1' : '2';
        else expected = male ? '3' : '4';
        return digit == expected;
    }

    private static char foreignerDigit(PersonIdNumber person) {
        int year = person.birthDate().getYear();
        boolean male = person.gender() == Gender.MALE;
        return year < 2000 ? (male ? '5' : '6') : (male ? '7' : '8');
    }
}
