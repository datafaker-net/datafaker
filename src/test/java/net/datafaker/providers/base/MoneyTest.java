package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;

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
    void currencyExpressionsDelegateToMoney() {
        assertThat(faker.expression("#{currency.code}")).matches("[A-Z]{3}");
        assertThat(faker.expression("#{currency.numeric_code}")).isNotEmpty();
        assertThat(faker.expression("#{currency.name}")).isNotEmpty();
        assertThat(faker.expression("#{currency.symbol}")).isNotEmpty();
    }

    @Test
    void seededFakersReturnSameCurrency() {
        Faker faker1 = new Faker(new Random(42));
        Faker faker2 = new Faker(new Random(42));

        for (int i = 0; i < 20; i++) {
            assertThat(faker1.money().currencyCode()).isEqualTo(faker2.money().currencyCode());
        }
    }
}
