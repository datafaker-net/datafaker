package net.datafaker;

import net.datafaker.providers.base.Name;
import net.datafaker.service.FakerContext;
import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FakerBuilderTest {

    @Test
    void ofFactoriesProduceExpectedFakers() {
        Faker defaultFaker = Faker.of();
        assertThat(defaultFaker.getContext().getLocale()).isEqualTo(Locale.ENGLISH);

        Faker localized = Faker.of(Locale.JAPAN);
        assertThat(localized.getContext().getLocale()).isEqualTo(Locale.JAPAN);

        Faker seeded1 = Faker.ofSeed(42L);
        Faker seeded2 = Faker.ofSeed(42L);
        assertThat(seeded1.name().fullName()).isEqualTo(seeded2.name().fullName());
    }

    @Test
    void builderSupportsJava17RandomGenerator() {
        AtomicBoolean invoked = new AtomicBoolean(false);
        RandomGenerator generator = () -> {
            invoked.set(true);
            return 42L;
        };
        Faker custom = Faker.builder().random(generator).build();
        assertThat(custom.random().nextLong()).isEqualTo(42L);
        assertThat(invoked).isTrue();

        Faker splittable1 = Faker.builder().random(new SplittableRandom(99L)).build();
        Faker splittable2 = Faker.builder().random(new SplittableRandom(99L)).build();
        assertThat(splittable1.number().digits(10)).isEqualTo(splittable2.number().digits(10));
    }

    @Test
    void builderAllowsOverridingSameOption() {
        Faker overriddenLocale = Faker.builder()
            .locale(Locale.FRANCE)
            .locale(Locale.GERMANY)
            .build();
        assertThat(overriddenLocale.getContext().getLocale()).isEqualTo(Locale.GERMANY);

        Faker overriddenSeed = Faker.builder()
            .seed(1L)
            .seed(42L)
            .build();
        assertThat(overriddenSeed.name().fullName()).isEqualTo(Faker.ofSeed(42L).name().fullName());

        RandomService customRandomService = new RandomService(new Random(7L));
        Faker overriddenWithService = Faker.builder()
            .seed(1L)
            .randomService(customRandomService)
            .build();
        assertThat(overriddenWithService.random()).isSameAs(customRandomService);

        FakerContext firstContext = new FakerContext(Locale.FRANCE, new RandomService());
        FakerContext secondContext = new FakerContext(Locale.ITALY, new RandomService());
        Faker overriddenContext = Faker.builder()
            .fakerContext(firstContext)
            .fakerContext(secondContext)
            .build();
        assertThat(overriddenContext.getContext()).isSameAs(secondContext);
    }

    @Test
    void builderRejectsMixingFakerContextWithLocaleOrRandomSource() {
        FakerContext customContext = new FakerContext(Locale.FRANCE, new RandomService());

        assertThatThrownBy(() -> Faker.builder().fakerContext(customContext).locale(Locale.GERMANY))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set locale when fakerContext is already set");
        assertThatThrownBy(() -> Faker.builder().fakerContext(customContext).seed(42L))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set random source when fakerContext is already set");
        assertThatThrownBy(() -> Faker.builder().fakerContext(customContext).random(new Random(42L)))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set random source when fakerContext is already set");
        assertThatThrownBy(() -> Faker.builder().fakerContext(customContext).randomService(new RandomService()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set random source when fakerContext is already set");

        assertThatThrownBy(() -> Faker.builder().locale(Locale.GERMANY).fakerContext(customContext))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set fakerContext when locale or random source is already set");
        assertThatThrownBy(() -> Faker.builder().seed(42L).fakerContext(customContext))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set fakerContext when locale or random source is already set");
        assertThatThrownBy(() -> Faker.builder().random(new Random(42L)).fakerContext(customContext))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set fakerContext when locale or random source is already set");
        assertThatThrownBy(() -> Faker.builder().randomService(new RandomService()).fakerContext(customContext))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Cannot set fakerContext when locale or random source is already set");
    }

    @Test
    void builderProducesIndependentFakersForSameSeedAcrossMultipleBuilds() {
        Faker.Builder builder = Faker.builder().locale(Locale.ENGLISH).seed(42L);

        Faker first = builder.build();
        Faker second = builder.build();

        assertThat(first.getContext()).isNotSameAs(second.getContext());
        assertThat(first.name().fullName()).isEqualTo(second.name().fullName());
    }

    @Test
    void builderCanBeReusedAcrossMultipleBuildsWithoutStatePollution() {
        Faker.Builder builder = Faker.builder().locale(Locale.ENGLISH);

        Faker first = builder.seed(10L).build();
        Faker second = builder.seed(20L).build();

        assertThat(first.getContext()).isNotSameAs(second.getContext());
        assertThat(first.name().fullName()).isEqualTo(Faker.ofSeed(10L).name().fullName());
        assertThat(second.name().fullName()).isEqualTo(Faker.ofSeed(20L).name().fullName());
    }

    @Test
    void builderSupportsStandaloneWhiteListPredicate() {
        Faker restricted = Faker.builder()
            .locale(Locale.ENGLISH)
            .allowProviders(c -> c != Name.class)
            .build();

        assertThatNoException().isThrownBy(() -> restricted.address().country());
        assertThatThrownBy(() -> restricted.expression("#{Name.fullName}"))
            .hasRootCauseMessage("Provider 'net.datafaker.providers.base.Name' is not in white list");
    }

    @Test
    void builderRejectsNullArguments() {
        Faker.Builder builder = Faker.builder();

        assertThatThrownBy(() -> builder.locale(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("locale must not be null");
        assertThatThrownBy(() -> builder.random(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("random must not be null");
        assertThatThrownBy(() -> builder.randomService(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("randomService must not be null");
        assertThatThrownBy(() -> builder.fakeValuesService(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("fakeValuesService must not be null");
        assertThatThrownBy(() -> builder.fakerContext(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("fakerContext must not be null");
        assertThatThrownBy(() -> builder.allowProviders(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("allowProviders must not be null");
    }
}
