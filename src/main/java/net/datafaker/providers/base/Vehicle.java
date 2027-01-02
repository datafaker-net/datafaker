package net.datafaker.providers.base;


import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * @since 0.8.0
 */
public class Vehicle extends AbstractProvider<BaseProviders> {

    // The 10th character is the model year: a year code has no I, O, Q, U, Z or 0.
    // The 11th character is the plant of manufacture.
    static final String VIN_REGEX = "([A-HJ-NPR-Z0-9]){3}[A-HJ-NPR-Z0-9]{5}[A-HJ-NPR-Z0-9]{1}[A-HJ-NPR-TV-Y1-9]{1}[A-HJ-NPR-Z0-9]{1}[A-HJ-NPR-Z0-9]{1}\\d{5}";

    // The weight of each position of a VIN in its check digit, and the value of each letter from A to Z.
    // I, O and Q do not occur in a VIN.
    private static final int[] VIN_WEIGHTS = {8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final String VIN_LETTER_VALUES = "12345678-12345-7-923456789";

    public Vehicle(BaseProviders faker) {
        super(faker);
    }

    /**
     * Returns a vehicle identification number. Its 9th character is the check digit, which North American
     * VINs must have: a digit, or X for 10.
     */
    public String vin() {
        String vin = faker.regexify(VIN_REGEX);
        return vin.substring(0, 8) + vinCheckDigit(vin) + vin.substring(9);
    }

    static char vinCheckDigit(String vin) {
        int sum = 0;
        for (int i = 0; i < VIN_WEIGHTS.length; i++) {
            char c = vin.charAt(i);
            int value = c >= '0' && c <= '9' ? c - '0' : VIN_LETTER_VALUES.charAt(c - 'A') - '0';
            sum += value * VIN_WEIGHTS[i];
        }
        int remainder = sum % 11;
        return remainder == 10 ? 'X' : (char) ('0' + remainder);
    }

    public String manufacturer() {
        return resolve("vehicle.manufacture");
    }

    public String make() {
        return resolve("vehicle.makes");
    }

    public String model() {
        return model(make());
    }

    public String model(String make) {
        return resolve("vehicle.models_by_make." + make);
    }

    public String makeAndModel() {
        String make = make();
        return make + " " + model(make);
    }

    public String style() {
        return resolve("vehicle.styles");
    }

    public String color() {
        return resolve("vehicle.colors");
    }

    public String upholsteryColor() {
        return resolve("vehicle.upholstery_colors");
    }

    public String upholsteryFabric() {
        return resolve("vehicle.upholstery_fabrics");
    }

    public String upholstery() {
        return resolve("vehicle.upholsteries");
    }

    public String transmission() {
        return resolve("vehicle.transmissions");
    }

    public String driveType() {
        return resolve("vehicle.drive_types");
    }

    public String fuelType() {
        return resolve("vehicle.fuel_types");
    }

    public String carType() {
        return resolve("vehicle.car_types");
    }

    public String engine() {
        return resolve("vehicle.engine_sizes")
            + " "
            + resolve("vehicle.cylinder_engine");
    }

    public List<String> carOptions() {
        return carOptions(5, 10);
    }

    public List<String> carOptions(int min, int max) {
        int optionSize = faker.number().numberBetween(min, max);
        List<String> arr = new ArrayList<>(optionSize);
        while (optionSize > 0) {
            arr.add(faker.resolve("vehicle.car_options"));
            optionSize -= 1;
        }
        return arr;
    }

    public List<String> standardSpecs() {
        return standardSpecs(5, 10);
    }

    public List<String> standardSpecs(int min, int max) {
        int standardSpecsSize = faker.number().numberBetween(min, max);
        List<String> arr = new ArrayList<>(standardSpecsSize);
        while (standardSpecsSize > 0) {
            arr.add(faker.resolve("vehicle.standard_specs"));
            standardSpecsSize -= 1;
        }
        return arr;
    }

    public String doors() {
        return resolve("vehicle.doors");
    }

    public String licensePlate() {
        return faker.bothify(faker.resolve("vehicle.license_plate")).toUpperCase(Locale.ROOT);
    }

    /**
     * @throws IllegalArgumentException if the current locale has no license plates for the given state
     */
    @Nullable
    public String licensePlate(String stateAbbreviation) {
        if (stateAbbreviation.isEmpty()) {
            return null;
        }

        String licensePlatesByState = resolveByState("vehicle.license_plate_by_state", stateAbbreviation);
        return faker.bothify(licensePlatesByState).toUpperCase(Locale.ROOT);
    }
}
