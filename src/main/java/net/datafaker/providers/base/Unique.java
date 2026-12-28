package net.datafaker.providers.base;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

/**
 * This class contains methods that ensure uniqueness across separate invocations.
 * <p>
 * This can be helpful for unit tests and automated tests where certain values need to be different.
 *
 * @since 1.6.0
 */
public class Unique extends AbstractProvider<BaseProviders> {

    private final Map<Locale, Map<String, Queue<String>>> valuesByKeyAndLocale = new ConcurrentHashMap<>();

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
            .computeIfAbsent(key, this::shuffledValues)
            .poll();

        if (value == null) {
            throw new NoSuchElementException("All possible values have been generated for key %s under locale %s".formatted(
                key,
                locale));
        }

        return value;
    }

    private Queue<String> shuffledValues(String key) {
        List<String> values = fetchValues(key);
        // same order as picking the values one by one
        for (int i = values.size() - 1; i >= 0; i--) {
            Collections.swap(values, i, faker.random().nextInt(0, i));
        }
        Collections.reverse(values);
        return new ConcurrentLinkedQueue<>(values);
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
}
