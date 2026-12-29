package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber;
import net.datafaker.providers.base.PersonIdNumber;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static java.lang.Long.parseLong;
import static java.lang.String.format;
import static java.util.Locale.ROOT;
import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;

/**
 * Generates ID numbers for French citizens and Residents
 * <p>
 * See <a href="https://en.wikipedia.org/wiki/INSEE_code">INSEE code</a>.
 */
public class FrenchIdNumber implements IdNumberGenerator {
    @Override
    public String countryCode() {
        return "FR";
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders faker, IdNumber.IdNumberRequest request) {
        LocalDate birthday = birthday(faker, request);
        PersonIdNumber.Gender gender = gender(faker, request);
        String basePart = basePart(faker, birthday, gender);
        return new PersonIdNumber(basePart + controlKey(basePart), birthday, gender);
    }

    /**
     * The id number is 'syymmlloookkk cc'.
     * <ul>
     *   <li>s : gender (1=male, 2=female)</li>
     *   <li>yymm : year and month of birth</li>
     *   <li>llooo : birth department code and city/town code</li>
     *   <li>kkk : birth number for the same date and location</li>
     * </ul>
     *
     * P.S. "ll" comes from <a href="https://en.wikipedia.org/wiki/Departments_of_France">Departments of France</a>
     */
    private String basePart(BaseProviders faker, LocalDate birthday, PersonIdNumber.Gender gender) {
        return genderNumber(gender) + birthDate(birthday) + birthLocation(faker, birthday) + birthNumber(faker);
    }

    private String genderNumber(PersonIdNumber.Gender gender) {
        return PersonIdNumber.Gender.MALE.equals(gender) ? "1" : "2";
    }

    private String birthDate(LocalDate birthday) {
        return birthday.format(DateTimeFormatter.ofPattern("yyMM"));
    }

    /**
     * Department and city/town codes: 2 + 3 characters in metropolitan France, 3 + 2 characters overseas.
     * Corsica was department 20 until it was split into 2A and 2B in 1976.
     *
     * @see <a href="https://xml.insee.fr/schema/nir.html">Structure of the number, by INSEE (in French)</a>
     */
    private String birthLocation(BaseProviders faker, LocalDate birthday) {
        String corsica = birthday.getYear() < 1976 ? "20" : "2[AB]";
        String department = faker.regexify("0[1-9]|1\\d|2[1-9]|[3-8]\\d|9[0-5]|" + corsica + "|97[1-6]");
        String town = department.length() == 3
            ? format(ROOT, "%02d", faker.number().numberBetween(1, 100))
            : format(ROOT, "%03d", faker.number().numberBetween(1, 1000));
        return department + town;
    }

    private String birthNumber(BaseProviders faker) {
        return format(ROOT, "%03d", faker.number().numberBetween(1, 1000));
    }

    String controlKey(String basePart) {
        long basePartLong = parseLong(basePart.replace("2A","19").replace("2B","18"));
        long controlKey = 97 - (basePartLong % 97);
        return format(ROOT, "%02d", controlKey);
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        return generateValid(faker).substring(0, 13) + "98";
    }
}
