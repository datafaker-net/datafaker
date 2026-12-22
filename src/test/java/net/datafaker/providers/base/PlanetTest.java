package net.datafaker.providers.base;

import net.datafaker.providers.base.Planet.PlanetName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static net.datafaker.internal.helper.WordUtils.capitalizeWord;
import static net.datafaker.providers.base.Planet.PlanetName.EARTH;
import static net.datafaker.providers.base.Planet.PlanetName.JUPITER;
import static net.datafaker.providers.base.Planet.PlanetName.MARS;
import static net.datafaker.providers.base.Planet.PlanetName.MERCURY;
import static net.datafaker.providers.base.Planet.PlanetName.NEPTUNE;
import static net.datafaker.providers.base.Planet.PlanetName.PLUTO;
import static net.datafaker.providers.base.Planet.PlanetName.SATURN;
import static net.datafaker.providers.base.Planet.PlanetName.URANUS;
import static net.datafaker.providers.base.Planet.PlanetName.VENUS;
import static org.assertj.core.api.Assertions.assertThat;

class PlanetTest extends BaseFakerTest {

    private final Planet planet = faker.planet();

    @Override
    protected Collection<TestSpec> providerListTest() {
        return List.of(
                TestSpec.of(planet::name, "planet.name"));
    }

    @Test
    void name() {
        assertThat(planet.name())
            .matches("[A-Z][a-z]{3,6}")
            .isIn(collect(planetName -> capitalizeWord(planetName.getName())));
    }

    @Test
    void symbol() {
        assertThat(planet.symbol(MERCURY)).isEqualTo("☿");
        assertThat(planet.symbol(VENUS)).isEqualTo("♀");

        assertThat(planet.symbol())
            .hasSizeBetween(1, 2)
            .isIn(collect(planet::symbol));
    }

    @Test
    void classification() {
        assertThat(planet.classification(MERCURY)).isEqualTo("rocky");
        assertThat(planet.classification(JUPITER)).isEqualTo("gas giant");
        assertThat(planet.classification(URANUS)).isEqualTo("ice giant");

        assertThat(planet.classification())
            .matches("[\\w,\\s]{5,60}")
            .isIn(collect(planet::classification));
    }

    @Test
    void discoveryYear() {
        assertThat(planet.discoveryYear(MERCURY)).isEqualTo("Prehistoric");
        assertThat(planet.discoveryYear(URANUS)).isEqualTo("1781");
        assertThat(planet.discoveryYear(PLUTO)).isEqualTo("1930");

        assertThat(planet.discoveryYear())
            .matches("Prehistoric|\\d{4}")
            .isIn(collect(planet::discoveryYear));
    }

    @Test
    void meanDistanceFromTheSun() {
        assertThat(planet.meanDistanceFromTheSun(EARTH)).isEqualTo("149,597,890 km");

        assertThat(planet.meanDistanceFromTheSun())
            .matches("[\\d,]+ km")
            .isIn(collect(planet::meanDistanceFromTheSun));
    }

    @Test
    void shouldHaveNinePlanets() {
        // PlanetName enum has 9 entries
        assertThat(PlanetName.values()).hasSize(9);
        // planet.yml has 9 names
        assertThat(getBaseList(faker, "planet.name")).hasSize(9);
    }

    @RepeatedTest(10)
    void lengthOfDayOfARandomPlanet() {
        assertThat(planet.lengthOfDay(EARTH)).isEqualTo("24h");
        assertThat(planet.lengthOfDay(VENUS)).isEqualTo("243d 0h 0m");

        assertThat(planet.lengthOfDay())
            .isIn(collect(planet::lengthOfDay));
    }

    @Test
    void equatorialRadius() {
        assertThat(planet.equatorialRadius(EARTH)).isEqualTo("6,378.1366 km");

        assertThat(planet.equatorialRadius())
            .matches("[\\d,.]+ km")
            .isIn(collect(planet::equatorialRadius));
    }

    @Test
    void surfaceArea() {
        assertThat(planet.surfaceArea(EARTH)).isEqualTo("510,000,000 km^2");

        assertThat(planet.surfaceArea())
            .matches("[\\d,.]+ km\\^2")
            .isIn(collect(planet::surfaceArea));
    }

