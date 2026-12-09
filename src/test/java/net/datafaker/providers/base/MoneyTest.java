package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Comparator;
import java.util.Currency;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {
    private final Faker faker = new Faker();

    @Test
    void currency() {
        assertThat(faker.money().currency()).isNotEmpty();
    }

    @Test
    void currencyCode() {
        assertThat(faker.money().currencyCode()).isNotEmpty();
    }

    @Test
    void numericCode() {
        assertThat(faker.money().currencyNumericCode())
            .isNotEmpty()
            .matches("\\d{3}");
    }

    @Test
    void currencySymbol() {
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
        assertThat(Money.availableCurrencies()).hasSizeGreaterThan(100);

        for (Currency currency : Money.availableCurrencies()) {
            String currencyCode = new Faker(picking(currency)).money().currencyNumericCode();
            assertThat(currencyCode).matches("\\d{3}");

            assertThat(currencyCode)
                .as("Currencies without numeric code should be filtered out, such as XFO and XFU")
                .isNotEqualTo("000");
        }
    }

    @Test
    void obsoleteCurrenciesAreExcluded() {
        assertThat(Money.availableCurrencies()).map(Currency::getCurrencyCode)
            .doesNotContain("ATS", "BEF", "CYP", "DEM", "EEK", "ESP", "FIM", "FRF", "GRD", "IEP", "ITL",
                "LTL", "LUF", "LVL", "MTL", "NLG", "PTE", "SIT", "SKK");
    }

    @Test
    void codesWithoutACountryAreExcluded() {
        assertThat(Money.availableCurrencies()).map(Currency::getCurrencyCode)
            .doesNotContain("XAU", "XAG", "XPT", "XPD", "XDR", "XBA", "XBB", "XBC", "XBD", "XSU", "XUA",
                "XFO", "XFU", "XTS", "XXX");
    }

    @Test
    void fundCodesAreExcluded() {
        assertThat(Money.availableCurrencies()).map(Currency::getCurrencyCode)
            .doesNotContain("BOV", "CHE", "CHW", "CLF", "COU", "MXV", "USN", "USS", "UYI");
    }

    @Test
    void currenciesSharedBySeveralCountriesAreKept() {
        assertThat(Money.availableCurrencies()).map(Currency::getCurrencyCode)
            .contains("EUR", "USD", "XAF", "XCD", "XOF", "XPF");
    }

    @Test
    void availableCurrenciesAreSortedAndDistinct() {
        assertThat(Money.availableCurrencies())
            .doesNotHaveDuplicates()
            .doesNotContainNull()
            .isSortedAccordingTo(Comparator.comparing(Currency::getCurrencyCode));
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

        Faker localeFaker = new Faker(locale, picking(currency));
        assertThat(localeFaker.expression("#{currency.symbol}")).isEqualTo(symbol);
        assertThat(localeFaker.expression("#{currency.name}")).isEqualTo(currency.getDisplayName(locale));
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
        Random picker = picking(currency);
        Faker currencyFaker = new Faker(locale, picker);

        assertThat(currencyFaker.money().currency()).isEqualTo(currency.getDisplayName(locale));
        assertThat(currencyFaker.money().currencySymbol()).isEqualTo(currency.getSymbol(locale));
    }

    /** A {@link Random} that makes {@link Money} pick the given currency; any other draw returns 0. */
    private static Random picking(Currency currency) {
        int index = Money.availableCurrencies().indexOf(currency);
        assertThat(index).as(() -> "Money cannot return " + currency).isNotNegative();
        return new Random() {
            @Override
            public int nextInt(int bound) {
                return bound == Money.availableCurrencies().size() ? index : 0;
            }
        };
    }
}
