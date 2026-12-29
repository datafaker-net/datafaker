package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;

import java.util.regex.Pattern;

import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;

/**
 * Generator for Pakistani CNIC (Computerised National Identity Card) numbers.
 * <p>
 * A CNIC number is a 13-digit identity number issued by NADRA, written as {@code 12345-1234567-1}:
 * <ul>
 *   <li>the first 5 digits are the locality, and the first of them is the province or territory: 1 Khyber Pakhtunkhwa,
 *   2 former FATA, 3 Punjab, 4 Sindh, 5 Balochistan, 6 Islamabad, 7 Gilgit-Baltistan, 8 Azad Jammu and Kashmir</li>
 *   <li>the next 7 digits are a serial number</li>
 *   <li>the last digit is the gender: odd for male, even (including 0) for female</li>
 * </ul>
 * The number has no check digit and does not encode a birthday, so the birthday is random.
 * <p>
 * <b>References:</b>
 * <a href="https://en.wikipedia.org/wiki/CNIC_(Pakistan)">CNIC</a>,
 * <a href="https://tribune.com.pk/story/1403682/theres-cnic-number-know/">meaning of the digits</a>
 */
public class PakistaniIdNumber implements IdNumberGenerator {

    private static final Pattern CNIC = Pattern.compile("[1-8]\\d{4}-\\d{7}-\\d");
    private static final String[] MALE_DIGITS = {"1", "3", "5", "7", "9"};
    private static final String[] FEMALE_DIGITS = {"0", "2", "4", "6", "8"};

    @Override
    public String countryCode() {
        return "PK";
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumberRequest request) {
        Gender gender = gender(faker, request);
        int province = faker.number().numberBetween(1, 9);
        return new PersonIdNumber(cnic(faker, province, gender), birthday(faker, request), gender);
    }

    /**
     * Generates a number in the CNIC format whose first digit is not used by any province or territory.
     */
    @Override
    public String generateInvalid(BaseProviders faker) {
        int unknownProvince = faker.options().option(0, 9);
        return cnic(faker, unknownProvince, Utils.randomGender(faker));
    }

    private static String cnic(BaseProviders faker, int province, Gender gender) {
        String genderDigit = faker.options().option(gender == MALE ? MALE_DIGITS : FEMALE_DIGITS);
        return province + faker.number().digits(4) + "-" + faker.number().digits(7) + "-" + genderDigit;
    }

    /**
     * Checks the format of a CNIC number and its province digit. Every last digit is valid, because it only tells the gender.
     */
    static boolean isValid(String cnic) {
        return cnic != null && CNIC.matcher(cnic).matches();
    }
}