    @Test
    void volume() {
        assertThat(planet.volume(EARTH)).isEqualTo("1.083×10^12 km^3");
        assertThat(planet.volume(PLUTO)).isEqualTo("7.057×10^9 km^3");

        assertThat(planet.volume())
            .matches("[\\d.×^]+ km\\^3")
            .isIn(collect(planet::volume));
    }

    @Test
    void mass() {
        assertThat(planet.mass(EARTH)).isEqualTo("5.972×10^24 kg");
        assertThat(planet.mass(PLUTO)).isEqualTo("1.303×10^22 kg");

        assertThat(planet.mass())
            .matches("[\\d.×^]+ kg")
            .isIn(collect(planet::mass));
    }

    @Test
    void gravitationParameters() {
        assertThat(planet.gravitationParameters(EARTH)).isEqualTo("3.986×10^14 m^3/s^2");

        assertThat(planet.gravitationParameters())
            .matches("[\\d.×^]+ m\\^3/s\\^2")
            .isIn(collect(planet::gravitationParameters));
    }

    @Test
    void density() {
        assertThat(planet.density(EARTH)).isEqualTo("5.52 g/cm^3");
        assertThat(planet.density())
            .matches("[\\d.]+ g/cm\\^3")
            .isIn(collect(planet::density));
    }

    @Test
    void equatorialGravity() {
        assertThat(planet.equatorialGravity(EARTH)).isEqualTo("9.8 m/s^2");

        assertThat(planet.equatorialGravity())
            .matches("[\\d.]+ m/s\\^2")
            .isIn(collect(planet::equatorialGravity));
    }

    @Test
    void escapeVelocity() {
        assertThat(planet.escapeVelocity(EARTH)).isEqualTo("11.18 km/s");

        assertThat(planet.escapeVelocity())
            .matches("[\\d.]+ km/s")
            .isIn(collect(planet::escapeVelocity));
    }

    @Test
    void rotationPeriod() {
        assertThat(planet.rotationPeriod(EARTH)).isEqualTo("0.99726968 days");

        assertThat(planet.rotationPeriod())
            .matches("[\\d.]+ days")
            .isIn(collect(planet::rotationPeriod));
    }

    @Test
    void orbitalPeriod() {
        assertThat(planet.orbitalPeriod(EARTH)).isEqualTo("365.256363 days");
        assertThat(planet.orbitalPeriod(JUPITER)).isEqualTo("4,332.59 days");

        assertThat(planet.orbitalPeriod())
            .matches("[\\d,.]+ days")
            .isIn(collect(planet::orbitalPeriod));
    }

    @Test
    void meanOrbitalSpeed() {
        assertThat(planet.meanOrbitalSpeed(EARTH)).isEqualTo("29.7859 km/s");

        assertThat(planet.meanOrbitalSpeed())
            .matches("[\\d.]+ km/s")
            .isIn(collect(planet::meanOrbitalSpeed));
    }

    @Test
    void eccentricity() {
        assertThat(planet.eccentricity(EARTH)).isEqualTo("0.01671022");

        assertThat(planet.eccentricity())
            .matches("\\d\\.\\d{3,}")
            .isIn(collect(planet::eccentricity));
    }

    @Test
    void inclination() {
        assertThat(planet.inclination(EARTH)).isEqualTo("0 deg");
        assertThat(planet.inclination(VENUS)).isEqualTo("3.39 deg");

        assertThat(planet.inclination())
            .matches("[\\d.]+ deg")
            .isIn(collect(planet::inclination));
    }

    @Test
    void axialTilt() {
        assertThat(planet.axialTilt(EARTH)).isEqualTo("23.44 deg");

        assertThat(planet.axialTilt())
            .matches("[\\d.]+ deg")
            .isIn(collect(planet::axialTilt));
    }

    @Test
    void meanSurfaceTemperature() {
        assertThat(planet.meanSurfaceTemperature(EARTH)).isEqualTo("287 K");
        assertThat(planet.meanSurfaceTemperature(MERCURY)).isEqualTo("440–100 K");
        assertThat(planet.meanSurfaceTemperature(PLUTO)).isEqualTo("40 K");

        assertThat(planet.meanSurfaceTemperature())
            .matches("[\\d–]+ K")
            .isIn(collect(planet::meanSurfaceTemperature));
    }

