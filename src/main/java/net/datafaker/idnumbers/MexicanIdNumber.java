package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;
import net.datafaker.providers.base.Selection;

import java.time.LocalDate;

import static java.lang.String.format;
import static java.util.Locale.ROOT;
import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;

/**
 * Implementation based on the definition at
 * <a href="https://en.wikipedia.org/wiki/Unique_Population_Registry_Code">https://en.wikipedia.org/wiki/Unique_Population_Registry_Code</a>
 */
public class MexicanIdNumber implements IdNumberGenerator {

    @Override
    public String countryCode() {
        return "MX";
    }

    private static final String[] CHA = {
        "HEFA560427MVZRRL04",
        "DKEM193827HDQWEF05",
        "KAKS142444HNSSFAW6",
        "KSDF414424HNSDFAW6",
        "AKDF414424MSDSFAW6",
        "ADKF144424MNSDFCD6",
        "MYDF144424MDNFAW37",
        "AKKS414424MDAFDFW6",
        "WKDF144244HSDCNFA2",
        "AKSK414244HSDATT56",
        "QWDF414424HNSDVAW4",
        "AKDF144424MDEFVFA1"
    };
    private static final char[] CONSONANT = {'B', 'C', 'C', 'D', 'F',
        'G', 'H', 'J', 'K', 'L', 'L', 'M', 'N', 'N',
        'P', 'Q', 'R', 'S', 'T', 'V', 'W', 'X', 'Y', 'Z'
    };

    private static final char[] VOWEL = {'A', 'E', 'I', 'O', 'U'};

    private static final char[] LETTER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

    // State codes of the CURP catalogue (DOF, 23 October 1996); NE is for people born abroad
    private static final String[] STATES = {"AS", "BC", "BS", "CC", "CL",
        "CM", "CS", "CH", "DF", "DG", "GT", "GR",
        "HG", "JC", "MC", "MN", "MS", "NT", "NL",
        "OC", "PL", "QT", "QR", "SP", "SL", "SR",
        "TC", "TS", "TL", "VZ", "YN", "ZS", "NE",
    };

    private static final String CHECKSUM_ALPHABET = "0123456789ABCDEFGHIJKLMN\u00D1OPQRSTUVWXYZ";

    /**
     * Get A valid MEX CURP.
     *
     * <p>The first four letters are random: a consonant, a vowel and two consonants. The CURP replaces
     * the second letter with X when the first four letters form an inconvenient word, but none of
     * those words has this pattern, so the rule never applies here.
     *
     * @param faker faker
     * @return A valid MEX CURP.
     */
    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumberRequest request) {
        Gender gender = gender(faker, request);
        LocalDate birthday = birthday(faker, request);
        char[] birthDay = formatBirthday(birthday).toCharArray();
        final char[] ssn = new char[18];

        final Selection selection = faker.selection();
        ssn[0] = selection.oneOf(CONSONANT);
        ssn[1] = selection.oneOf(VOWEL);
        ssn[2] = selection.oneOf(CONSONANT);
        ssn[3] = selection.oneOf(CONSONANT);
        System.arraycopy(birthDay, 0, ssn, 4, 6);
        ssn[10] = genderCharacter(gender);
        System.arraycopy(selection.oneOf(STATES).toCharArray(), 0, ssn, 11, 2);
        ssn[13] = selection.oneOf(CONSONANT);
        ssn[14] = selection.oneOf(CONSONANT);
        ssn[15] = selection.oneOf(CONSONANT);
        // A digit for people born before 2000, any letter from 2000 on
        ssn[16] = (birthday.getYear() < 2000 ? '0' : selection.oneOf(LETTER));
        ssn[17] = String.valueOf(getChecksum(ssn)).charAt(0);
        return new PersonIdNumber(String.valueOf(ssn), birthday, gender);
    }

    private char genderCharacter(Gender gender) {
        return switch (gender) {
            case FEMALE -> 'M';
            case MALE -> 'H';
        };
    }

    /**
     * Get A invalid MEX CURP.
     *
     * @param faker faker
     * @return A invalid MEX CURP.
     */
    @Override
    public String generateInvalid(BaseProviders faker) {
        return faker.selection().oneOf(CHA);
    }

    /**
     * Formats given birthday to fit into ID Number
     */
    private String formatBirthday(LocalDate birthday) {
        return format(ROOT, "%02d%02d%02d", birthday.getYear() % 100, birthday.getMonthValue(), birthday.getDayOfMonth());
    }

    /**
     * Gets the Checksum.
     *
     * @param str input string
     * @return Checksum.
     * @throws IllegalArgumentException if a character before the last one is not in the CURP alphabet
     */
    static int getChecksum(char[] str) {
        int sum = 0;
        for (int i = 0; i < str.length - 1; i++) {
            int value = CHECKSUM_ALPHABET.indexOf(str[i]);
            if (value == -1) {
                throw new IllegalArgumentException("Not a CURP character: '" + str[i] + "' at position " + (i + 1));
            }
            sum += value * (str.length - i);
        }
        return (10 - sum % 10) % 10;
    }

}
