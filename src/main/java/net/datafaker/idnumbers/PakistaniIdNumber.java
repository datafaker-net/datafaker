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
 * A CNIC number has 13 digits, written as {@code 12345-1234567-1}. The first five digits give the area where the
 * cardholder is registered, the middle seven are random, and the last digit is odd for men and even for women.
 * The first digit is the province or region, from 1 to 8, where 8 is Azad Jammu and Kashmir. Only that digit is
 * checked: digits 2 to 5 are random, so a generated number can have an area code that is not in use.
 * <p>
 * <b>References:</b>
 * <a href="https://tribune.com.pk/story/1403682/theres-cnic-number-know/">meaning of the digits</a>,
 * <a href="https://paktoolspro.com/cnic-number-meaning-pakistan/">first digit 8 for Azad Jammu and Kashmir</a>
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
        int firstDigit = faker.number().numberBetween(1, 9);
        return new PersonIdNumber(cnic(faker, firstDigit, gender), birthday(faker, request), gender);
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        int firstDigit = faker.options().option(0, 9);
        return cnic(faker, firstDigit, Utils.randomGender(faker));
    }

    private static String cnic(BaseProviders faker, int firstDigit, Gender gender) {
        String genderDigit = faker.options().option(gender == MALE ? MALE_DIGITS : FEMALE_DIGITS);
        return firstDigit + faker.number().digits(4) + "-" + faker.number().digits(7) + "-" + genderDigit;
    }

    static boolean isValid(String cnic) {
        return cnic != null && CNIC.matcher(cnic).matches();
    }
}
