package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber;
import net.datafaker.providers.base.PersonIdNumber;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static java.lang.Character.getNumericValue;
import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;

/**
 * Hungarian personal identification number
 * <p>
 * The structure of such number is GYYMMDDXXXC, whereas
 * <ul>
 *  <li>G indicates century of birth and gender,</li>
 *  <li>YYMMDD indicates birth year, month and day,</li>
 *  <li>XXX is the serial number, and</li>
 *  <li>C is a checksum digit.</li>
 * </ul>
 * <p>
 * The checksum digit is the weighted sum of the first 10 digits modulo 11.
 * The weights are 1, 2, ..., 10 for people born before 1997, and 10, 9, ..., 1 for people born later.
 * <p>
 * See <a href="https://en.wikipedia.org/wiki/National_identification_number#Hungary">Hungarian identification number</a>
 * and <a href="https://hu.wikipedia.org/wiki/Szem%C3%A9lyi_azonos%C3%ADt%C3%B3">személyi azonosító</a>
 */
public class HungarianIdNumber implements IdNumberGenerator {

    private static final DateTimeFormatter BIRTHDAY_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final LocalDate REVERSED_WEIGHTS_SINCE = LocalDate.of(1997, 1, 1);

    @Override
    public String countryCode() {
        return "HU";
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        String validIdNumber = generateValid(faker);
        String basePart = validIdNumber.substring(0, 10);
        int validCheckDigit = getNumericValue(validIdNumber.charAt(10));
        int invalidCheckDigit = (validCheckDigit + 1) % 10;
        return basePart + invalidCheckDigit;
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumber.IdNumberRequest request) {
        LocalDate birthday = birthday(faker, request);
        PersonIdNumber.Gender gender = gender(faker, request);
        int checkDigit;
        String basePart;
        do {
            basePart = basePart(faker, birthday, gender);
            checkDigit = getCheckDigit(basePart, birthday);
        } while (checkDigit == 10);

        String idNumber = basePart + checkDigit;
        return new PersonIdNumber(idNumber, birthday, gender);
    }

    private String basePart(BaseProviders faker, LocalDate birthday, PersonIdNumber.Gender gender) {
        return firstDigit(birthday.getYear(), gender) +
            BIRTHDAY_FORMAT.format(birthday) +
            faker.number().digits(3);
    }

    static int getCheckDigit(String basePart, LocalDate birthday) {
        boolean reversedWeights = !birthday.isBefore(REVERSED_WEIGHTS_SINCE);
        char[] numbers = basePart.toCharArray();
        int sum = 0;
        for (int i = 0; i < numbers.length; i++) {
            int weight = reversedWeights ? numbers.length - i : i + 1;
            sum += getNumericValue(numbers[i]) * weight;
        }

        return sum % 11;
    }

    static int firstDigit(int birthYear, PersonIdNumber.Gender gender) {
        return switch (gender) {
            case MALE -> isInRange(birthYear) ? 1 : 3;
            case FEMALE -> isInRange(birthYear) ? 2 : 4;
        };
    }

    private static boolean isInRange(int birthYear) {
        return birthYear >= 1900 && birthYear <= 1999;
    }

}
