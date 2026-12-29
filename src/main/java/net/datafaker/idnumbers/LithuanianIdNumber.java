package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static java.lang.String.format;
import static java.util.Locale.ROOT;
import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;
import static net.datafaker.idnumbers.Utils.mod11TwoStageChecksum;
import static net.datafaker.idnumbers.Utils.randomGender;

/**
 * Lithuanian personal identification number ("Asmens kodas" in Lithuanian)
 * <p>
 * The number is 11 digits: {@code G YYMMDD NNN C}, where
 * <ul>
 *     <li>{@code G} signifies gender and birth century (1/2 - 1800s, 3/4 - 1900s, 5/6 - 2000s; odd for males, even for females)</li>
 *     <li>{@code YYMMDD} is the birth date</li>
 *     <li>{@code NNN} is a serial number (001-999)</li>
 *     <li>{@code C} is a modulus 11 checksum digit (see {@link Utils#mod11TwoStageChecksum(String)})</li>
 * </ul>
 * <p>
 * See <a href="https://lt.wikipedia.org/wiki/Asmens_kodas">Asmens kodas</a>
 * and <a href="https://en.wikipedia.org/wiki/National_identification_number#Lithuania">Lithuanian identification number</a>
 */
public class LithuanianIdNumber implements IdNumberGenerator {
    private static final DateTimeFormatter BIRTHDAY_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");

    @Override
    public String countryCode() {
        return "LT";
    }

    @Override
    public String generateInvalid(final BaseProviders faker) {
        LocalDate birthday = faker.timeAndDate().birthday();
        String digits = basePart(faker, birthday, randomGender(faker));
        return digits + (mod11TwoStageChecksum(digits) + 1) % 10;
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumberRequest request) {
        LocalDate birthday = birthday(faker, request);
        Gender gender = gender(faker, request);
        String digits = basePart(faker, birthday, gender);
        String idNumber = digits + mod11TwoStageChecksum(digits);
        return new PersonIdNumber(idNumber, birthday, gender);
    }

    private String basePart(BaseProviders faker, LocalDate birthday, Gender gender) {
        return firstDigit(birthday.getYear(), gender) +
            BIRTHDAY_FORMAT.format(birthday) +
            serialNumber(faker);
    }

    /**
     * Serial number of people born on the same day, starting from 001
     */
    static String serialNumber(BaseProviders faker) {
        return format(ROOT, "%03d", faker.number().numberBetween(1, 1000));
    }

    static int firstDigit(int birthYear, Gender gender) {
        int digit = switch (birthYear / 100) {
            case 18 -> 1;
            case 19 -> 3;
            case 20 -> 5;
            default -> throw new IllegalStateException("Birth year %s is out of allowed range [1800, 2099]".formatted(birthYear));
        };
        return switch (gender) {
            case FEMALE -> digit + 1;
            case MALE -> digit;
        };
    }
}
