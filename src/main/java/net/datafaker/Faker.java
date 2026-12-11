package net.datafaker;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.entertainment.EntertainmentProviders;
import net.datafaker.providers.food.FoodProviders;
import net.datafaker.providers.healthcare.HealthcareProviders;
import net.datafaker.providers.sport.SportProviders;
import net.datafaker.providers.videogame.VideoGameProviders;
import net.datafaker.service.FakeValuesService;
import net.datafaker.service.FakerContext;
import net.datafaker.service.RandomService;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Random;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

import static java.util.Objects.requireNonNull;
import static java.util.Objects.requireNonNullElse;
import static java.util.Objects.requireNonNullElseGet;

public class Faker extends BaseFaker implements SportProviders, FoodProviders, EntertainmentProviders, VideoGameProviders, HealthcareProviders {
    public Faker() {
    }

    public Faker(Locale locale) {
        super(locale);
    }

    public Faker(Random random) {
        super(random);
    }

    public Faker(Locale locale, Random random) {
        super(locale, random);
    }

    public Faker(Locale locale, RandomService randomService) {
        super(locale, randomService);
    }

    public Faker(FakeValuesService fakeValuesService, FakerContext context) {
        super(fakeValuesService, context);
    }

    public Faker(FakeValuesService fakeValuesService, FakerContext context, @Nullable Predicate<Class<?>> whiteListPredicate) {
        super(fakeValuesService, context, whiteListPredicate);
    }

    /**
     * Creates a {@link Faker} instance with the default configuration.
     *
     * @return a new {@link Faker} instance
     */
    public static Faker of() {
        return Faker.builder().build();
    }

    /**
     * Creates a {@link Faker} instance configured with the given {@link Locale}.
     *
     * @param locale the locale to use
     * @return a new {@link Faker} instance
     * @throws NullPointerException if {@code locale} is {@code null}
     */
    public static Faker of(Locale locale) {
        return Faker.builder().locale(locale).build();
    }

    /**
     * Creates a deterministic {@link Faker} instance seeded with the given value.
     *
     * @param seed the initial seed for the underlying {@link Random} generator
     * @return a new {@link Faker} instance
     */
    public static Faker ofSeed(long seed) {
        return Faker.builder().seed(seed).build();
    }

    /**
     * Returns a new {@link Builder} for constructing a {@link Faker} instance.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * A builder for creating a {@link Faker}.
     */
    public static final class Builder {
        private @Nullable Locale locale;

        private @Nullable RandomService randomService;

        private @Nullable FakeValuesService fakeValuesService;

        private @Nullable FakerContext fakerContext;

        private @Nullable Predicate<Class<?>> whiteListPredicate;

        Builder() {}

        /**
         * Sets the {@link Locale} for the generated data and clears any previously configured {@link FakerContext}.
         *
         * @param locale the locale to use
         * @throws NullPointerException if {@code locale} is {@code null}
         */
        public Builder locale(Locale locale) {
            this.locale = requireNonNull(locale, "locale must not be null");
            this.fakerContext = null;
            return this;
        }

        /**
         * Configures a deterministic {@link Random} generator initialized with the given seed,
         * overriding any previously configured random source or {@link FakerContext}.
         *
         * @param seed the initial seed
         */
        public Builder seed(long seed) {
            return random(new Random(seed));
        }

        /**
         * Sets the {@link RandomGenerator} to back the {@link RandomService},
         * overriding any previously configured random source or {@link FakerContext}.
         *
         * @param random the random generator to use
         * @throws NullPointerException if {@code random} is {@code null}
         */
        public Builder random(RandomGenerator random) {
            requireNonNull(random, "random must not be null");
            return randomService(new RandomService(random));
        }

        /**
         * Sets the {@link RandomService} directly, overriding any previously configured
         * random source or {@link FakerContext}.
         *
         * @param randomService the random service to use
         * @throws NullPointerException if {@code randomService} is {@code null}
         */
        public Builder randomService(RandomService randomService) {
            this.randomService = requireNonNull(randomService, "randomService must not be null");
            this.fakerContext = null;
            return this;
        }

        /**
         * Sets a custom {@link FakeValuesService} for resolving localized fake data.
         *
         * @param fakeValuesService the fake values service to use
         * @throws NullPointerException if {@code fakeValuesService} is {@code null}
         */
        public Builder fakeValuesService(FakeValuesService fakeValuesService) {
            this.fakeValuesService = requireNonNull(fakeValuesService, "fakeValuesService must not be null");
            return this;
        }

        /**
         * Sets a custom {@link FakerContext} directly and clears any previously configured
         * {@link Locale} or random source.
         *
         * @param context the faker context to use
         * @throws NullPointerException if {@code context} is {@code null}
         */
        public Builder fakerContext(FakerContext context) {
            this.fakerContext = requireNonNull(context, "fakerContext must not be null");
            this.locale = null;
            this.randomService = null;
            return this;
        }

        /**
         * Sets a predicate to restrict which {@code Provider} classes are allowed to be loaded.
         *
         * @param whiteListPredicate the provider whitelist predicate
         * @throws NullPointerException if {@code whiteListPredicate} is {@code null}
         */
        public Builder whiteListPredicate(Predicate<Class<?>> whiteListPredicate) {
            this.whiteListPredicate = requireNonNull(whiteListPredicate, "whiteListPredicate must not be null");
            return this;
        }

        private FakeValuesService resolveFakeValuesService() {
            return requireNonNullElseGet(this.fakeValuesService, FakeValuesService::new);
        }

        private FakerContext resolveFakerContext() {
            return requireNonNullElseGet(this.fakerContext, () -> {
                Locale resolvedLocale = requireNonNullElse(this.locale, Locale.ENGLISH);
                RandomService resolvedRandomService = requireNonNullElseGet(this.randomService, RandomService::new);
                return new FakerContext(resolvedLocale, resolvedRandomService);
            });
        }

        /**
         * Builds a new {@link Faker} instance using the configured options or defaults.
         */
        public Faker build() {
            return new Faker(resolveFakeValuesService(), resolveFakerContext(), this.whiteListPredicate);
        }
    }
}
