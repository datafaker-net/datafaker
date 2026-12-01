package net.datafaker.providers.videogame;

import net.datafaker.providers.base.AbstractProviderListTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OverwatchTest extends AbstractProviderListTest<VideoGameFaker> {

    private final VideoGameFaker faker = new VideoGameFaker();
    private final Overwatch overwatch = faker.overwatch();

    @Test
    void hero() {
        testProviderList(TestSpec.of(overwatch::hero, "games.overwatch.heroes"), faker);
    }

    @Test
    void location() {
        testProviderList(TestSpec.of(overwatch::location, "games.overwatch.locations"), faker);
    }

    @Test
    void quote() {
        assertThat(overwatch.quote()).isNotEmpty();
    }

    @ParameterizedTest
    @MethodSource("quotes")
    void quote(TestSpec spec) {
        testProviderList(spec, faker);
    }

    private Collection<TestSpec> quotes() {
        return Arrays.stream(Overwatch.Hero.values())
            .map(hero -> TestSpec.of(() -> overwatch.quote(hero), "games.overwatch.quotes." + hero.name().toLowerCase(Locale.ROOT)))
            .toList();
    }
}
