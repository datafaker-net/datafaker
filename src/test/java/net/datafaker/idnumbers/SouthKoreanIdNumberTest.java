package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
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
        "1890, MALE, 9", "1890, FEMALE, 0",
        "1899, MALE, 9", "1899, FEMALE, 0",
        "1900, MALE, 1", "1900, FEMALE, 2",
        "1985, MALE, 1", "1985, FEMALE, 2",
        "1999, MALE, 1", "1999, FEMALE, 2",
        "2000, MALE, 3", "2000, FEMALE, 4",
        "2005, MALE, 3", "2005, FEMALE, 4",
    })
    void seventhDigitOfKoreanCitizen(int year, Gender gender, int expected) {
        assertThat(get7thDigit(year, gender)).isEqualTo(expected);
    }

    @RepeatedTest(100)
    void generatedSeventhDigitIsKoreanCitizens() {
        PersonIdNumber person = new SouthKoreanIdNumber().generateValid(new BaseFaker(), new IdNumberRequest(0, 130, ANY));

        assertThat(person.idNumber().charAt(7))
            .as(person.idNumber())
            .isIn('1', '2', '3', '4', '9', '0');
    }
}
