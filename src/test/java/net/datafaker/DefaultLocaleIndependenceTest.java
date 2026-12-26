package net.datafaker;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Changes the JVM default locale, so it must not run concurrently with other tests.
 */
@Isolated
class DefaultLocaleIndependenceTest {
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private Locale originalDefault;

    @BeforeEach
    void rememberDefaultLocale() {
        originalDefault = Locale.getDefault();
    }

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(originalDefault);
    }

    @Test
    void albanianIdNumberUsesAsciiDigits() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
        Faker faker = new Faker(Locale.forLanguageTag("sq-AL"));

        assertThat(faker.idNumber().valid()).matches("[A-Z0-9][0-9]{8}[A-Z]");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "bg-BG", "en-ZA", "es-MX", "fr-FR", "it-IT", "lt-LT",
        "mk-MK", "nb-NO", "ro-MD", "ro-RO", "sv-SE"
    })
    void idNumbersDoNotDependOnDefaultNumberingSystem(String localeTag) {
        Locale.setDefault(Locale.ROOT);
        List<String> expected = generateIdNumbers(localeTag);

        Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
        assertThat(generateIdNumbers(localeTag)).isEqualTo(expected);
    }

    private static List<String> generateIdNumbers(String localeTag) {
        Faker faker = new Faker(Locale.forLanguageTag(localeTag), new Random(42));
        return List.of(faker.idNumber().valid(), faker.idNumber().invalid());
    }

    @Test
    void httpResponseBodyMatchesUppercaseContentTypes() {
        Locale.setDefault(TURKISH);

        assertThat(new Faker().http().responseBody("APPLICATION/XML")).startsWith("<?xml");
        assertThat(new Faker().http().responseBody("TEXT/HTML; charset=UTF-8")).containsIgnoringCase("<html");
    }

    @Test
    void generatedValuesDoNotDependOnTheDefaultLocale() {
        assertSameUnderTurkishDefault(faker -> faker.aws().albARN());
        assertSameUnderTurkishDefault(faker -> faker.aws().albTargetGroupARN());
        assertSameUnderTurkishDefault(faker -> faker.animal().species());
        assertSameUnderTurkishDefault(faker -> faker.tea().variety());
    }

    private void assertSameUnderTurkishDefault(Function<Faker, String> generator) {
        Locale.setDefault(Locale.ROOT);
        String expected = generateMany(generator);
        Locale.setDefault(TURKISH);
        assertThat(generateMany(generator)).isEqualTo(expected);
    }

    private static String generateMany(Function<Faker, String> generator) {
        Faker faker = new Faker(Locale.ENGLISH, new Random(42));
        StringBuilder values = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            values.append(generator.apply(faker)).append('\n');
        }
        return values.toString();
    }
}
