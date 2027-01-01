package net.datafaker.providers.base;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.function.Supplier;

public class AbstractProvider<T extends ProviderRegistration> {
    protected final T faker;

    protected AbstractProvider(T faker) {
        this.faker = faker;
    }

    public final ProviderRegistration getFaker() {
        return faker;
    }

    protected String resolve(String key) {
        return faker.fakeValuesService().resolve(key, this, faker.getContext());
    }

    protected String resolve(String key, Supplier<String> message) {
        return faker.fakeValuesService().resolve(key, this, faker, message, faker.getContext());
    }

    /**
     * Resolves a value that depends on a state. The default English data is about US states,
     * so other countries don't fall back to it: "CA" is Catamarca in Argentina, not California.
     */
    String resolveByState(String key, String stateAbbr) {
        String stateKey = key + "." + stateAbbr;
        Locale locale = faker.getContext().getLocale();
        boolean isUsa = Locale.ENGLISH.equals(locale) || "US".equals(locale.getCountry());
        if (!isUsa && !faker.fakeValuesService().hasLocaleData(stateKey, faker.getContext())) {
            throw new IllegalArgumentException("%s is not configured for locale %s".formatted(stateKey, locale));
        }
        return resolve(stateKey);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AbstractProvider<?> that)) return false;

        return Objects.equals(faker, that.faker);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    protected final <G> List<G> loadGenerators(Class<G> generatorClass) {
        return ServiceLoader.load(generatorClass).stream()
            .map(ServiceLoader.Provider::get)
            .toList();
    }

    @Override
    public String toString() {
        return "%s(%s)@%s".formatted(getClass().getSimpleName(), faker, Integer.toHexString(hashCode()));
    }
}
