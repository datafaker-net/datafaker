package net.datafaker;

import net.datafaker.providers.base.Name;
import net.datafaker.service.FakerContext;
import net.datafaker.service.RandomService;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.SplittableRandom;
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
        RandomGenerator generator = () -> 42L;
        Faker custom = Faker.builder().random(generator).build();
        assertThat(custom.number().randomNumber()).isEqualTo(42L);

        Faker splittable1 = Faker.builder().random(new SplittableRandom(99L)).build();
        Faker splittable2 = Faker.builder().random(new SplittableRandom(99L)).build();
        assertThat(splittable1.number().digits(10)).isEqualTo(splittable2.number().digits(10));
    }

    @Test
    void builderAppliesLastWriteWinsForMutuallyExclusiveOptions() {
        FakerContext customContext = new FakerContext(Locale.FRANCE, new RandomService());

        Faker overriddenByLocale = Faker.builder()
            .fakerContext(customContext)
            .locale(Locale.GERMANY)
            .build();
        assertThat(overriddenByLocale.getContext().getLocale()).isEqualTo(Locale.GERMANY);

        Faker overriddenByContext = Faker.builder()
            .locale(Locale.GERMANY)
            .fakerContext(customContext)
            .build();
        assertThat(overriddenByContext.getContext()).isSameAs(customContext);

        Faker overriddenRandom = Faker.builder()
            .seed(1L)
            .seed(42L)
            .build();
        assertThat(overriddenRandom.name().fullName()).isEqualTo(Faker.ofSeed(42L).name().fullName());
    }

    @Test
    void builderCanBeReusedAcrossMultipleBuildsWithoutStatePollution() {
        Faker.Builder builder = Faker.builder().locale(Locale.ENGLISH);

        Faker first = builder.seed(10L).build();
        Faker second = builder.seed(20L).build();

        assertThat(first.getContext()).isNotSameAs(second.getContext());
        assertThat(first.name().fullName()).isNotEqualTo(second.name().fullName());
    }

    @Test
    void builderSupportsStandaloneWhiteListPredicate() {
        Faker restricted = Faker.builder()
            .locale(Locale.ENGLISH)
            .whiteListPredicate(c -> c != Name.class)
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
        assertThatThrownBy(() -> builder.whiteListPredicate(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("whiteListPredicate must not be null");
    }
}
