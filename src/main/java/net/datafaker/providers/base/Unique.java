package net.datafaker.providers.base;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * This class contains methods that ensure uniqueness across separate invocations.
 * <p>
 * This can be helpful for unit tests and automated tests where certain values need to be different.
 *
 * @since 1.6.0
 */
public class Unique extends AbstractProvider<BaseProviders> {

    private static final int MIN_RETRIES = 10_000;

    private final Map<Locale, Map<String, YamlValues>> valuesByKeyAndLocale = new ConcurrentHashMap<>();

    public Unique(BaseProviders faker) {
        super(faker);
    }

    /**
     * Returns a random value from the YAML files that is guaranteed to be unique for the given key and locale set on
     * the current faker instance.
     * <p>
     * Since unique values are tracked by both the key and the locale, manually changing the locale could cause
     * this method to return the same value for a given key if there is not a separate locale for the given key.
     * <p>
     * This method is thread-safe: threads sharing a faker instance never get the same value for a key and locale.
     * <p>
     * If the list contains expressions, they are evaluated and values are generated as in {@link #of(Supplier)}.
     *
     * @param key the key of the values to fetch from the YAML files
     * @return a unique random value based on {@code key} and the current locale
     * @throws NoSuchElementException if {@code key} does not correspond to a list of valid data types in the YAML
     *                                files, or if all possible values found for {@code key} and current locale
     *                                have been returned
     */
    public String fetchFromYaml(String key) {
        Locale locale = faker.getContext().getLocale();
        Map<String, YamlValues> valuesByKey = valuesByKeyAndLocale.computeIfAbsent(locale, l -> new ConcurrentHashMap<>());

        YamlValues values = valuesByKey.computeIfAbsent(key, k -> yamlValues(k, Set.of()));
        String value = values.next().get();
        if (value != null) {
            return value;
        }
        if (valuesByKey.compute(key, (k, current) -> current == values ? reload(k, values) : current) == values) {
            throw new NoSuchElementException("All possible values have been generated for key %s under locale %s".formatted(
                key,
                locale));
        }
        return fetchFromYaml(key);
    }

    /**
     * Allows {@link #fetchFromYaml(String)} to return all values again, for all keys and locales.
     * <p>
     * Suppliers returned by {@link #of(Supplier)} are not affected.
     *
     * @since 3.1.0
     */
    public void reset() {
        valuesByKeyAndLocale.clear();
    }

    // returns the same object if the YAML has no new values
    private YamlValues reload(String key, YamlValues usedUp) {
        return usedUp.known().containsAll(fetchValues(key)) ? usedUp : yamlValues(key, usedUp.known());
    }

    private YamlValues yamlValues(String key, Set<String> returned) {
        List<String> values = fetchValues(key);
        Set<String> known = new HashSet<>(returned);
        known.addAll(values);
        return new YamlValues(uniqueValues(key, values, returned), known);
    }

    private Supplier<String> uniqueValues(String key, List<String> values, Set<String> returned) {
        if (values.stream().anyMatch(value -> value.contains("#{"))) {
            return of(() -> resolve(key), returned);
        }
        values.removeAll(returned);
        // same order as picking the values one by one
        for (int i = values.size() - 1; i >= 0; i--) {
            Collections.swap(values, i, faker.random().nextInt(0, i));
        }
        Collections.reverse(values);
        return new ConcurrentLinkedQueue<>(values)::poll;
    }

    /**
     * Returns a supplier that never returns the same value twice.
     * <p>
     * Values are compared with {@code equals()} and kept in memory, so they must not be changed afterwards.
     * The supplier is thread-safe if {@code generator} is.
     * <p>
     * The supplier throws {@link NoSuchElementException} if it can't find a new value. This can be slow, because the
     * number of retries grows with the number of returned values.
     *
     * @param generator generates the values
     * @param <T>       the type of the values
     * @return a supplier of unique values
     * @since 3.1.0
     */
    public <T> Supplier<T> of(Supplier<T> generator) {
        return of(generator, List.of());
    }

    /**
     * Same as {@link #of(Supplier)}, but never returns the {@code excluded} values, e.g. the ones already in a database.
     * <p>
     * Values added to {@code excluded} later are not taken into account.
     *
     * @param generator generates the values
     * @param excluded  the values that must not be returned
     * @param <T>       the type of the values
     * @return a supplier of unique values
     * @since 3.1.0
     */
    public <T> Supplier<T> of(Supplier<T> generator, Collection<T> excluded) {
        return uniqueSupplier(generator, excluded, 0);
    }

    /**
     * Same as {@link #of(Supplier)}, but gives up after {@code maxRetries} tries to find a new value.
     * <p>
     * With a low number, it can give up although there are values left.
     *
     * @param generator  generates the values
     * @param maxRetries the maximum number of tries per value
     * @param <T>        the type of the values
     * @return a supplier of unique values
     * @throws IllegalArgumentException if {@code maxRetries} is not positive
     * @since 3.1.0
     */
    public <T> Supplier<T> of(Supplier<T> generator, int maxRetries) {
        return of(generator, List.of(), maxRetries);
    }

    /**
     * Combines {@link #of(Supplier, Collection)} and {@link #of(Supplier, int)}.
     *
     * @param generator  generates the values
     * @param excluded   the values that must not be returned
     * @param maxRetries the maximum number of tries per value
     * @param <T>        the type of the values
     * @return a supplier of unique values
     * @throws IllegalArgumentException if {@code maxRetries} is not positive
     * @since 3.1.0
     */
    public <T> Supplier<T> of(Supplier<T> generator, Collection<T> excluded, int maxRetries) {
        if (maxRetries <= 0) {
            throw new IllegalArgumentException("maxRetries must be positive: " + maxRetries);
        }
        return uniqueSupplier(generator, excluded, maxRetries);
    }

    // maxRetries 0: grows with the number of returned values
    private static <T> Supplier<T> uniqueSupplier(Supplier<T> generator, Collection<T> excluded, int maxRetries) {
        Set<T> seen = Collections.synchronizedSet(new HashSet<>(excluded));
        final int excludedCount = seen.size();
        return () -> {
            final long retries = maxRetries > 0 ? maxRetries : Math.max(MIN_RETRIES, 10L * (seen.size() + 1));
            for (long i = 0; i < retries; i++) {
                final T value = generator.get();
                if (seen.add(value)) {
                    return value;
                }
            }
            throw new NoSuchElementException("No new value after %s retries, unique values generated: %s".formatted(
                retries,
                seen.size() - excludedCount));
        };
    }

    private List<String> fetchValues(String key) {
        Object object = faker.fakeValuesService().fetchObject(key, faker.getContext());

        if (!(object instanceof List)) {
            throw noValuesFoundException(key);
        }

        List<String> values = ((List<?>) object).stream()
            .filter(value -> !(value instanceof List))
            .map(String::valueOf)
            .distinct()
            .collect(Collectors.toList());

        if (values.isEmpty()) {
            throw noValuesFoundException(key);
        }

        return values;
    }

    private NoSuchElementException noValuesFoundException(String key) {
        return new NoSuchElementException("No values found for key %s".formatted(
            key));
    }

    /** {@code known} has the values of the current list and of the lists used up before. */
    private record YamlValues(Supplier<String> next, Set<String> known) {
    }
}
