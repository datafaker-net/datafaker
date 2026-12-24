package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;

import java.util.regex.Pattern;

import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.digitAt;
import static net.datafaker.idnumbers.Utils.gender;

/**
 * Generator for Indian Aadhaar numbers.
 * <p>
 * An Aadhaar number is a 12-digit identity number issued by UIDAI:
 * <ul>
 *   <li>the first digit is 2-9 (Aadhaar numbers never start with 0 or 1)</li>
 *   <li>the last digit is a Verhoeff check digit</li>
 * </ul>
 * The number does not encode a birthday or gender, so those values are random.
 * <p>
 * <b>References:</b>
 * <a href="https://en.wikipedia.org/wiki/Aadhaar">Aadhaar</a>,
 * <a href="https://en.wikipedia.org/wiki/Verhoeff_algorithm">Verhoeff algorithm</a>
 */
public class IndianIdNumber implements IdNumberGenerator {

    private static final Pattern AADHAAR = Pattern.compile("[2-9]\\d{11}");

    private static final int[][] MULTIPLICATION = {
        {0, 1, 2, 3, 4, 5, 6, 7, 8, 9},
        {1, 2, 3, 4, 0, 6, 7, 8, 9, 5},
        {2, 3, 4, 0, 1, 7, 8, 9, 5, 6},
        {3, 4, 0, 1, 2, 8, 9, 5, 6, 7},
        {4, 0, 1, 2, 3, 9, 5, 6, 7, 8},
        {5, 9, 8, 7, 6, 0, 4, 3, 2, 1},
        {6, 5, 9, 8, 7, 1, 0, 4, 3, 2},
        {7, 6, 5, 9, 8, 2, 1, 0, 4, 3},
        {8, 7, 6, 5, 9, 3, 2, 1, 0, 4},
        {9, 8, 7, 6, 5, 4, 3, 2, 1, 0}
    };

    private static final int[][] PERMUTATION = {
        {0, 1, 2, 3, 4, 5, 6, 7, 8, 9},
        {1, 5, 7, 6, 2, 8, 3, 0, 9, 4},
        {5, 8, 0, 3, 7, 9, 6, 1, 4, 2},
        {8, 9, 1, 6, 0, 4, 3, 5, 2, 7},
        {9, 4, 5, 3, 1, 2, 6, 8, 7, 0},
        {4, 2, 8, 6, 5, 7, 3, 9, 0, 1},
        {2, 7, 9, 3, 8, 0, 6, 4, 1, 5},
        {7, 0, 4, 6, 9, 1, 3, 2, 5, 8}
    };

    private static final int[] INVERSE = {0, 4, 3, 2, 1, 5, 6, 7, 8, 9};

    @Override
    public String countryCode() {
        return "IN";
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumberRequest request) {
        String basis = basis(faker);
        return new PersonIdNumber(basis + checksum(basis), birthday(faker, request), gender(faker, request));
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        String basis = basis(faker);
        int wrongChecksum = (checksum(basis) + faker.number().numberBetween(1, 10)) % 10;
        return basis + wrongChecksum;
    }

    private static String basis(BaseProviders faker) {
        return faker.number().numberBetween(2, 10) + faker.number().digits(10);
    }

    /**
     * Calculates the Verhoeff check digit for the given digits.
     */
    static int checksum(String digits) {
        int c = 0;
        int length = digits.length();
        for (int i = 0; i < length; i++) {
            c = MULTIPLICATION[c][PERMUTATION[(i + 1) % 8][digitAt(digits, length - 1 - i)]];
        }
        return INVERSE[c];
    }

    /**
     * Checks the format of an Aadhaar number and its Verhoeff check digit.
     */
    static boolean isValid(String aadhaar) {
        if (aadhaar == null || !AADHAAR.matcher(aadhaar).matches()) {
            return false;
        }
        int c = 0;
        int length = aadhaar.length();
        for (int i = 0; i < length; i++) {
            c = MULTIPLICATION[c][PERMUTATION[i % 8][digitAt(aadhaar, length - 1 - i)]];
        }
        return c == 0;
    }
}