    @Test
    void meanAirTemperature() {
        assertThat(planet.meanAirTemperature(EARTH)).isEqualTo("288 K");
        assertThat(planet.meanAirTemperature(PLUTO)).isEqualTo("Unknown");

        assertThat(planet.meanAirTemperature())
            .matches("Unknown|[\\d-]+ K")
            .isIn(collect(planet::meanAirTemperature));
    }

    @Test
    void atmosphericComposition() {
        assertThat(planet.atmosphericComposition(EARTH)).isEqualTo("N2, O2, Ar, CO2");

        assertThat(planet.atmosphericComposition())
            .matches("[\\w, +]+")
            .isIn(collect(planet::atmosphericComposition));
    }

    @Test
    void numberOfKnownMoons() {
        assertThat(planet.numberOfKnownMoons(EARTH)).isEqualTo("1");

        assertThat(planet.numberOfKnownMoons())
            .matches("\\d{1,3}")
            .isIn(collect(planet::numberOfKnownMoons));
    }

    @Test
    void rings() {
        assertThat(planet.rings(EARTH)).isEqualTo("No");
        assertThat(planet.rings(SATURN)).isEqualTo("Yes");

        assertThat(planet.rings()).matches("No|Yes");
    }

    @Test
    void planetaryDiscriminant() {
        assertThat(planet.planetaryDiscriminant(EARTH)).isEqualTo("1.7×10^6");

        assertThat(planet.planetaryDiscriminant())
            .matches("[\\d.×^]+")
            .isIn(collect(planet::planetaryDiscriminant));
    }

