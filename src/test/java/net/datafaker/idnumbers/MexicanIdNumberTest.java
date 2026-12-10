package net.datafaker.idnumbers;

import net.datafaker.Faker;
import net.datafaker.providers.base.IdNumber;
import net.datafaker.providers.base.IdNumber.GenderRequest;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MexicanIdNumberTest {

    private static final Pattern REGEX = Pattern.compile(
        "[A-Z]{4}\\d{6}[HM][A-Z]{5}[A-Z,0-9]\\d");
    private static final Pattern CURP = Pattern.compile(
        "[A-Z][AEIOUX][A-Z]{2}\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])[HM]" +
            "(AS|BC|BS|CC|CL|CM|CS|CH|DF|DG|GT|GR|HG|JC|MC|MN|MS|NT|NL|OC|PL|QT|QR|SP|SL|SR|TC|TS|TL|VZ|YN|ZS|NE)" +
            "[B-DF-HJ-NP-TV-Z]{3}[0-9A-Z]\\d");
    private static final Faker faker = new Faker(new Locale("es", "MX"));
    private final IdNumber idNumber = faker.idNumber();
    private final MexicanIdNumber generator = new MexicanIdNumber();

    @RepeatedTest(100)
    void valid() {
        assertThat(idNumber.valid()).matches(CURP);
    }

    @RepeatedTest(100)
    void validEncodesBirthdayAndGender() {
        PersonIdNumber person = generator.generateValid(faker, new IdNumberRequest(0, 100, GenderRequest.ANY));
        String curp = person.idNumber();

        assertThat(curp).matches(CURP);
        assertThat(curp.substring(4, 10)).isEqualTo(person.birthDate().format(DateTimeFormatter.ofPattern("yyMMdd")));
        assertThat(curp.charAt(10)).isEqualTo(person.gender() == MALE ? 'H' : 'M');
        assertThat(Character.isDigit(curp.charAt(16))).isEqualTo(person.birthDate().getYear() < 2000);
    }

    @Test
    void anyLetterForPeopleBornFrom2000() {
        IdNumberRequest bornFrom2000 = new IdNumberRequest(0, 20, GenderRequest.ANY);
        Set<Character> letters = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            letters.add(generator.generateValid(faker, bornFrom2000).idNumber().charAt(16));
        }
        assertThat(letters).allMatch(c -> c >= 'A' && c <= 'Z').containsAnyOf('A', 'E', 'I', 'O', 'U');
    }

    @Test
    void checksumOfPublishedCurps() {
        // Examples from the English and Spanish Wikipedia articles on the CURP. The second one is for a
        // person born from 2000, with a letter before the check digit.
        assertThat(MexicanIdNumber.getChecksum("HEGG560427MVZRRL04".toCharArray())).isEqualTo(4);
        assertThat(MexicanIdNumber.getChecksum("RACW050729MMCSHNA2".toCharArray())).isEqualTo(2);
        // Example from the documentation of python-stdnum (stdnum.mx.curp)
        assertThat(MexicanIdNumber.getChecksum("BOXW310820HNERXN09".toCharArray())).isEqualTo(9);
    }

    @Test
    void checksumCountsEnyeBetweenNAndO() {
        // A CURP writes an Ñ of a name as X, but the check digit alphabet keeps it between N (23) and
        // O (25). With weight 18 in the first position, each step adds 18 to the sum, so the check
        // digit goes from 6 to 8 to 0.
        assertThat(MexicanIdNumber.getChecksum("NEGG560427MVZRRL06".toCharArray())).isEqualTo(6);
        assertThat(MexicanIdNumber.getChecksum("\u00D1EGG560427MVZRRL08".toCharArray())).isEqualTo(8);
        assertThat(MexicanIdNumber.getChecksum("OEGG560427MVZRRL00".toCharArray())).isEqualTo(0);
    }

    @Test
    void checksumRejectsCharactersOutsideTheAlphabet() {
        assertThatThrownBy(() -> MexicanIdNumber.getChecksum("hEGG560427MVZRRL04".toCharArray()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Not a CURP character: 'h' at position 1");
    }

    @RepeatedTest(100)
    void invalid() {
        assertThat(idNumber.invalid()).matches(REGEX);
    }
}
