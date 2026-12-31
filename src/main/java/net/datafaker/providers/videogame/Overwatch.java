package net.datafaker.providers.videogame;

import net.datafaker.providers.base.AbstractProvider;

/**
 * Overwatch is a free-to-play, team-based action game set in the optimistic future.
 *
 * @since 0.8.0
 */
public class Overwatch extends AbstractProvider<VideoGameProviders> {

    protected Overwatch(final VideoGameProviders faker) {
        super(faker);
    }

    public String hero() {
        return resolve("games.overwatch.heroes");
    }

    public String location() {
        return resolve("games.overwatch.locations");
    }

    public String quote() {
        return quote(faker.selection().oneOf(Hero.class));
    }

    public String quote(Hero hero) {
        return resolve("games.overwatch.quotes." + hero.yamlKey);
    }

    public enum Hero {
        ANA("ana"),
        ANRAN("anran"),
        ASHE("ashe"),
        BAPTISTE("baptiste"),
        BASTION("bastion"),
        BRIGITTE("brigitte"),
        CASSIDY("cassidy"),
        D_MON("d_mon"),
        D_VA("d_va"),
        DOCTRINE("doctrine"),
        DOMINA("domina"),
        DOOMFIST("doomfist"),
        ECHO("echo"),
        EMRE("emre"),
        FREJA("freja"),
        GENJI("genji"),
        HANZO("hanzo"),
        HAZARD("hazard"),
        ILLARI("illari"),
        JETPACK_CAT("jetpack_cat"),
        JUNKER_QUEEN("junker_queen"),
        JUNKRAT("junkrat"),
        JUNO("juno"),
        KIRIKO("kiriko"),
        LIFEWEAVER("lifeweaver"),
        LUCIO("lucio"),
        MAUGA("mauga"),
        MEI("mei"),
        MERCY("mercy"),
        MIZUKI("mizuki"),
        MOIRA("moira"),
        ORISA("orisa"),
        PHARAH("pharah"),
        RAMATTRA("ramattra"),
        REAPER("reaper"),
        REINHARDT("reinhardt"),
        ROADHOG("roadhog"),
        SHION("shion"),
        SIERRA("sierra"),
        SIGMA("sigma"),
        SOJOURN("sojourn"),
        SOLDIER_76("soldier_76"),
        SOMBRA("sombra"),
        SYMMETRA("symmetra"),
        TORBJORN("torbjorn"),
        TRACER("tracer"),
        VENDETTA("vendetta"),
        VENTURE("venture"),
        WIDOWMAKER("widowmaker"),
        WINSTON("winston"),
        WRECKING_BALL("wrecking_ball"),
        WUYANG("wuyang"),
        ZARYA("zarya"),
        ZENYATTA("zenyatta");

        private final String yamlKey;

        Hero(String yamlKey) {
            this.yamlKey = yamlKey;
        }
    }

}
