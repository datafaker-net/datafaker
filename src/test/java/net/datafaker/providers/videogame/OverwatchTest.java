package net.datafaker.providers.videogame;

import net.datafaker.providers.base.AbstractProviderListTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Collection;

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
        return List.of(
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ANA), "games.overwatch.quotes.ana"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ANRAN), "games.overwatch.quotes.anran"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ASHE), "games.overwatch.quotes.ashe"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.BAPTISTE), "games.overwatch.quotes.baptiste"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.BASTION), "games.overwatch.quotes.bastion"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.BRIGITTE), "games.overwatch.quotes.brigitte"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.CASSIDY), "games.overwatch.quotes.cassidy"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.D_MON), "games.overwatch.quotes.d_mon"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.D_VA), "games.overwatch.quotes.d_va"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.DOCTRINE), "games.overwatch.quotes.doctrine"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.DOMINA), "games.overwatch.quotes.domina"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.DOOMFIST), "games.overwatch.quotes.doomfist"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ECHO), "games.overwatch.quotes.echo"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.EMRE), "games.overwatch.quotes.emre"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.FREJA), "games.overwatch.quotes.freja"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.GENJI), "games.overwatch.quotes.genji"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.HANZO), "games.overwatch.quotes.hanzo"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.HAZARD), "games.overwatch.quotes.hazard"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ILLARI), "games.overwatch.quotes.illari"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.JETPACK_CAT), "games.overwatch.quotes.jetpack_cat"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.JUNKER_QUEEN), "games.overwatch.quotes.junker_queen"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.JUNKRAT), "games.overwatch.quotes.junkrat"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.JUNO), "games.overwatch.quotes.juno"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.KIRIKO), "games.overwatch.quotes.kiriko"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.LIFEWEAVER), "games.overwatch.quotes.lifeweaver"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.LUCIO), "games.overwatch.quotes.lucio"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.MAUGA), "games.overwatch.quotes.mauga"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.MEI), "games.overwatch.quotes.mei"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.MERCY), "games.overwatch.quotes.mercy"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.MIZUKI), "games.overwatch.quotes.mizuki"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.MOIRA), "games.overwatch.quotes.moira"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ORISA), "games.overwatch.quotes.orisa"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.PHARAH), "games.overwatch.quotes.pharah"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.RAMATTRA), "games.overwatch.quotes.ramattra"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.REAPER), "games.overwatch.quotes.reaper"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.REINHARDT), "games.overwatch.quotes.reinhardt"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ROADHOG), "games.overwatch.quotes.roadhog"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SHION), "games.overwatch.quotes.shion"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SIERRA), "games.overwatch.quotes.sierra"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SIGMA), "games.overwatch.quotes.sigma"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SOJOURN), "games.overwatch.quotes.sojourn"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SOLDIER_76), "games.overwatch.quotes.soldier_76"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SOMBRA), "games.overwatch.quotes.sombra"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.SYMMETRA), "games.overwatch.quotes.symmetra"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.TORBJORN), "games.overwatch.quotes.torbjorn"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.TRACER), "games.overwatch.quotes.tracer"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.VENDETTA), "games.overwatch.quotes.vendetta"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.VENTURE), "games.overwatch.quotes.venture"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.WIDOWMAKER), "games.overwatch.quotes.widowmaker"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.WINSTON), "games.overwatch.quotes.winston"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.WRECKING_BALL), "games.overwatch.quotes.wrecking_ball"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.WUYANG), "games.overwatch.quotes.wuyang"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ZARYA), "games.overwatch.quotes.zarya"),
            TestSpec.of(() -> overwatch.quote(Overwatch.Hero.ZENYATTA), "games.overwatch.quotes.zenyatta")
        );
    }
}
