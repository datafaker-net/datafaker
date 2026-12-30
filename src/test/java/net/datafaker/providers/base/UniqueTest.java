package net.datafaker.providers.base;

import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class UniqueTest {

    private static final int THREADS = 5;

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
    void returnsValuesAgainAfterReset() {
        String key = "unique.single-value";
        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("theOnlyValue");

        faker.unique().reset();

        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("theOnlyValue");
    }

    @Test
    void returnsDuplicateValueOnce(@TempDir Path tempDir) throws IOException {
        faker = new BaseFaker(Locale.ENGLISH);
        addYamlValues(tempDir, "[theSameValue, theSameValue]");
        String key = "unique.custom";

        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("theSameValue");
        assertThatThrownBy(() -> faker.unique().fetchFromYaml(key))
            .hasMessage("All possible values have been generated for key unique.custom under locale en");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[second]", "[first, second]", "[\"#{options.option 'first','second'}\"]"})
    void returnsValuesAddedAfterFirstCall(String added, @TempDir Path tempDir) throws IOException {
        faker = new BaseFaker(Locale.ENGLISH);
        addYamlValues(tempDir, "[first]");
        assertThat(faker.unique().fetchFromYaml("unique.custom")).isEqualTo("first");

        addYamlValues(tempDir, added);
        assertThat(faker.unique().fetchFromYaml("unique.custom")).isEqualTo("second");
    }

    @Test
    void doesNotRepeatValuesOfEarlierLists(@TempDir Path tempDir) throws IOException {
        faker = new BaseFaker(Locale.ENGLISH);
        String key = "unique.custom";
        addYamlValues(tempDir, "[first]");
        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("first");
        addYamlValues(tempDir, "[second]");
        assertThat(faker.unique().fetchFromYaml(key)).isEqualTo("second");

        addYamlValues(tempDir, "[first, second]");
        assertThatThrownBy(() -> faker.unique().fetchFromYaml(key))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("All possible values have been generated for key unique.custom under locale en");
    }

    private void addYamlValues(Path dir, String values) throws IOException {
        Path file = Files.createTempFile(dir, "custom", ".yml");
        faker.addPath(Locale.ENGLISH, Files.writeString(file, "en: {faker: {unique: {custom: " + values + "}}}"));
    }

    @Test
    void concurrentThreadsTakeDifferentValues(@TempDir Path tempDir) throws Exception {
        List<Integer> values = IntStream.range(0, 1000).boxed().toList();
        faker = new BaseFaker(Locale.ENGLISH);
        addYamlValues(tempDir, values.toString());

        assertThat(takeConcurrently(() -> faker.unique().fetchFromYaml("unique.custom"), values.size()))
            .hasSameSizeAs(values)
            .doesNotHaveDuplicates();
    }

    @Test
    void concurrentThreadsTakeAddedValues(@TempDir Path tempDir) throws Exception {
        List<Integer> values = IntStream.range(0, 1000).boxed().toList();
        faker = new BaseFaker(Locale.ENGLISH);
        addYamlValues(tempDir, "[first]");
        assertThat(faker.unique().fetchFromYaml("unique.custom")).isEqualTo("first");
        addYamlValues(tempDir, values.toString());

        assertThat(takeConcurrently(() -> faker.unique().fetchFromYaml("unique.custom"), values.size()))
            .hasSameSizeAs(values)
            .doesNotHaveDuplicates();
    }

    @Test
    void concurrentThreadsTakeDifferentGeneratedValues() throws Exception {
        AtomicInteger counter = new AtomicInteger();
        // every value is generated several times in a row, once per thread
        Supplier<Integer> unique = faker.unique().of(() -> counter.getAndIncrement() / THREADS);

        assertThat(takeConcurrently(unique, 1000)).hasSize(1000).doesNotHaveDuplicates();
    }

    // count must be a multiple of the number of threads, otherwise the last ones wait forever
    private static <T> Queue<T> takeConcurrently(Supplier<T> supplier, int count) throws InterruptedException {
        CyclicBarrier sameMoment = new CyclicBarrier(THREADS);
        Queue<T> taken = new ConcurrentLinkedQueue<>();
        Callable<Boolean> takeOne = () -> {
            sameMoment.await();
            return taken.add(supplier.get());
        };

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        executor.invokeAll(Collections.nCopies(count, takeOne));
        executor.shutdown();
        return taken;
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

    @Test
    void evaluatesExpressionsFromYaml() {
        faker = new BaseFaker(Locale.ENGLISH);

        // the list contains only expressions for female and male first names
        List<String> names = Stream.generate(() -> faker.unique().fetchFromYaml("name.first_name")).limit(1000).toList();

        assertThat(names).doesNotHaveDuplicates().noneMatch(name -> name.contains("#{"));
    }

    @Test
    void failsWhenExpressionsGiveNoNewValues(@TempDir Path tempDir) throws IOException {
        faker = new BaseFaker(Locale.ENGLISH);
        addYamlValues(tempDir, "[\"#{options.option 'a','b'}\"]");
        String key = "unique.custom";

        assertThat(List.of(faker.unique().fetchFromYaml(key), faker.unique().fetchFromYaml(key)))
            .containsExactlyInAnyOrder("a", "b");
        assertThatThrownBy(() -> faker.unique().fetchFromYaml(key))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 10000 retries, unique values generated: 2");
    }

    @Test
    void skipsRepeatedValuesOfGenerator() {
        AtomicInteger counter = new AtomicInteger();
        Supplier<String> unique = faker.unique().of(() -> String.valueOf(counter.getAndIncrement() / 2));

        for (int i = 0; i < 100_000; i++) {
            assertThat(unique.get()).isEqualTo(String.valueOf(i));
        }
    }

    @Test
    void remembersAllReturnedValues() {
        AtomicInteger counter = new AtomicInteger();
        Supplier<String> unique = faker.unique().of(() -> String.valueOf(counter.getAndIncrement() % 1000));
        for (int i = 0; i < 1000; i++) {
            unique.get();
        }

        assertThatThrownBy(unique::get)
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 10010 retries, unique values generated: 1000");
    }

    @Test
    void failsWhenGeneratorHasNoNewValues() {
        Supplier<String> unique = faker.unique().of(() -> "same");

        assertThat(unique.get()).isEqualTo("same");
        assertThatThrownBy(unique::get)
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 10000 retries, unique values generated: 1");
    }

    @Test
    void doesNotReturnExcludedValues() {
        AtomicInteger counter = new AtomicInteger();
        Supplier<String> unique = faker.unique().of(() -> String.valueOf(counter.getAndIncrement() % 4), List.of("0", "2", "2"));

        assertThat(unique.get()).isEqualTo("1");
        assertThat(unique.get()).isEqualTo("3");
        assertThatThrownBy(unique::get)
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 10000 retries, unique values generated: 2");
    }

    @Test
    void comparesObjectsWithEquals() {
        record Person(int id) {
            @Override
            public String toString() {
                return "same text";
            }
        }
        AtomicInteger counter = new AtomicInteger();
        Supplier<Person> unique = faker.unique().of(() -> new Person(counter.getAndIncrement() / 2));

        assertThat(unique.get()).isEqualTo(new Person(0));
        assertThat(unique.get()).isEqualTo(new Person(1));
    }

    @Test
    void givesUpAfterMaxRetries() {
        AtomicInteger calls = new AtomicInteger();
        Supplier<String> unique = faker.unique().of(() -> {
            calls.incrementAndGet();
            return "same";
        }, 5);

        assertThat(unique.get()).isEqualTo("same");
        assertThatThrownBy(unique::get)
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 5 retries, unique values generated: 1");
        assertThat(calls).hasValue(6);
    }

    @Test
    void combinesExcludedValuesAndMaxRetries() {
        AtomicInteger counter = new AtomicInteger();
        Supplier<Integer> unique = faker.unique().of(() -> counter.getAndIncrement() % 2, List.of(0), 5);

        assertThat(unique.get()).isEqualTo(1);
        assertThatThrownBy(unique::get)
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("No new value after 5 retries, unique values generated: 1");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveMaxRetries(int maxRetries) {
        assertThatThrownBy(() -> faker.unique().of(() -> "same", maxRetries))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("maxRetries must be positive: " + maxRetries);
    }
}
