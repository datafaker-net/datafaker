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
import java.util.function.Supplier;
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

        private @Nullable Supplier<RandomService> randomServiceFactory;

        private @Nullable FakeValuesService fakeValuesService;

        private @Nullable FakerContext fakerContext;

        private @Nullable Predicate<Class<?>> whiteListPredicate;

        Builder() {}

        /**
         * Sets the {@link Locale} for the generated data.
         *
         * @param locale the locale to use
         * @throws NullPointerException  if {@code locale} is {@code null}
         * @throws IllegalStateException if a {@link FakerContext} has already been set
         */
        public Builder locale(Locale locale) {
            requireNonNull(locale, "locale must not be null");
            if (this.fakerContext != null) {
                throw new IllegalStateException("Cannot set locale when fakerContext is already set");
            }
            this.locale = locale;
            return this;
        }

        /**
         * Configures a deterministic {@link Random} generator initialized with the given seed,
         * overriding any previously configured random source.
         *
         * @param seed the initial seed
         * @throws IllegalStateException if a {@link FakerContext} has already been set
         */
        public Builder seed(long seed) {
            if (this.fakerContext != null) {
                throw new IllegalStateException("Cannot set random source when fakerContext is already set");
            }
            this.randomServiceFactory = () -> new RandomService(new Random(seed));
            return this;
        }

        /**
         * Sets the {@link RandomGenerator} to back the {@link RandomService},
         * overriding any previously configured random source.
         * <p>Note that this random generator will be shared with all {@link Faker}
         * instances built from this builder.
         *
         * @param random the random generator to use
         * @throws NullPointerException  if {@code random} is {@code null}
         * @throws IllegalStateException if a {@link FakerContext} has already been set
         */
        public Builder random(RandomGenerator random) {
            requireNonNull(random, "random must not be null");
            if (this.fakerContext != null) {
                throw new IllegalStateException("Cannot set random source when fakerContext is already set");
            }
            return randomService(new RandomService(random));
        }

        /**
         * Sets the {@link RandomService} directly, overriding any previously configured
         * random source.
         * <p>Note that this random service will be shared with all {@link Faker}
         * instances built from this builder.
         *
         * @param randomService the random service to use
         * @throws NullPointerException  if {@code randomService} is {@code null}
         * @throws IllegalStateException if a {@link FakerContext} has already been set
         */
        public Builder randomService(RandomService randomService) {
            requireNonNull(randomService, "randomService must not be null");
            if (this.fakerContext != null) {
                throw new IllegalStateException("Cannot set random source when fakerContext is already set");
            }
            this.randomServiceFactory = () -> randomService;
            return this;
        }

        /**
         * Sets a custom {@link FakeValuesService} for resolving localized fake data.
         * <p>Note that this fake values service will be shared with all {@link Faker}
         * instances built from this builder.
         *
         * @param fakeValuesService the fake values service to use
         * @throws NullPointerException if {@code fakeValuesService} is {@code null}
         */
        public Builder fakeValuesService(FakeValuesService fakeValuesService) {
            this.fakeValuesService = requireNonNull(fakeValuesService, "fakeValuesService must not be null");
            return this;
        }

        /**
         * Sets a custom {@link FakerContext} directly.
         * <p>Note that this faker context will be shared with all {@link Faker}
         * instances built from this builder.
         *
         * @param context the faker context to use
         * @throws NullPointerException  if {@code context} is {@code null}
         * @throws IllegalStateException if {@code locale} or a random source has already been set
         */
        public Builder fakerContext(FakerContext context) {
            requireNonNull(context, "fakerContext must not be null");
            if (this.locale != null || this.randomServiceFactory != null) {
                throw new IllegalStateException("Cannot set fakerContext when locale or random source is already set");
            }
            this.fakerContext = context;
            return this;
        }

        /**
         * Sets a predicate to restrict which {@code Provider} classes are allowed to be loaded.
         *
         * @param allowProviders the predicate determining allowed provider
         * @throws NullPointerException if {@code allowProviders} is {@code null}
         */
        public Builder allowProviders(Predicate<Class<?>> allowProviders) {
            this.whiteListPredicate = requireNonNull(allowProviders, "allowProviders must not be null");
            return this;
        }

        private FakeValuesService resolveFakeValuesService() {
            return requireNonNullElseGet(this.fakeValuesService, FakeValuesService::new);
        }

        private FakerContext resolveFakerContext() {
            return requireNonNullElseGet(this.fakerContext, () -> {
                Locale resolvedLocale = requireNonNullElse(this.locale, Locale.ENGLISH);
                RandomService resolvedRandomService = this.randomServiceFactory != null
                    ? this.randomServiceFactory.get() : new RandomService();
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
