package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;

import java.util.Locale;
import java.util.regex.Pattern;

import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.digitAt;
import static net.datafaker.idnumbers.Utils.gender;
import static net.datafaker.idnumbers.Utils.multiply;

/**
 * Generator for Dutch citizen service numbers (burgerservicenummer, BSN).
 * <p>
 * A BSN has 9 digits and can start with 0. It must pass a variant of the "eleven test" (elfproef):
 * the sum of the digits multiplied by 9, 8, 7, 6, 5, 4, 3, 2 and -1 is divisible by 11.
 * <p>
 * The number does not encode a birthday or gender, so those values are random.
 * <p>
 * <b>References:</b>
 * <a href="https://nl.wikipedia.org/wiki/Burgerservicenummer">Burgerservicenummer</a>
 */
public class DutchIdNumber implements IdNumberGenerator {

    private static final Pattern FORMAT = Pattern.compile("(?!0{9})\\d{9}");
    private static final int[] WEIGHTS = {9, 8, 7, 6, 5, 4, 3, 2};

    @Override
    public String countryCode() {
        return "NL";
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

    /**
     * Generates the first 8 digits, skipping those for which no single check digit exists.
     */
    private static String basis(BaseProviders faker) {
        String basis;
        do {
            basis = String.format(Locale.ROOT, "%08d", faker.number().numberBetween(1_000_000, 100_000_000));
        } while (checksum(basis) == 10);
        return basis;
    }

    /**
     * Calculates the check digit for the first 8 digits. The result is 10 if no check digit exists.
     */
    static int checksum(String digits) {
        return multiply(digits, WEIGHTS) % 11;
    }

    /**
     * Checks the format of a BSN and whether it passes the eleven test.
     */
    static boolean isValid(String bsn) {
        return bsn != null
            && FORMAT.matcher(bsn).matches()
            && checksum(bsn.substring(0, 8)) == digitAt(bsn, 8);
    }
}
