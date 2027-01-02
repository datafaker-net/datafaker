package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;

import java.util.regex.Pattern;

import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.digitAt;
import static net.datafaker.idnumbers.Utils.gender;

/**
 * Generator for Turkish identification numbers (T.C. Kimlik Numarası).
 * <p>
 * The number has 11 digits:
 * <ul>
 *   <li>the first digit is never 0</li>
 *   <li>the 10th digit is (7 * (d1 + d3 + d5 + d7 + d9) - (d2 + d4 + d6 + d8)) modulo 10</li>
 *   <li>the 11th digit is the sum of the first 10 digits modulo 10</li>
 * </ul>
 * The number does not encode a birthday or gender, so those values are random.
 * <p>
 * <b>References:</b>
 * <a href="https://en.wikipedia.org/wiki/Turkish_Identification_Number">Turkish Identification Number</a>
 */
public class TurkishIdNumber implements IdNumberGenerator {

    private static final Pattern FORMAT = Pattern.compile("[1-9]\\d{10}");

    @Override
    public String countryCode() {
        return "TR";
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumberRequest request) {
        String basis = basis(faker);
        return new PersonIdNumber(basis + checksum(basis), birthday(faker, request), gender(faker, request));
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        String basis = basis(faker);
        String checksum = checksum(basis);
        int wrongLastDigit = (digitAt(checksum, 1) + faker.number().numberBetween(1, 10)) % 10;
        return basis + checksum.charAt(0) + wrongLastDigit;
    }

    private static String basis(BaseProviders faker) {
        return faker.number().numberBetween(1, 10) + faker.number().digits(8);
    }

    /**
     * Calculates the two check digits for the first 9 digits.
     */
    static String checksum(String digits) {
        int odd = 0;
        int even = 0;
        for (int i = 0; i < 9; i++) {
            if (i % 2 == 0) {
                odd += digitAt(digits, i);
            } else {
                even += digitAt(digits, i);
            }
        }
        int tenth = Math.floorMod(odd * 7 - even, 10);
        int eleventh = (odd + even + tenth) % 10;
        return "" + tenth + eleventh;
    }

    /**
     * Checks the format of a Turkish identification number and its two check digits.
     */
    static boolean isValid(String idNumber) {
        return idNumber != null
            && FORMAT.matcher(idNumber).matches()
            && idNumber.endsWith(checksum(idNumber));
    }
}