    @Test
    void shouldReturnCorrectJupiterMetadata() {
        String lengthOfDay = planet.lengthOfDay(JUPITER);
        assertThat(lengthOfDay).isEqualTo("0d 9h 56m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(JUPITER);
        assertThat(meanDistanceFromTheSun).isEqualTo("778,412,010 km");

        String equatorialGravity = planet.equatorialGravity(JUPITER);
        assertThat(equatorialGravity).isEqualTo("24.79 m/s^2");

        String mass = planet.mass(JUPITER);
        assertThat(mass).isEqualTo("1.8987×10^27 kg");

        String equatorialRadius = planet.equatorialRadius(JUPITER);
        assertThat(equatorialRadius).isEqualTo("71,492 km");
    }

    @Test
    void shouldReturnCorrectMarsMetadata() {
        String lengthOfDay = planet.lengthOfDay(MARS);
        assertThat(lengthOfDay).isEqualTo("1d 0h 37m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(MARS);
        assertThat(meanDistanceFromTheSun).isEqualTo("227,936,640 km");

        String equatorialGravity = planet.equatorialGravity(MARS);
        assertThat(equatorialGravity).isEqualTo("3.71 m/s^2");

        String mass = planet.mass(MARS);
        assertThat(mass).isEqualTo("6.4191×10^23 kg");

        String equatorialRadius = planet.equatorialRadius(MARS);
        assertThat(equatorialRadius).isEqualTo("3,396.19 km");
    }

    @Test
    void shouldReturnCorrectVenusMetadata() {
        String lengthOfDay = planet.lengthOfDay(VENUS);
        assertThat(lengthOfDay).isEqualTo("243d 0h 0m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(VENUS);
        assertThat(meanDistanceFromTheSun).isEqualTo("108,208,930 km");

        String equatorialGravity = planet.equatorialGravity(VENUS);
        assertThat(equatorialGravity).isEqualTo("8.87 m/s^2");

        String mass = planet.mass(VENUS);
        assertThat(mass).isEqualTo("4.8690×10^24 kg");

        String equatorialRadius = planet.equatorialRadius(VENUS);
        assertThat(equatorialRadius).isEqualTo("6,051.8 km");
    }

    @Test
    void shouldReturnCorrectUranusMetadata() {
        String lengthOfDay = planet.lengthOfDay(URANUS);
        assertThat(lengthOfDay).isEqualTo("0d 17h 14m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(URANUS);
        assertThat(meanDistanceFromTheSun).isEqualTo("2,870,972,200 km");

        String equatorialGravity = planet.equatorialGravity(URANUS);
        assertThat(equatorialGravity).isEqualTo("8.87 m/s^2");

        String mass = planet.mass(URANUS);
        assertThat(mass).isEqualTo("8.6849×10^25 kg");

        String equatorialRadius = planet.equatorialRadius(URANUS);
        assertThat(equatorialRadius).isEqualTo("25,559 km");
    }

    @Test
    void shouldReturnCorrectMercuryMetadata() {
        String lengthOfDay = planet.lengthOfDay(MERCURY);
        assertThat(lengthOfDay).isEqualTo("59d 0h 0m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(MERCURY);
        assertThat(meanDistanceFromTheSun).isEqualTo("57,909,175 km");

        String equatorialGravity = planet.equatorialGravity(MERCURY);
        assertThat(equatorialGravity).isEqualTo("3.70 m/s^2");

        String mass = planet.mass(MERCURY);
        assertThat(mass).isEqualTo("3.302×10^23 kg");

        String equatorialRadius = planet.equatorialRadius(MERCURY);
        assertThat(equatorialRadius).isEqualTo("2,440.53 km");
    }

    @Test
    void shouldReturnCorrectNeptuneMetadata() {
        String lengthOfDay = planet.lengthOfDay(NEPTUNE);
        assertThat(lengthOfDay).isEqualTo("0d 16h 6m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(NEPTUNE);
        assertThat(meanDistanceFromTheSun).isEqualTo("4,498,252,900 km");

        String equatorialGravity = planet.equatorialGravity(NEPTUNE);
        assertThat(equatorialGravity).isEqualTo("11.15 m/s^2");

        String mass = planet.mass(NEPTUNE);
        assertThat(mass).isEqualTo("1.0244×10^26 kg");

        String equatorialRadius = planet.equatorialRadius(NEPTUNE);
        assertThat(equatorialRadius).isEqualTo("24,764 km");
    }

    @Test
    void shouldReturnCorrectEarthMetadata() {
        String lengthOfDay = planet.lengthOfDay(EARTH);
        assertThat(lengthOfDay).isEqualTo("24h");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(EARTH);
        assertThat(meanDistanceFromTheSun).isEqualTo("149,597,890 km");

        String equatorialGravity = planet.equatorialGravity(EARTH);
        assertThat(equatorialGravity).isEqualTo("9.8 m/s^2");

        String mass = planet.mass(EARTH);
        assertThat(mass).isEqualTo("5.972×10^24 kg");

        String equatorialRadius = planet.equatorialRadius(EARTH);
        assertThat(equatorialRadius).isEqualTo("6,378.1366 km");
    }

    @Test
    void shouldReturnCorrectSaturnMetadata() {
        String lengthOfDay = planet.lengthOfDay(SATURN);
        assertThat(lengthOfDay).isEqualTo("0d 10h 34m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(SATURN);
        assertThat(meanDistanceFromTheSun).isEqualTo("1,426,725,400 km");

        String equatorialGravity = planet.equatorialGravity(SATURN);
        assertThat(equatorialGravity).isEqualTo("10.44 m/s^2");

        String mass = planet.mass(SATURN);
        assertThat(mass).isEqualTo("5.6851×10^26 kg");

        String equatorialRadius = planet.equatorialRadius(SATURN);
        assertThat(equatorialRadius).isEqualTo("60,268 km");
    }

    @Test
    void shouldReturnCorrectPlutoMetadata() {
        String lengthOfDay = planet.lengthOfDay(PLUTO);
        assertThat(lengthOfDay).isEqualTo("6d 9h 0m");

        String meanDistanceFromTheSun = planet.meanDistanceFromTheSun(PLUTO);
        assertThat(meanDistanceFromTheSun).isEqualTo("5,906,380,000 km");

        String equatorialGravity = planet.equatorialGravity(PLUTO);
        assertThat(equatorialGravity).isEqualTo("0.620 m/s^2");

        String mass = planet.mass(PLUTO);
        assertThat(mass).isEqualTo("1.303×10^22 kg");

        String equatorialRadius = planet.equatorialRadius(PLUTO);
        assertThat(equatorialRadius).isEqualTo("1,188.3 km");
    }

    private static List<String> collect(Function<PlanetName, String> planetField) {
        return Stream.of(PlanetName.values()).map(planetField).toList();
    }
}
