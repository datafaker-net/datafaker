package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class VietnameseProvidersTest {
    private final Faker vi = new Faker(new Locale("vi"));
    private final Faker en = new Faker(Locale.ENGLISH);

    @ParameterizedTest
    @ValueSource(strings = {
        "address.state_abbr", "address.city_prefix", "address.city_suffix", "address.street_suffix",
        "color.name",
        "job.field", "job.seniority", "job.position", "job.key_skills", "job.employment_type", "job.education_level",
        "food.allergens", "food.dish", "food.ingredients", "food.fruits", "food.vegetables",
        "food.spices", "food.measurements",
        "book.title", "book.author", "book.publisher", "book.genre",
        "university.degree", "university.prefix", "university.suffix", "university.place",
        "commerce.department", "commerce.brand",
        "gender.types", "gender.binary_types", "gender.short_binary_types",
        "weather.description",
        "compass.cardinal.word", "compass.ordinal.word", "compass.half-wind.word", "compass.quarter-wind.word",
        "compass.quarter-wind.abbreviation"
    })
    void vietnameseValuesDoNotFallBackToEnglish(String key) {
        List<String> vietnamese = list(vi, key);
        assertThat(vietnamese).isNotEmpty().doesNotContainAnyElementsOf(list(en, key));
    }

    @ParameterizedTest
    @ValueSource(strings = {"cardinal", "ordinal", "half-wind", "quarter-wind"})
    void everyCompassPointIsTranslated(String level) {
        int points = list(en, "compass." + level + ".word").size();
        assertThat(list(vi, "compass." + level + ".word")).hasSize(points).doesNotHaveDuplicates();
        assertThat(list(vi, "compass." + level + ".abbreviation")).hasSize(points).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @CsvSource({
        "11.25, bắc chếch đông, BcĐ",
        "56.25, đông bắc chếch đông, ĐBcĐ",
        "168.75, nam chếch đông, NcĐ",
        "258.75, tây chếch nam, TcN",
        "348.75, bắc chếch tây, BcT"
    })
    void quarterWindPointsFollowTheAzimuths(String azimuth, String word, String abbreviation) {
        int index = list(vi, "compass.quarter-wind.azimuth").indexOf(azimuth);
        assertThat(list(vi, "compass.quarter-wind.word").get(index)).isEqualTo(word);
        assertThat(list(vi, "compass.quarter-wind.abbreviation").get(index)).isEqualTo(abbreviation);
    }

    @ParameterizedTest
    @ValueSource(strings = {"direction", "abbreviation", "azimuth"})
    void compassUsesAllLevelsOfPoints(String key) {
        assertThat(list(vi, "compass." + key)).hasSameSizeAs(list(en, "compass." + key));
    }

    @Test
    void providersReturnVietnameseValues() {
        assertReturnsAll(list(vi, "color.name"), () -> vi.color().name());
        assertReturnsAll(list(vi, "food.dish"), () -> vi.food().dish());
        assertReturnsAll(list(vi, "book.title"), () -> vi.book().title());
        assertReturnsAll(list(vi, "weather.description"), () -> vi.weather().description());
        assertReturnsAll(list(vi, "gender.binary_types"), () -> vi.gender().binaryTypes());
        assertReturnsAll(list(vi, "gender.short_binary_types"), () -> vi.gender().shortBinaryTypes());
        assertReturnsAll(concat(list(vi, "compass.cardinal.word"), list(vi, "compass.ordinal.word"),
            list(vi, "compass.half-wind.word"), list(vi, "compass.quarter-wind.word")), () -> vi.compass().word());
        assertThat(uniqueValues(() -> vi.university().name(), 10))
            .allSatisfy(name -> assertThat(name).matches("(Trường Đại học|Học viện|Trường Cao đẳng) .+"));
        assertThat(uniqueValues(() -> vi.job().title(), 10))
            .allSatisfy(title -> assertThat(list(vi, "job.position")).anyMatch(title::startsWith));
    }

    private void assertReturnsAll(List<String> values, Supplier<String> generator) {
        assertThat(uniqueValues(generator, values.size())).containsExactlyInAnyOrderElementsOf(values);
    }

    private List<String> uniqueValues(Supplier<String> generator, int count) {
        return Stream.generate(vi.unique().of(generator)).limit(count).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<String> list(Faker faker, String key) {
        Object values = faker.fakeValuesService().fetchObject(key, faker.getContext());
        return values instanceof List ? (List<String>) values : List.of((String) values);
    }

    @SafeVarargs
    private static List<String> concat(List<String>... lists) {
        return Arrays.stream(lists).flatMap(List::stream).toList();
    }
}
