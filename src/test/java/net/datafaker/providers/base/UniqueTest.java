package net.datafaker.providers.base;

import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class UniqueTest {

    private BaseFaker faker = new BaseFaker(new Locale("test"));

    private static final List<String> defaultValues = List.of(
        "firstValue",
        "secondValue",
        "thirdValue",
        "fourthValue",
        "fifthValue"
    );

    @Test
    void fetchFromYaml_shouldReturnValuesInRandomOrderUsingRandomService() {
        String key = "unique.values";

        RandomService randomService = Mockito.spy(new RandomService(new Random()));
        doCallRealMethod().when(randomService).nextInt(anyInt(), anyInt());

        faker = new BaseFaker(new Locale("test"), randomService);

        Set<String> results = Set.of(
            faker.unique().fetchFromYaml(key),
            faker.unique().fetchFromYaml(key),
            faker.unique().fetchFromYaml(key),
            faker.unique().fetchFromYaml(key),
            faker.unique().fetchFromYaml(key)
        );

        assertThat(results)
            .hasSize(5)
            .containsAll(defaultValues);

        verify(randomService).nextInt(0, 4);
        verify(randomService).nextInt(0, 3);
        verify(randomService).nextInt(0, 2);
        verify(randomService).nextInt(0, 1);
        verify(randomService).nextInt(0, 0);
        verifyNoMoreInteractions(randomService);
    }

    @Test
    void fetchFromYaml_shouldThrowExceptionWhenAllPossibleValuesHaveBeenReturned() {
        String key = "unique.single-value";

        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("theOnlyValue");
        assertThatThrownBy(() -> faker.unique().fetchFromYaml(key))
            .hasMessage("All possible values have been generated for key unique.single-value under locale test");
    }

    @Test
    void returnsDuplicateValueOnce(@TempDir Path tempDir) throws IOException {
        Path file = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                unique:
                  duplicates: ["theSameValue", "theSameValue"]
            """);
        faker = new BaseFaker(Locale.ENGLISH);
        faker.addPath(Locale.ENGLISH, file);
        String key = "unique.duplicates";

        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("theSameValue");
        assertThatThrownBy(() -> faker.unique().fetchFromYaml(key))
            .hasMessage("All possible values have been generated for key unique.duplicates under locale en");
    }

    @Test
    void concurrentThreadsTakeDifferentValues(@TempDir Path tempDir) throws Exception {
        List<Integer> values = IntStream.range(0, 1000).boxed().toList();
        Path file = Files.writeString(tempDir.resolve("custom.yml"), "en: {faker: {unique: {many: " + values + "}}}");
        faker = new BaseFaker(Locale.ENGLISH);
        faker.addPath(Locale.ENGLISH, file);

        // the number of values must be a multiple of the number of threads, otherwise the last ones wait forever
        int threads = 5;
        CyclicBarrier sameMoment = new CyclicBarrier(threads);
        Queue<String> taken = new ConcurrentLinkedQueue<>();
        Callable<Boolean> takeOne = () -> {
            sameMoment.await();
            return taken.add(faker.unique().fetchFromYaml("unique.many"));
        };

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        executor.invokeAll(Collections.nCopies(values.size(), takeOne));
        executor.shutdown();

        assertThat(taken).hasSize(values.size()).doesNotHaveDuplicates();
    }

    @Test
    void fetchFromYaml_shouldReturnValuesBasedOnKeyAndLocale() {
        String firstKey = "unique.first-same-locale-value";
        String secondKey = "unique.second-same-locale-value";

        String expectedValue = "theSameValue";

        assertThat(faker.unique().fetchFromYaml(firstKey)).isEqualTo(expectedValue);
        assertThat(faker.unique().fetchFromYaml(secondKey)).isEqualTo(expectedValue);
        faker.getContext().setCurrentLocale(new Locale("test_EE"));
        assertThat(faker.unique().fetchFromYaml(firstKey)).isEqualTo(expectedValue);
        assertThat(faker.unique().fetchFromYaml(secondKey)).isEqualTo(expectedValue);
    }

    @Test
    void fetchFromYaml_shouldThrowExceptionWhenNoValuesFoundForKey() {
        assertThatThrownBy(() -> faker.unique().fetchFromYaml("unique.nonexistent-values"))
            .hasMessage("No values found for key unique.nonexistent-values");
    }

    @Test
    void fetchFromYaml_shouldThrowExceptionWhenNonListValueFoundForKey() {
        assertThatThrownBy(() -> faker.unique().fetchFromYaml("unique"))
            .hasMessage("No values found for key unique");
    }

    @Test
    void fetchFromYaml_shouldThrowExceptionWhenListOfListsFoundForKey() {
        assertThatThrownBy(() -> faker.unique().fetchFromYaml("unique.list-of-lists"))
            .hasMessage("No values found for key unique.list-of-lists");
    }

    @Test
    void fetchFromYaml_shouldNotInterfereWithValuesReturnedFromOtherFakers() {
        String key = "unique.values";

        for (int x = 0; x < defaultValues.size(); x++) {
            faker.unique().fetchFromYaml(key);
        }

        String result = faker.unique().resolve(key);

        assertThat(defaultValues).contains(result);
    }

    @Test
    void fetchFromYaml_shouldConvertIntegersToStrings() {
        assertThat(faker.unique().fetchFromYaml("unique.valid-integer"))
            .isEqualTo("123");
    }

    @Test
    void fetchFromYaml_shouldConvertDecimalsToStrings() {
        assertThat(faker.unique().fetchFromYaml("unique.valid-decimal"))
            .isEqualTo("12.34");
    }

    @Test
    void fetchFromYaml_shouldConvertBooleansToStrings() {
        assertThat(faker.unique().fetchFromYaml("unique.valid-boolean"))
            .isEqualTo("true");
    }

}
