package net.datafaker.idnumbers;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber;
import net.datafaker.providers.base.PersonIdNumber.Gender;

import java.time.LocalDate;

import static net.datafaker.idnumbers.Utils.birthday;
import static net.datafaker.idnumbers.Utils.gender;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;

/**
 * Generate number of Resident Registration Number for Republic of Korea.
 * <p>
 * Implementation based on the description at
 * <a href="https://en.wikipedia.org/wiki/Resident_registration_number">Wikipedia - Resident registration number</a>
 */
public class SouthKoreanIdNumber implements IdNumberGenerator {
    /**
     * Roughly 1 in 20 generated numbers is a foreigner registration number,
     * close to the share of foreign residents in Korea's population.
     */
    private static final int FOREIGNER_ONE_IN = 20;

    @Override
    public String countryCode() {
        return "KR";
    }

    @Override
    public PersonIdNumber generateValid(BaseProviders f, IdNumberRequest request) {
        return generateValid(f, request, f.random().nextInt(FOREIGNER_ONE_IN) == 0);
    }

    /**
     * Generates a foreigner registration number (외국인등록번호): the same format as a
     * resident registration number, with a 7th digit of 5 to 8.
     * <p>
     * There are no foreigner digits for birth years before 1900, so if the request
     * allows such old ages, the number gets the citizen digit 9 or 0 instead.
     */
    public PersonIdNumber generateValidForeigner(BaseProviders f, IdNumberRequest request) {
        return generateValid(f, request, true);
    }

    private PersonIdNumber generateValid(BaseProviders f, IdNumberRequest request, boolean foreigner) {
        StringBuilder patternBuilder = new StringBuilder();
        LocalDate birthday = birthday(f, request);
        Gender gender = gender(f, request);

        // 1st to 6th digits indicate date of birth

        patternBuilder.append(generateDay(birthday));

        // Matches RRN Pattern ( ######-####### )
        patternBuilder.append('-');

        // 7th digit indicates birth century, gender and nationality
        patternBuilder.append(get7thDigit(birthday.getYear(), gender, foreigner));

        // From Oct 2020, 8 to 13 digits are randomized
        // 8th to 13th digits are random digits
        patternBuilder.append("######");

        String idNumber = f.numerify(patternBuilder.toString());
        return new PersonIdNumber(idNumber, birthday, gender);
    }

    static int get7thDigit(int year, Gender gender, boolean foreigner) {
        if (year < 1900) {
            // Male: 9 | Female: 0 (there are no foreigner digits for the 1800s)
            return gender == MALE ? 9 : 0;
        } else if (year < 2000) {
            // Citizen - Male: 1 | Female: 2, Foreigner - Male: 5 | Female: 6
            return (foreigner ? 5 : 1) + (gender == MALE ? 0 : 1);
        } else {
            // Citizen - Male: 3 | Female: 4, Foreigner - Male: 7 | Female: 8
            return (foreigner ? 7 : 3) + (gender == MALE ? 0 : 1);
        }
    }

    private String generateDay(LocalDate birthday) {
        final int year = birthday.getYear() % 100;
        final int month = birthday.getMonthValue();
        final int day = birthday.getDayOfMonth();
        final char[] res = new char[6];
        res[0] = (char) ('0' + (year / 10));
        res[1] = (char) ('0' + (year % 10));
        res[2] = (char) ('0' + (month / 10));
        res[3] = (char) ('0' + (month % 10));
        res[4] = (char) ('0' + (day / 10));
        res[5] = (char) ('0' + (day % 10));
        return String.valueOf(res);
    }

    @Override
    public String generateInvalid(BaseProviders faker) {
        return generateValid(faker) + "42";
    }
}
