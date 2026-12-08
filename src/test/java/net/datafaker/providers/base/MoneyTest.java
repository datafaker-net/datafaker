package net.datafaker.providers.base;

import net.datafaker.Faker;
import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Currency;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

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
    void currencyExpressionsDelegateToMoney() {
        Faker expressionFaker = new Faker(new Random(42));
        Faker moneyFaker = new Faker(new Random(42));
        Set<String> codes = Currency.getAvailableCurrencies().stream().map(Currency::getCurrencyCode).collect(Collectors.toSet());

        for (int i = 0; i < 20; i++) {
            assertThat(expressionFaker.expression("#{currency.code}")).isEqualTo(moneyFaker.money().currencyCode()).isIn(codes);
            assertThat(expressionFaker.expression("#{currency.numeric_code}")).isEqualTo(moneyFaker.money().currencyNumericCode());
            assertThat(expressionFaker.expression("#{currency.name}")).isEqualTo(moneyFaker.money().currency());
            assertThat(expressionFaker.expression("#{currency.symbol}")).isEqualTo(moneyFaker.money().currencySymbol());
        }
    }

    @Test
    void numericCodeIsNeverZero() {
        // XFO and XFU have no numeric code, so a missing filter draws "000" about once in 115 calls.
        for (int i = 0; i < 2000; i++) {
            assertThat(faker.money().currencyNumericCode()).matches("\\d{3}").isNotEqualTo("000");
        }
    }

    @ParameterizedTest
    @CsvSource({
        "USD, en, $",
        "USD, zh-CN, US$",
        "CNY, zh-CN, ¥",
        "JPY, zh-CN, JP¥"
    })
    void currencyExpressionsUseFakerLocale(String currencyCode, String localeTag, String symbol) {
        Locale locale = Locale.forLanguageTag(localeTag);
        Currency currency = Currency.getInstance(currencyCode);
        int seed = seedDrawing(currency);

        assertThat(new Faker(locale, new Random(seed)).expression("#{currency.symbol}")).isEqualTo(symbol);
        assertThat(new Faker(locale, new Random(seed)).expression("#{currency.name}")).isEqualTo(currency.getDisplayName(locale));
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
        "USD, zh-CN",
        "USD, zh-TW",
        "USD, ja-JP",
        "USD, ko-KR",
        "USD, de-DE",
        "USD, fr-FR",
        "EUR, zh-Hant"
    })
    void currencyAndSymbolUseFakerLocale(String currencyCode, String localeTag) {
        Locale locale = Locale.forLanguageTag(localeTag);
        Currency currency = Currency.getInstance(currencyCode);
        int seed = seedDrawing(currency);

        assertThat(new Faker(locale, new Random(seed)).money().currency()).isEqualTo(currency.getDisplayName(locale));
        assertThat(new Faker(locale, new Random(seed)).money().currencySymbol()).isEqualTo(currency.getSymbol(locale));
    }

    // Looks up a seed whose first draw is the given currency; a hard-coded one could shift with the JDK's currency table.
    private static int seedDrawing(Currency currency) {
        Faker probe = new Faker();
        for (int seed = 0; seed < 10_000; seed++) {
            probe.getContext().setRandomService(new RandomService(new Random(seed)));
            if (currency.getCurrencyCode().equals(probe.money().currencyCode())) {
                return seed;
            }
        }
        return fail("no seed draws " + currency.getCurrencyCode());
    }
}
