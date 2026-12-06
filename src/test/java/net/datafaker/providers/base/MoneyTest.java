package net.datafaker.providers.base;

import net.datafaker.Faker;
import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
        "zh-CN, 美元, US$",
        "zh-TW, 美元, US$",
        "ja-JP, 米ドル, $",
        "ko-KR, 미국 달러, US$",
        "de-DE, US-Dollar, $",
        "fr-FR, dollar des États-Unis, $US"
    })
    void currencyAndSymbolUseFakerLocale(String localeTag, String expectedName, String expectedSymbol) {
        Locale locale = Locale.forLanguageTag(localeTag);
        int seed = seedDrawingUsd();

        assertThat(new Faker(locale, new Random(seed)).money().currency()).isEqualTo(expectedName);
        assertThat(new Faker(locale, new Random(seed)).money().currencySymbol()).isEqualTo(expectedSymbol);
    }

    // Looks up a seed whose first draw is USD; a hard-coded one could shift with the JDK's currency table.
    private static int seedDrawingUsd() {
        Faker probe = new Faker();
        for (int seed = 0; ; seed++) {
            probe.getContext().setRandomService(new RandomService(new Random(seed)));
            if ("USD".equals(probe.money().currencyCode())) {
                return seed;
            }
        }
    }

}
