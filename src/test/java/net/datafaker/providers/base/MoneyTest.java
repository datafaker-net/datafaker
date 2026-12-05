package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

import static java.nio.charset.StandardCharsets.UTF_8;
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

    /**
     * Identity hash codes are assigned once per JVM, so this needs fresh JVMs:
     * one that generates currencies right away, and one that computes unrelated hash codes first.
     */
    @Test
    void seededFakerReturnsSameCurrenciesInEveryJvm() throws IOException, InterruptedException {
        String expected = seededCurrencyCodesInFreshJvm(0);

        assertThat(seededCurrencyCodesInFreshJvm(1000)).isEqualTo(expected);
    }

    private static String seededCurrencyCodesInFreshJvm(int unrelatedHashCodes) throws IOException, InterruptedException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process process = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
            SeededCurrencyCodes.class.getName(), String.valueOf(unrelatedHashCodes))
            .redirectErrorStream(true)
            .start();
        String output = new String(process.getInputStream().readAllBytes(), UTF_8);
        assertThat(process.waitFor()).as(output).isZero();
        assertThat(output).isNotBlank();
        return output;
    }

    public static class SeededCurrencyCodes {
        public static void main(String[] args) {
            int unrelatedHashCodes = Integer.parseInt(args[0]);
            for (int i = 0; i < unrelatedHashCodes; i++) {
                new Object().hashCode();
            }
            for (long seed = 0; seed < 20; seed++) {
                System.out.println(new Faker(new Random(seed)).money().currencyCode());
            }
        }
    }
}
