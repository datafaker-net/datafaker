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

    private final Map<Locale, Map<String, Supplier<String>>> valuesByKeyAndLocale = new ConcurrentHashMap<>();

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

        String value = valuesByKeyAndLocale
            .computeIfAbsent(locale, l -> new ConcurrentHashMap<>())
            .computeIfAbsent(key, this::uniqueValues)
            .get();

        if (value == null) {
            throw new NoSuchElementException("All possible values have been generated for key %s under locale %s".formatted(
                key,
                locale));
        }

        return value;
    }

    private Supplier<String> uniqueValues(String key) {
        List<String> values = fetchValues(key);
        if (values.stream().anyMatch(value -> value.contains("#{"))) {
            return of(() -> resolve(key));
        }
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
     * Only a 64-bit hash of each value is kept. The supplier is thread-safe if {@code generator} is.
     * <p>
     * The supplier throws {@link NoSuchElementException} if it can't find a new value. This can be slow, because the
     * number of retries grows with the number of returned values. It throws {@link IllegalStateException} after about
     * 537 million values.
     *
     * @param generator generates the values
     * @return a supplier of unique values
     * @since 3.1.0
     */
    public Supplier<String> of(Supplier<String> generator) {
        return of(generator, List.of());
    }

    /**
     * Same as {@link #of(Supplier)}, but never returns the {@code excluded} values, e.g. the ones already in a database.
     * <p>
     * Values added to {@code excluded} later are not taken into account.
     *
     * @param generator generates the values
     * @param excluded  the values that must not be returned
     * @return a supplier of unique values
     * @since 3.1.0
     */
    public Supplier<String> of(Supplier<String> generator, Collection<String> excluded) {
        return uniqueSupplier(generator, excluded, 0);
    }

    /**
     * Same as {@link #of(Supplier)}, but gives up after {@code maxRetries} tries to find a new value.
     * <p>
     * With a low number, it can give up although there are values left.
     *
     * @param generator  generates the values
     * @param maxRetries the maximum number of tries per value
     * @return a supplier of unique values
     * @throws IllegalArgumentException if {@code maxRetries} is not positive
     * @since 3.1.0
     */
    public Supplier<String> of(Supplier<String> generator, int maxRetries) {
        if (maxRetries <= 0) {
            throw new IllegalArgumentException("maxRetries must be positive: " + maxRetries);
        }
        return uniqueSupplier(generator, List.of(), maxRetries);
    }

    // maxRetries 0: grows with the number of returned values
    private static Supplier<String> uniqueSupplier(Supplier<String> generator, Collection<String> excluded, int maxRetries) {
        HashSet64 seen = new HashSet64();
        excluded.forEach(value -> seen.add(hash(value)));
        final int excludedCount = seen.size();
        return () -> {
            final long retries = maxRetries > 0 ? maxRetries : Math.max(MIN_RETRIES, 10L * (seen.size() + 1));
            for (long i = 0; i < retries; i++) {
                final String value = generator.get();
                if (seen.add(hash(value))) {
                    return value;
                }
            }
            throw new NoSuchElementException("No new value after %s retries, unique values generated: %s".formatted(
                retries,
                seen.size() - excludedCount));
        };
    }

    /** 64-bit FNV-1a. */
    private static long hash(String value) {
        long hash = 0xcbf29ce484222325L;
        final int length = value.length();
        for (int i = 0; i < length; i++) {
            hash = (hash ^ value.charAt(i)) * 0x100000001b3L;
        }
        return hash;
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

    /** Open addressing set of hashes, at most half full. */
    static final class HashSet64 {
        private long[] table = new long[16]; // 0 is an empty slot
        private int size;

        synchronized int size() {
            return size;
        }

        synchronized boolean add(long hash) {
            long stored = hash == 0 ? 1 : hash; // 0 means empty; a collision only skips a value
            int slot = findSlot(table, stored);
            if (table[slot] == stored) {
                return false;
            }
            if (size == table.length / 2) {
                grow();
                slot = findSlot(table, stored);
            }
            table[slot] = stored;
            size++;
            return true;
        }

        private void grow() {
            if (table.length == 1 << 30) {
                throw new IllegalStateException("Too many unique values: " + size);
            }
            long[] bigger = new long[table.length * 2];
            for (long hash : table) {
                if (hash != 0) {
                    bigger[findSlot(bigger, hash)] = hash;
                }
            }
            table = bigger;
        }

        private static int findSlot(long[] table, long hash) {
            int mask = table.length - 1;
            int slot = Long.hashCode(hash) & mask;
            while (table[slot] != 0 && table[slot] != hash) {
                slot = (slot + 1) & mask;
            }
            return slot;
        }
    }
}
