package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

import static net.datafaker.providers.base.IdNumber.GenderRequest.ANY;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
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

    @RepeatedTest(100)
    void seventhDigitIsForKoreanCitizenOfBirthCenturyAndGender() {
        PersonIdNumber person = new SouthKoreanIdNumber().generateValid(new BaseFaker(), new IdNumberRequest(0, 130, ANY));
        int year = person.birthDate().getYear();
        boolean male = person.gender() == MALE;
        int expected = year < 1900 ? (male ? 9 : 0) : year < 2000 ? (male ? 1 : 2) : (male ? 3 : 4);

        assertThat(person.idNumber().charAt(7))
            .as("%s, born %s, %s", person.idNumber(), person.birthDate(), person.gender())
            .isEqualTo((char) ('0' + expected));
    }
}
