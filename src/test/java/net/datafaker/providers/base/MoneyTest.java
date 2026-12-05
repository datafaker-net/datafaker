package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.Currency;
import java.util.List;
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
    void seededFakerPicksCurrencyFromListSortedByCode() {
        List<String> sortedCodes = Currency.getAvailableCurrencies().stream()
            .map(Currency::getCurrencyCode)
            .sorted(Comparator.naturalOrder())
            .toList();

        for (long seed = 0; seed < 20; seed++) {
            String expected = sortedCodes.get(new Random(seed).nextInt(sortedCodes.size()));
            assertThat(new Faker(new Random(seed)).money().currencyCode())
                .as("seed %s", seed)
                .isEqualTo(expected);
        }
    }

}
