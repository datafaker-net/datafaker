package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleTest {

    private static final String WORD_MATCH = "\\w+\\.?";
    private static final String WORDS_MATCH = "^[a-zA-Z\\d_/ -]*$";
    private static final String INTERNATIONAL_WORDS_MATCH = "\\P{Cc}+";
    private final Faker faker = new Faker();

    @Test
    void vinModelYearIsAYearCode() {
        assertThat(charactersAt(9, 2000)).containsOnly(
            'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K', 'L', 'M', 'N', 'P', 'R', 'S', 'T', 'V', 'W', 'X', 'Y',
            '1', '2', '3', '4', '5', '6', '7', '8', '9');
    }

    @Test
    void vinPlantCodeCanBeAnyVinCharacter() {
        assertThat(charactersAt(10, 2000)).containsOnly(
            'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K', 'L', 'M', 'N', 'P', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z',
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9');
    }

    private Set<Character> charactersAt(int index, int vins) {
        Set<Character> characters = new HashSet<>();
        for (int i = 0; i < vins; i++) {
            characters.add(faker.vehicle().vin().charAt(index));
        }
        return characters;
    }

    @RepeatedTest(10)
    void testVin() {
        assertThat(faker.vehicle().vin()).matches(Vehicle.VIN_REGEX);
    }

    @RepeatedTest(100)
    void vinHasAValidCheckDigit() {
        String vin = faker.vehicle().vin();
        assertThat(vin.charAt(8)).as(vin).isEqualTo(expectedVinCheckDigit(vin));
    }

    @Test
    void vinCheckDigitOfKnownVins() {
        assertThat(Vehicle.vinCheckDigit("1M8GDM9AXKP042788")).isEqualTo('X');
        assertThat(Vehicle.vinCheckDigit("11111111111111111")).isEqualTo('1');
        assertThat(Vehicle.vinCheckDigit("1HGCM82633A004352")).isEqualTo('3');
        // Real VINs with the letters J, N, P, R and S. NHTSA's vPIC decoder says that their check digits are correct.
        assertThat(Vehicle.vinCheckDigit("JN8AS5MT0BW894683")).isEqualTo('0');
        assertThat(Vehicle.vinCheckDigit("1N4AL3AP5JC285261")).isEqualTo('5');
        assertThat(Vehicle.vinCheckDigit("1HGCR2F34HA178985")).isEqualTo('4');
        assertThat(Vehicle.vinCheckDigit("5NPE24AF0HH472496")).isEqualTo('0');
    }

    private static char expectedVinCheckDigit(String vin) {
        String letters = "ABCDEFGHJKLMNPRSTUVWXYZ";
        int[] letterValues = {1, 2, 3, 4, 5, 6, 7, 8, 1, 2, 3, 4, 5, 7, 9, 2, 3, 4, 5, 6, 7, 8, 9};
        int[] weights = {8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2};
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            char c = vin.charAt(i);
            int value = Character.isDigit(c) ? c - '0' : letterValues[letters.indexOf(c)];
            sum += value * weights[i];
        }
        return sum % 11 == 10 ? 'X' : Character.forDigit(sum % 11, 10);
    }

    @RepeatedTest(10)
    void testManufacturer() {
        assertThat(faker.vehicle().manufacturer()).matches(INTERNATIONAL_WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testMake() {
        assertThat(faker.vehicle().make()).matches(INTERNATIONAL_WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testModel() {
        assertThat(faker.vehicle().model()).matches(INTERNATIONAL_WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testModelWithParams() {
        assertThat(faker.vehicle().model("Toyota")).matches(INTERNATIONAL_WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testMakeAndModel() {
        assertThat(faker.vehicle().makeAndModel()).matches(INTERNATIONAL_WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testStyle() {
        assertThat(faker.vehicle().style()).matches(WORD_MATCH);
    }

    @RepeatedTest(10)
    void testColor() {
        assertThat(faker.vehicle().color()).matches(WORD_MATCH);
    }

    @RepeatedTest(10)
    void testUpholsteryColor() {
        assertThat(faker.vehicle().upholsteryColor()).matches(WORD_MATCH);
    }

    @RepeatedTest(10)
    void testUpholsteryFabric() {
        assertThat(faker.vehicle().upholsteryFabric()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testUpholstery() {
        assertThat(faker.vehicle().upholstery()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testTransmission() {
        assertThat(faker.vehicle().transmission()).matches(WORD_MATCH);
    }

    @RepeatedTest(10)
    void testDriveType() {
        assertThat(faker.vehicle().driveType()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testFuelType() {
        assertThat(faker.vehicle().fuelType()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testCarType() {
        assertThat(faker.vehicle().carType()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testEngine() {
        assertThat(faker.vehicle().engine()).matches("\\d Cylinder Engine");
    }

    @RepeatedTest(10)
    void testCarOptions() {
        List<String> carOptions = faker.vehicle().carOptions();
        assertThat(carOptions)
            .hasSizeGreaterThanOrEqualTo(5)
            .hasSizeLessThanOrEqualTo(10);
    }

    @RepeatedTest(10)
    void testCarOptionsMinMax() {
        List<String> carOptions = faker.vehicle().carOptions(11, 12);

        assertThat(carOptions)
            .hasSizeGreaterThanOrEqualTo(11)
            .hasSizeLessThanOrEqualTo(12);

        assertThat(carOptions.get(0)).isNotNull();
    }

    @RepeatedTest(10)
    void testStandardSpecsMinMax() {
        List<String> standardSpecs = faker.vehicle().standardSpecs(13, 14);

        assertThat(standardSpecs)
            .hasSizeGreaterThanOrEqualTo(13)
            .hasSizeLessThanOrEqualTo(14);
    }

    @RepeatedTest(10)
    void testStandardSpecs() {
        List<String> standardSpecs = faker.vehicle().standardSpecs();

        assertThat(standardSpecs)
            .hasSizeGreaterThanOrEqualTo(5)
            .hasSizeLessThanOrEqualTo(10);
    }

    @RepeatedTest(10)
    void testDoor() {
        assertThat(faker.vehicle().doors()).matches("\\d");
    }

    @RepeatedTest(10)
    void testLicensePlate() {
        assertThat(faker.vehicle().licensePlate()).matches(WORDS_MATCH);
    }

    @RepeatedTest(10)
    void testLicensePlateWithParam() {
        assertThat(faker.vehicle().licensePlate("GA")).matches(WORDS_MATCH);
        assertThat(faker.vehicle().licensePlate("AL")).matches(WORDS_MATCH);
    }

    @Test
    void usLicensePlatesHaveValidCharactersAndLength() {
        BaseFaker usFaker = new BaseFaker(Locale.US);
        Map<String, ?> platesByState = usFaker.fakeValuesService().fetchObject("vehicle.license_plate_by_state", usFaker.getContext());

        assertThat(platesByState).containsKeys("MT", "NC", "NE", "SD", "WY");
        for (String state : platesByState.keySet()) {
            int minLength = "RI".equals(state) ? 1 : 4; // Rhode Island has plates with a single digit
            for (int i = 0; i < 200; i++) {
                assertThat(usFaker.vehicle().licensePlate(state)).as(state)
                    .matches("[A-Z\\d]+([ ·-][A-Z\\d]+)*")
                    .hasSizeBetween(minLength, 8);
            }
        }
    }

    @RepeatedTest(100)
    void usLicensePlatesAreInTheRangesOfTheState() {
        BaseFaker usFaker = new BaseFaker(Locale.US);
        assertThat(usFaker.vehicle().licensePlate("NC")).matches("[A-Z][A-M][A-Z]-\\d{4}");
        assertThat(usFaker.vehicle().licensePlate("SD")).matches("(\\d[A-Z]\\d|[1-5]\\d[A-Z]|6[0-7][A-Z]) \\d{3}");
        assertThat(usFaker.vehicle().licensePlate("MT")).matches(
            "\\d-\\d{5}[A-Z]|\\d[A-Z]{3}\\d{2}|([1-4]\\d|5[0-6])(-\\d{4}[A-Z]|[A-Z]{2}\\d{2})");
        assertThat(usFaker.vehicle().licensePlate("NE")).matches(
            "[A-Z]{3} \\d{3}|\\d-([A-Z]\\d{4}|[A-Z]{2}\\d{3})|([1-8]\\d|9[0-3])-([A-Z]\\d{3}|[A-Z]{2}\\d{2})");
        assertThat(usFaker.vehicle().licensePlate("WY")).matches(
            "(\\d|1\\d|2[0-3]|99)-\\d{5}|(DV|PHS|WYO)-\\d{4}|\\d{4}|(GS|AF|AR|CG|MC|MM|NA)\\d{3}");
    }

    @RepeatedTest(10)
    void testLicensePlateWithParam_Canada() {
        BaseFaker test = new BaseFaker(Locale.CANADA);
        assertThat(test.vehicle().licensePlate("MB")).matches(WORDS_MATCH);
        assertThat(test.vehicle().licensePlate("ON")).matches(WORDS_MATCH);
    }

    @ParameterizedTest
    @ValueSource(strings = {"es-AR", "en-AR", "de-DE", "pt-BR", "en-CA"})
    void licensePlateByStateDoesNotFallBackToUsa(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        assertThatThrownBy(() -> localFaker.vehicle().licensePlate("CA"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("vehicle.license_plate_by_state.CA is not configured for locale ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "en-US", "es-US"})
    void licensePlateByStateInUsa(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        assertThat(localFaker.vehicle().licensePlate("CA")).matches("\\d[A-Z]{3}\\d{3}");
    }

    @Nested
    class ModelsByMake extends ProviderListTest<BaseFaker> {
        private static final String KEY = "vehicle.models_by_make";
        private final BaseFaker baseFaker = new BaseFaker();

        @Override
        protected BaseFaker getFaker() {
            return baseFaker;
        }

        @Override
        protected Collection<TestSpec> providerListTest() {
            // the makes come from the data, so a newly added make is checked without touching this test
            Map<String, ?> modelsByMake = baseFaker.fakeValuesService().fetchObject(KEY, baseFaker.getContext());
            return modelsByMake.keySet().stream()
                .map(make -> TestSpec.of(() -> baseFaker.vehicle().model(make), KEY + "." + make))
                .toList();
        }
    }
}
