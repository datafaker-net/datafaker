package net.datafaker.providers.base;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.Arguments;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

public class VehicleLocaleTest extends ProviderListLocaleTest {

    private static final String IRISH_VEHICLE_LICENCE_PLATE_REGEX = "[0-9]{2}[1|2]-[A-Z]{1,2}-[0-9]{1,6}";
    private static final String UKRAINIAN_VEHICLE_LICENCE_PLATE_REGEX = "^(AA|KA|AB|KB|AC|KC|AE|KE|AH|KH|AI|KI|AK|KK|AM|KM|AO|KO|AP|KP|AT|KT|AX|KX|BA|HA|BB|HB|BC|HC|BE|HE|BH|HH|BI|HI|BK|HK|BM|HM|BO|HO|BT|HT|BX|HX|CA|IA|CB|IB|CE|IE|CH|IH)\\d{4}[A-Z]{2}$";

    @Override
    protected Stream<Arguments> localeProviderListTest() {
        return Stream.concat(
            internationalFakers().stream().map(faker ->
                arguments(TestSpec.of(() -> faker.vehicle().transmission(), "vehicle.transmissions", "[\\w\\s]{3,15}"), faker)),

            internationalFakers().stream().map(faker ->
                arguments(TestSpec.of(() -> faker.vehicle().fuelType(), "vehicle.fuel_types", "[\\w\\d\\-\\/\\s]{3,30}"), faker))
        );
    }

    @RepeatedTest(10)
    void testLicensePlate_Ukraine() {
        assertThat(fakerUA.vehicle().licensePlate()).matches(UKRAINIAN_VEHICLE_LICENCE_PLATE_REGEX);
    }

    @RepeatedTest(10)
    void testLicensePlate_Ireland() {
        assertThat(fakerIE.vehicle().licensePlate()).matches(IRISH_VEHICLE_LICENCE_PLATE_REGEX);
    }

    @Test
    void brazilianLicensePlatesByState() {
        BaseFaker brazilian = new BaseFaker(new Locale("pt", "BR"));
        Map<String, ?> platesByState = brazilian.fakeValuesService().fetchObject("vehicle.license_plate_by_state", brazilian.getContext());

        assertThat(platesByState).hasSize(27);
        for (String state : platesByState.keySet()) {
            for (int i = 0; i < 100; i++) {
                assertThat(brazilian.vehicle().licensePlate(state)).as(state).matches("[A-Z]{3}-[0-9]{4}");
            }
        }
    }

    @RepeatedTest(100)
    void brazilianLicensePlateIsInTheRangeOfTheState() {
        BaseFaker brazilian = new BaseFaker(new Locale("pt", "BR"));
        assertThat(brazilian.vehicle().licensePlate("AP")).matches("(NE[I-Z]|NF[AB]|QL[N-T])-[0-9]{4}");
    }
}
