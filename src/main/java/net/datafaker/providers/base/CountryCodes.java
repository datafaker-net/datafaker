package net.datafaker.providers.base;

/**
 * Some Datafaker locales (e.g. {@code ca-CAT}) use a country code that is not an ISO 3166-1 alpha-2 code.
 */
final class CountryCodes {
    private CountryCodes() {
    }

    /**
     * @return ISO 3166-1 alpha-2 code for the country of a Datafaker locale; any other code is returned as is
     */
    static String toIso2(String country) {
        return switch (country) {
            case "CAT" -> "ES";
            case "NEP" -> "NP";
            case "PAK" -> "PK";
            case "BORK" -> "US"; // fictional Swedish Chef locale
            default -> country;
        };
    }
}
