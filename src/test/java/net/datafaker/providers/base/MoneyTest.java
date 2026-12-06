package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Currency;
import java.util.Locale;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {
    private final Faker faker = new Faker();

    @Test
    void testCurrency() {
        assertThat(faker.money().currency()).isNotEmpty();
    }

    @Test
    void testCurrencyCode() {
        assertThat(faker.money().currencyCode()).isNotEmpty();
    }

    @Test
    void testNumericCode() {
        assertThat(faker.money().currencyNumericCode()).isNotEmpty();
    }

    @Test
    void testCurrencySymbol() {
        assertThat(faker.money().currencySymbol()).isNotEmpty();
    }

    @Test
    void seededFakersReturnSameCurrency() {
        Faker faker1 = new Faker(new Random(42));
        Faker faker2 = new Faker(new Random(42));

        for (int i = 0; i < 20; i++) {
            assertThat(faker1.money().currencyCode()).isEqualTo(faker2.money().currencyCode());
        }
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN",
        "zh-TW",
        "ja-JP",
        "ko-KR",
        "de-DE",
        "fr-FR"
    })
    void currencyAndSymbolUseFakerLocale(String localeTag) {
        Locale locale = Locale.forLanguageTag(localeTag);
        Currency drawn = Currency.getInstance(new Faker(locale, new Random(42)).money().currencyCode());

        assertThat(new Faker(locale, new Random(42)).money().currency())
            .isEqualTo(drawn.getDisplayName(locale));
        assertThat(new Faker(locale, new Random(42)).money().currencySymbol())
            .isEqualTo(drawn.getSymbol(locale));
    }

}
}
