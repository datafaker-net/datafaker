package net.datafaker.providers.base;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class PassportTest {

    private static final String ALLOWED_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    /**
     * Intentionally doesn't use regular expressions:
     * otherwise, the same mistake could be made both in yml file and in the test.
     */
    @ParameterizedTest
    @CsvSource({
        "de-AT, 8, 8",
        "en-AU, 8, 8",
        "nl-BE, 8, 8",
        "bg-BG, 9, 9",
        "pt-BR, 8, 8",
        "en-CA, 8, 8",
        "zh-CN, 9, 9",
        "de-DE, 9, 9",
        "da-DK, 9, 9",
        "es-ES, 8, 9",
        "fi-FI, 9, 9",
        "fr-FR, 9, 9",
        "en-GB, 9, 9",
        "hr-HR, 9, 9",
        "en-IE, 9, 9",
        "ja-JP, 9, 9",
        "nl-NL, 9, 9",
        "en-US, 9, 9",
        "uz-UZ, 9, 9",
    })
    void containsOnlyCapitalLettersAndDigits(String locale, int minLength, int maxLength) {
        Passport passport = new BaseFaker(Locale.forLanguageTag(locale)).passport();

        for (int i = 0; i < 100; i++) {
            String number = passport.valid();
            assertThat(number).hasSizeBetween(minLength, maxLength);
            assertThat(ALLOWED_CHARACTERS.split("")).contains(number.split(""));
        }
    }

    @RepeatedTest(10)
    void testDefaultLocale() {
        assertThat(new BaseFaker().passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidDutch() {
        assertThat(new BaseFaker(new Locale("nl", "nl")).passport().valid())
            .hasSize(9)
            .doesNotContain("O")
            .matches(".*?\\d$");
    }

    @RepeatedTest(10)
    void testValidChinese() {
        assertThat(new BaseFaker(new Locale("zh", "CN")).passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidUnitedStates() {
        assertThat(new BaseFaker(new Locale("en", "US")).passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidAustralia() {
        assertThat(new BaseFaker(new Locale("en", "AU")).passport().valid())
            .hasSize(8)
            .matches("[A-Z][0-9]{7}");
    }

    @RepeatedTest(10)
    void testValidCanada() {
        assertThat(new BaseFaker(new Locale("en", "CA")).passport().valid())
            .hasSize(8);
    }

    @RepeatedTest(10)
    void testValidUnitedKingdom() {
        assertThat(new BaseFaker(new Locale("en", "GB")).passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidRepublicOfIreland() {
        assertThat(new BaseFaker(new Locale("en", "IE")).passport().valid())
            .hasSize(9);
    }


    @RepeatedTest(10)
    void testValidJapan() {
        assertThat(new BaseFaker(new Locale("ja")).passport().valid())
            .hasSize(9)
            .matches("[MT][A-Z][0-9]{7}");
    }

    @RepeatedTest(10)
    void testValidSpain() {
        assertThat(new BaseFaker(new Locale("es")).passport().valid())
            .matches("[A-Z0-9]{2,3}[0-9]{6}");
    }

    @RepeatedTest(10)
    void testValidBulgaria() {
        assertThat(new BaseFaker(new Locale("bg")).passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidFinland() {
        assertThat(new BaseFaker(new Locale("fi", "FI")).passport().valid())
            .hasSize(9);
    }

    @RepeatedTest(10)
    void testValidBrazil() {
        assertThat(new BaseFaker(new Locale("pt", "BR")).passport().valid())
            .hasSize(8)
            .matches("[A-Z]{2}[0-9]{6}");
    }

}
