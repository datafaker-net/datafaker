package net.datafaker.idnumbers;

import static java.util.stream.Collectors.joining;
import static java.util.stream.IntStream.concat;
import static net.datafaker.providers.base.PersonIdNumber.Gender.FEMALE;
import static net.datafaker.providers.base.PersonIdNumber.Gender.MALE;

import java.time.LocalDate;
import java.util.stream.IntStream;

import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.IdNumber;
import net.datafaker.providers.base.IdNumber.IdNumberRequest;
import net.datafaker.providers.base.PersonIdNumber.Gender;

public class Utils {
    private static final int[] MOD11_WEIGHTS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 1};
    private static final int[] MOD11_WEIGHTS2 = {3, 4, 5, 6, 7, 8, 9, 1, 2, 3};

    static LocalDate birthday(BaseProviders faker, IdNumberRequest request) {
        return faker.timeAndDate().birthday(request.minAge(), request.maxAge());
    }

    static Gender gender(BaseProviders faker, IdNumberRequest request) {
        IdNumber.GenderRequest gender = request.gender();
        return switch (gender) {
            case FEMALE -> FEMALE;
            case MALE -> MALE;
            case ANY -> randomGender(faker);
        };
    }

    static Gender randomGender(BaseProviders faker) {
        return faker.bool().bool() ? FEMALE : MALE;
    }

    static int digitAt(String text, int index) {
        return digit(text.charAt(index));
    }

    static int digit(char c) {
        return c - '0';
    }

    /**
     * @return the sum of each digit of {@code text} multiplied by the weight at the same index
     */
    public static int multiply(String text, int[] weights) {
        int checksum = 0;
        for (int i = 0; i < text.length(); i++) {
            checksum += digitAt(text, i) * weights[i];
        }
        return checksum;
    }

    /**
     * Two-stage modulo 11 checksum, used by Estonian and Lithuanian personal codes.
     * <p>
     * The digits are multiplied by weights {@code 1,2,3,4,5,6,7,8,9,1} and the sum is divided by 11.
     * If the remainder is 10, the digits are multiplied by weights {@code 3,4,5,6,7,8,9,1,2,3} instead.
     * If the remainder is 10 again, the checksum is 0.
     *
     * @param digits the first 10 digits of a personal code
     * @return the checksum digit
     * @throws IllegalArgumentException if {@code digits} is not 10 characters long
     */
    static int mod11TwoStageChecksum(String digits) {
        if (digits.length() != MOD11_WEIGHTS.length) {
            throw new IllegalArgumentException("Expected %s digits, but got: \"%s\"".formatted(MOD11_WEIGHTS.length, digits));
        }
        int checksum = multiply(digits, MOD11_WEIGHTS) % 11;
        if (checksum != 10) return checksum;
        return multiply(digits, MOD11_WEIGHTS2) % 11 % 10;
    }

    static String join(IntStream chars1, IntStream chars2, IntStream chars3, int maxLength) {
        return concat(chars1, concat(chars2, chars3))
            .limit(maxLength)
            .mapToObj(c -> (char) c)
            .map(Object::toString)
            .collect(joining());
    }

}
