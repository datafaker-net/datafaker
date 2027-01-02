package net.datafaker.providers.base;

import net.datafaker.Faker;
import net.datafaker.service.FakeValuesService;
import net.datafaker.service.FakerContext;
import net.datafaker.service.RandomService;
import org.assertj.core.api.Condition;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AddressTest {

    private final Faker faker = new Faker();
    private final char decimalSeparator = new DecimalFormatSymbols(faker.getContext().getLocale()).getDecimalSeparator();
    private static final Faker US_FAKER = new Faker(new Locale("en", "US"));
    private static final Faker NL_FAKER = new Faker(new Locale("nl", "NL"));
    private static final Faker BELGIAN_FAKER = new Faker(new Locale("nl", "BE"));
    private static final Faker RU_FAKER = new Faker(new Locale("ru", "RU"));
    private static final Faker AU_FAKER = new Faker(new Locale("en", "AU"));
    private static final Faker IE_FAKER = new Faker(new Locale("en", "IE"));
    private static final List<String> DUBLIN_POSTAL_DISTRICTS = List.of(
        "D01", "D02", "D03", "D04", "D05", "D06", "D6W", "D07", "D08", "D09", "D10",
        "D11", "D12", "D13", "D14", "D15", "D16", "D17", "D18", "D20", "D22", "D24"
    );
    private static final Pattern IRISH_ADDRESS = Pattern.compile(
        "(?:.+, [A-Z].+, Co\\. [A-Z].+)|" +
        "(?:.+, Dublin (?:" + String.join("|", DUBLIN_POSTAL_DISTRICTS) + "))|" +
        "(?:.+, [A-Z].+, (?:Ireland|Republic of Ireland))"
    );
    private static final Pattern CYRILLIC_LETTERS = Pattern.compile(".*[а-яА-Я].*");

    /**
     * Korean letters followed by an administrative suffix:
     * 시 (si, city), 군 (gun, county) or 구 (gu, district) - e.g. "강릉시", "영월군", "마포구".
     */
    private static final Pattern KOREAN_CITY_WITH_SUFFIX = Pattern.compile("\\p{IsHangul}+[시군구]");
    private static final Pattern KOREAN_POSTCODE = Pattern.compile("(0[1-8]|1[0-8]|2[1-9]|[3-5]\\d|6[1-3])\\d{3}");

    private static final Condition<String> IS_A_NUMBER = new Condition<>(s -> {
        try {
            Double.valueOf(s);
        } catch (NumberFormatException ignore) {
            return false;
        }
        return true;
    }, "Is a number");

    private static final BiFunction<String, String, Pattern> BI_LAT_LON_REGEX =
        (decimalDelimiter, delimiter) ->
            Pattern.compile("-?\\d{1,2}" + decimalDelimiter + "\\d{5,10}" + delimiter + "-?\\d{1,3}" + decimalDelimiter + "\\d{5,10}+");

    private static final BiFunction<String, String, Pattern> BI_LON_LAT_REGEX =
        (decimalDelimiter, delimiter) ->
            Pattern.compile("-?\\d{1,3}" + decimalDelimiter + "\\d{5,10}+" + delimiter + "-?\\d{1,2}" + decimalDelimiter + "\\d{5,10}");

    private final static Function<Locale, String> ESCAPED_DECIMAL_SEPARATOR = t -> "\\" + new DecimalFormatSymbols(t).getDecimalSeparator();

    @ParameterizedTest
    @ValueSource(strings = {"en", "id", "ca", "cs"})
    void testLatinStreetName() {
        final BaseFaker faker = new BaseFaker();
        assertThat(faker.address().streetName()).isNotEmpty().doesNotMatch(CYRILLIC_LETTERS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"be", "bg", "by", "mk", "ru", "ru_MD", "uk"})
    void testCyrillicStreetName(String cyrillicLocale) {
        final BaseFaker localFaker = new BaseFaker(new Locale(cyrillicLocale));
        assertThat(localFaker.address().streetName()).isNotEmpty().matches(CYRILLIC_LETTERS);
    }

    @Test
    void testStreetAddressStartsWithNumber() {
        final String streetAddress = faker.address().streetAddress();
        assertThat(streetAddress).matches("[0-9]+ .+");
    }

    @Test
    void testStreetAddressNumberIsANumberGreaterZero() {
        final String streetAddressNumber = faker.address().streetAddressNumber();
        assertThat(streetAddressNumber).matches("[1-9][0-9]*");
    }

    @Test
    void usingOnlyCountryCodeWithoutLanguage() {
        assertThat(new BaseFaker(new Locale("xx", "AL")).address().countryCode()).isEqualTo("AL");
        assertThat(new BaseFaker(new Locale("xx", "AM")).address().countryCode()).isEqualTo("AM");
        assertThat(new BaseFaker(new Locale("xx", "BG")).address().countryCode()).isEqualTo("BG");
        assertThat(new BaseFaker(new Locale("xx", "BY")).address().countryCode()).isEqualTo("BY");
        assertThat(new BaseFaker(new Locale("xx", "BY")).address().postcode()).matches("\\d{6}");
        assertThat(new BaseFaker(new Locale("xx", "EE")).address().postcode()).matches("\\d{5}");
    }

    @RepeatedTest(10)
    void testLatitude() {
        String latStr = faker.address().latitude().replace(decimalSeparator, '.');
        assertThat(latStr).is(IS_A_NUMBER);
        Double lat = Double.valueOf(latStr);
        assertThat(lat).isBetween(-90.0, 90.0);
    }

    @RepeatedTest(10)
    void testLongitude() {
        String longStr = faker.address().longitude().replace(decimalSeparator, '.');
        assertThat(longStr).is(IS_A_NUMBER);
        Double lon = Double.valueOf(longStr);
        assertThat(lon).isBetween(-180.0, 180.0);
    }

    @RepeatedTest(10)
    void testLocaleLatitude() {
        BaseFaker engFaker = new BaseFaker(Locale.ENGLISH);
        String engLatStr = engFaker.address().latitude();
        assertThat(engLatStr).matches("-?\\d{1,3}\\.\\d+");
    }

    @RepeatedTest(10)
    void testLocaleLongitude() {
        BaseFaker engFaker = new BaseFaker(Locale.ENGLISH);
        String engLatStr = engFaker.address().longitude();
        assertThat(engLatStr).matches("-?\\d{1,3}\\.\\d+");
    }

    @Test
    void testTimeZone() {
        assertThat(faker.address().timeZone()).matches("[A-Za-z_]+/[A-Za-z_]+[/A-Za-z_]*");
    }

    @Test
    void testState() {
        assertThat(faker.address().state()).matches("[A-Za-z ]+");
    }

    @Test
    void testCity() {
        assertThat(faker.address().city()).matches("[A-Za-z'() ]+");
    }

    @Test
    void testCityName() {
        assertThat(faker.address().cityName()).matches("[A-Za-z'() ]+");
    }

    @Test
    void koreanCityHasItsRealAdministrativeSuffix() {
        BaseFaker koFaker = new BaseFaker(Locale.KOREAN);
        List<String> cityNames = koFaker.fakeValuesService().fetchObject("address.city_name", koFaker.getContext());

        assertThat(cityNames)
            .isNotEmpty()
            .allSatisfy(name -> assertThat(name).matches(KOREAN_CITY_WITH_SUFFIX));

        assertThat(koFaker.address().city()).isIn(cityNames);
        assertThat(koFaker.address().cityName()).isIn(cityNames);
    }

    @Test
    void koreanStatesHaveTheMergedJeonnamGwangju() {
        BaseFaker koFaker = new BaseFaker(Locale.KOREAN);
        List<String> states = koFaker.fakeValuesService().fetchObject("address.state", koFaker.getContext());
        List<String> stateAbbrs = koFaker.fakeValuesService().fetchObject("address.state_abbr", koFaker.getContext());

        assertThat(states).contains("전남광주").doesNotContain("전남", "광주").hasSize(16);
        assertThat(stateAbbrs).contains("전남광주").doesNotContain("전남", "광주").hasSize(16);
    }

    @ParameterizedTest
    @CsvSource({"MX, 32, CMX", "PY, 18, CEN", "AR, 24, CABA"})
    void latinAmericanStateAbbrIsNotSpanish(String country, int size, String code) {
        // both "en-MX" and "es-MX" take the abbreviations from "_MX.yml"
        BaseFaker countryFaker = new BaseFaker(new Locale("en", country));
        BaseFaker localFaker = new BaseFaker(new Locale("es", country));
        List<String> expected = countryFaker.fakeValuesService().fetchObject("address.state_abbr", countryFaker.getContext());
        List<String> actual = localFaker.fakeValuesService().fetchObject("address.state_abbr", localFaker.getContext());

        assertThat(actual).isEqualTo(expected).hasSize(size).contains(code).doesNotContain("And", "Cat", "Vas");
        assertThat(localFaker.address().stateAbbr()).isIn(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"es", "es-ES", "ca-ES", "en-ES"})
    void spainHasSpanishRegions(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        List<String> states = localFaker.fakeValuesService().fetchObject("address.state", localFaker.getContext());
        List<String> stateAbbrs = localFaker.fakeValuesService().fetchObject("address.state_abbr", localFaker.getContext());

        assertThat(states).hasSize(17).contains("Andalucía");
        assertThat(stateAbbrs).hasSize(17).contains("And");
    }

    @ParameterizedTest
    @CsvSource({
        "BO, 9, Cochabamba, C", "CL, 16, Valparaíso, VS", "CO, 33, Antioquia, ANT", "CR, 7, Alajuela, A",
        "CU, 16, La Habana, 03", "DO, 32, Puerto Plata, 18", "EC, 24, Pichincha, P", "GQ, 8, Bioko Norte, BN",
        "GT, 22, Guatemala, 01", "HN, 18, Cortés, CR", "NI, 17, Managua, MN", "PA, 14, Colón, 3",
        "PE, 25, Cusco, CUS", "SV, 14, San Salvador, SS", "UY, 19, Montevideo, MO", "VE, 25, Zulia, V"
    })
    void spanishSpeakingCountriesHaveTheirOwnStates(String country, int size, String state, String code) {
        BaseFaker localFaker = new BaseFaker(new Locale("es", country));
        List<String> states = localFaker.fakeValuesService().fetchObject("address.state", localFaker.getContext());
        List<String> codes = localFaker.fakeValuesService().fetchObject("address.state_abbr", localFaker.getContext());

        assertThat(states).hasSize(size).doesNotHaveDuplicates().contains(state);
        assertThat(codes).hasSize(size).doesNotHaveDuplicates();
        assertThat(codes.indexOf(code)).isEqualTo(states.indexOf(state));
        assertThat(localFaker.address().stateAbbr()).isIn(codes);
    }

    @ParameterizedTest
    @CsvSource({"bo, BO", "co, CO", "cr, CR", "cu, CU", "pa, PA", "sv, SV", "ve, VE"})
    void languageIsNotMistakenForCountryWithSameCode(String language, String country) {
        BaseFaker languageFaker = new BaseFaker(new Locale(language));
        BaseFaker countryFaker = new BaseFaker(new Locale("es", country));
        List<String> languageStates = languageFaker.fakeValuesService().fetchObject("address.state", languageFaker.getContext());
        List<String> countryStates = countryFaker.fakeValuesService().fetchObject("address.state", countryFaker.getContext());

        assertThat(languageStates).isNotEqualTo(countryStates);
    }

    @Test
    void spanishSpeakersInUsaLiveInUsStates() {
        BaseFaker enFaker = new BaseFaker(Locale.US);
        BaseFaker esFaker = new BaseFaker(new Locale("es", "US"));
        List<String> expected = enFaker.fakeValuesService().fetchObject("address.state_abbr", enFaker.getContext());
        List<String> actual = esFaker.fakeValuesService().fetchObject("address.state_abbr", esFaker.getContext());
        List<String> states = esFaker.fakeValuesService().fetchObject("address.state", esFaker.getContext());

        assertThat(actual).isEqualTo(expected);
        assertThat(states).hasSize(50).contains("California", "Nueva York").doesNotContain("Andalucía");
        for (String state : actual) {
            assertThat(esFaker.address().zipCodeByState(state)).matches("\\d{5}");
        }
    }

    @Test
    void indianStatesAndUnionTerritoriesAreCurrent() {
        BaseFaker inFaker = new BaseFaker(new Locale("en", "IN"));
        List<String> states = inFaker.fakeValuesService().fetchObject("address.state", inFaker.getContext());
        List<String> abbrs = inFaker.fakeValuesService().fetchObject("address.state_abbr", inFaker.getContext());

        assertThat(states)
            .hasSize(36)
            .doesNotHaveDuplicates()
            .contains("Madhya Pradesh", "Odisha", "Uttarakhand", "Puducherry", "Ladakh",
                "Dadra and Nagar Haveli and Daman and Diu")
            .doesNotContain("Madya Pradesh", "Orissa", "Uttaranchal", "Pondicherry",
                "Dadar and Nagar Haveli", "Dadra and Nagar Haveli", "Daman and Diu");
        assertThat(abbrs).containsExactlyInAnyOrder(
            "AN", "AP", "AR", "AS", "BR", "CG", "CH", "DH", "DL", "GA", "GJ", "HP",
            "HR", "JH", "JK", "KA", "KL", "LA", "LD", "MH", "ML", "MN", "MP", "MZ",
            "NL", "OD", "PB", "PY", "RJ", "SK", "TN", "TR", "TS", "UK", "UP", "WB");
        assertThat(inFaker.address().state()).isIn(states);
        assertThat(inFaker.address().stateAbbr()).isIn(abbrs);
    }

    @RepeatedTest(100)
    void koreanPostcodeStartsWithAnAssignedPrefix() {
        BaseFaker krFaker = new BaseFaker(new Locale("ko", "KR"));

        assertThat(krFaker.address().postcode()).matches(KOREAN_POSTCODE);
        assertThat(krFaker.address().zipCode()).matches(KOREAN_POSTCODE);
    }

    @Test
    void testCountry() {
        assertThat(faker.address().country()).matches("[\\p{L}\\- &.,'’()\\d]+");
    }

    @Test
    void testCountryCode() {
        assertThat(faker.address().countryCode()).matches("[A-Z]{2}");
    }

    @Test
    void testStreetAddressIncludeSecondary() {
        assertThat(faker.address().streetAddress(true)).isNotEmpty();
    }

    @Test
    void testCityWithLocaleFranceAndSeed() {
        long seed = (long) (Long.MAX_VALUE * Math.random());
        BaseFaker firstFaker = new BaseFaker(Locale.FRANCE, new Random(seed));
        BaseFaker secondFaker = new BaseFaker(Locale.FRANCE, new Random(seed));
        for (int i = 0; i < 100; i++) {
            assertThat(firstFaker.address().city()).isEqualTo(secondFaker.address().city());
        }
    }

    @Test
    void testFullAddress() {
        assertThat(faker.address().fullAddress()).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"es", "es-ES", "es-MX", "es-PY"})
    void spanishFullAddressHasAtMostOneSecondaryAddress(String locale) {
        BaseFaker localFaker = new BaseFaker(Locale.forLanguageTag(locale));
        Pattern secondaryAddress = Pattern.compile("(Esc\\.|Puerta|Apartamento|Departamento|Depto\\.|Interior|Int\\.|Piso) [A-Z]?\\d|\\dª Planta|Planta (?:alta|baja)");
        for (int i = 0; i < 100; i++) {
            String fullAddress = localFaker.address().fullAddress();
            assertThat(fullAddress).doesNotContain("?", "#");
            assertThat(secondaryAddress.matcher(fullAddress).results().count()).as(fullAddress).isLessThanOrEqualTo(1);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"es-MX", "es-PY"})
    void spanishSecondaryAddressReplacesPlaceholders(String locale) {
        BaseFaker localFaker = new BaseFaker(Locale.forLanguageTag(locale));
        Pattern secondaryAddress = Pattern.compile(
            "Apartamento \\d{2}|Departamento \\d{3}|Depto\\. \\d{3}|Interior ([A-Z]\\d|\\d{3})|Int\\. \\d|Piso \\d{1,2}|\\dª Planta|Planta (?:alta|baja)");
        for (int i = 0; i < 100; i++) {
            assertThat(localFaker.address().secondaryAddress()).matches(secondaryAddress);
        }
    }

    @Test
    void fullAddress_estonia() {
        BaseFaker f = new BaseFaker(new Locale("et", "EE"));
        assertThat(f.address().fullAddress()).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"it", "it-IT", "it-CH"})
    void italianFullAddressHasAtMostOneSecondaryAddress(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        Pattern secondaryAddress = Pattern.compile("(Appartamento|Piano) \\d");
        for (int i = 0; i < 100; i++) {
            String fullAddress = localFaker.address().fullAddress();
            assertThat(secondaryAddress.matcher(fullAddress).results().count()).as(fullAddress).isLessThanOrEqualTo(1);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"es", "es-ES", "es-US", "es-CO", "es-CL", "es-MX", "es-AR", "ca-ES", "ca-CAT", "en-ES", "fi-FI"})
    void houseNumberIsSeparatedFromStreetName(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        for (int i = 0; i < 100; i++) {
            assertThat(localFaker.address().streetAddress())
                .matches(".*\\p{L}\\.?,? (\\d+|[sS]/[nN]\\.?)( .+)?")
                .doesNotContain("  ", " ,")
                .doesNotContainPattern(",\\S")
                // two letters, because "Interior B3" is a valid secondary address in es-MX
                .doesNotContainPattern("\\p{L}{2}\\d|\\p{L}[sS]/[nN]");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"es", "es-ES", "ca-ES", "ca-CAT", "en-ES"})
    void spanishBuildingNumberHasNoSeparator(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        for (int i = 0; i < 100; i++) {
            assertThat(localFaker.address().buildingNumber()).matches("\\d{1,2}|s/n\\.");
        }
    }

    @Test
    void eirCode_ireland() {
        BaseFaker f = new BaseFaker(new Locale("en", "IE"));
        assertThat(f.address().eircode()).isNotEmpty();
    }

    @RepeatedTest(100)
    void postcode_india() {
        BaseFaker f = new BaseFaker(new Locale("en", "IN"));
        assertThat(f.address().postcode()).matches("[1-9]\\d{5}");
    }

    @Test
    void testZipCodeByState() {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        assertThat(localFaker.address().zipCodeByState(localFaker.address().stateAbbr())).matches("[0-9]{5}");
    }

    @Test
    void testHungarianZipCodeByState() {
        final BaseFaker localFaker = new BaseFaker(new Locale("hu"));
        assertThat(localFaker.address().zipCodeByState(localFaker.address().stateAbbr())).matches("[0-9]{4}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "en-US", "es-US"})
    void zipCodeByStateInUsa(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        assertThat(localFaker.address().zipCodeByState("CA")).matches("9\\d{4}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"fr-FR", "en-GB", "pt-PT", "ru", "sv", "und", "en-Latn", "en-001"})
    void localesWithoutOwnStatesUseUsStates(String languageTag) {
        BaseFaker localFaker = new BaseFaker(Locale.forLanguageTag(languageTag));
        String state = localFaker.address().stateAbbr();
        assertThat(localFaker.address().zipCodeByState(state)).matches("\\d{5}");
        assertThat(localFaker.vehicle().licensePlate("CA")).matches("\\d[A-Z]{3}\\d{3}");
    }

    @Test
    void zipCodeByStateUsesCustomEnglishData(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("custom.yml"), """
            en:
              faker:
                address:
                  postcode_by_state:
                    QQ: "77###"
            """);
        BaseFaker localFaker = new BaseFaker(Locale.GERMANY);
        localFaker.addPath(Locale.ENGLISH, file);

        assertThat(localFaker.address().zipCodeByState("QQ")).matches("77\\d{3}");
        assertThatThrownBy(() -> localFaker.address().zipCodeByState("CA")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zipCodeByStateUsesOverriddenFetchObject() {
        FakeValuesService service = new FakeValuesService() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T fetchObject(String key, FakerContext context) {
                return "address.postcode_by_state.QQ".equals(key) ? (T) List.of("77###") : super.fetchObject(key, context);
            }
        };
        BaseFaker localFaker = new BaseFaker(service, new FakerContext(Locale.GERMANY, new RandomService()));

        assertThat(localFaker.address().zipCodeByState("QQ")).matches("77\\d{3}");
    }

    @Test
    void zipCodeByStateInBrazil() {
        BaseFaker localFaker = new BaseFaker(new Locale("pt", "BR"));
        assertThat(localFaker.address().zipCodeByState("MG")).matches("3\\d{4}-\\d{3}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"es-AR", "en-AR", "de-DE", "pt-BR", "hu", "en-CA"})
    void zipCodeByStateDoesNotFallBackToUsa(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        assertThatThrownBy(() -> localFaker.address().zipCodeByState("CA"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("address.postcode_by_state.CA is not configured for locale ");
    }

    @Test
    void testCountyByZipCode() {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        assertThat(localFaker.address().countyByZipCode("47732")).isNotEmpty();
    }

    static Collection<String> argentineZipCodesSource() {
        return Stream.generate(() -> new BaseFaker(Locale.forLanguageTag("es-AR")).address().zipCode())
            .distinct().limit(4025)
            .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @MethodSource("argentineZipCodesSource")
    void testArgentineZipCodes(String zipCode) {
        assertThat(zipCode).matches("^[ABDEFGHJKLMNPQRSTUVWXYZ][0-9]{4}$");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"1", "asd", "qwe", "wrong"})
    void testCountyForWrongZipCode(String zipCode) {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        assertThatThrownBy(() -> localFaker.address().countyByZipCode(zipCode))
            .isInstanceOf(RuntimeException.class)
            .hasMessage("County is not configured for postcode " + zipCode);
    }

    @Test
    void testStreetPrefix() {
        assertThat(faker.address().streetPrefix()).isNotEmpty();
    }

    @Test
    void testStreetSuffix() {
        assertThat(faker.address().streetSuffix()).isNotEmpty();
    }

    @Test
    void testCityPrefix() {
        assertThat(faker.address().cityPrefix()).isNotEmpty();
    }

    @Test
    void testCitySuffix() {
        assertThat(faker.address().citySuffix()).isNotEmpty();
    }

    @RepeatedTest(10)
    void testMailbox() {
        assertThat(faker.address().mailBox()).matches("PO Box [0-9]{2,4}");
    }

    @Test
    void testZipIsFiveChars() {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        assertThat(localFaker.address().zipCode()).hasSize(5);
    }

    @Test
    void testZipPlus4IsTenChars() {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        assertThat(localFaker.address().zipCodePlus4()).hasSize(10);  // includes dash
    }

    @Test
    void testZipPlus4IsNineDigits() {
        final BaseFaker localFaker = new BaseFaker(new Locale("en", "US"));
        final String[] zipCodeParts = localFaker.address().zipCodePlus4().split("-");
        assertThat(zipCodeParts[0]).matches("[0-9]{5}");
        assertThat(zipCodeParts[1]).matches("[0-9]{4}");
    }

    @RepeatedTest(10)
    void testLatLonEnUs() {
        assertThat(US_FAKER.address().latLon())
            .matches(BI_LAT_LON_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(US_FAKER.getContext().getLocale()), ","));
    }

    @RepeatedTest(10)
    void testLatLonNl() {
        assertThat(NL_FAKER.address().latLon())
            .matches(BI_LAT_LON_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(NL_FAKER.getContext().getLocale()), ","));
    }

    @RepeatedTest(10)
    void testLonLatEnUs() {
        assertThat(US_FAKER.address().lonLat())
            .matches(BI_LON_LAT_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(US_FAKER.getContext().getLocale()), ","));
    }

    @RepeatedTest(10)
    void testLonLatNl() {
        assertThat(NL_FAKER.address().lonLat())
            .matches(BI_LON_LAT_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(NL_FAKER.getContext().getLocale()), ","));
    }

    @Test
    void testLonLatRU() {
        assertThat(RU_FAKER.address().lonLat(";"))
            .matches(BI_LON_LAT_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(RU_FAKER.getContext().getLocale()), ";"));
    }

    @Test
    void testLatLonRU() {
        assertThat(RU_FAKER.address().latLon(";"))
            .matches(BI_LAT_LON_REGEX.apply(ESCAPED_DECIMAL_SEPARATOR.apply(RU_FAKER.getContext().getLocale()), ";"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bg", "ru", "uk", "by"})
    void cyrillicStreetName(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        assertThat(localFaker.address().streetName()).isNotEmpty().matches(CYRILLIC_LETTERS);
    }

    @RepeatedTest(10)
    void ukrainianFullAddress() {
        BaseFaker localFaker = new BaseFaker(new Locale("uk", "UA"));
        assertThat(localFaker.address().fullAddress()).matches("\\S+ \\S+, \\d+, (кв\\. \\d+, )?[^,\\d]+, \\d{5}");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "bg", "ca", "ca-CAT", "ca-ES", "da-DK", "el-GR", "en-GB", "en-IL", "en-MD", "en-MS", "en-NEP", "en-NG", "en-PH",
        "en-SE", "en-SG", "en-UG", "en-ZA", "fa", "fi-FI", "hr", "id", "id-ID", "lv", "mk", "nb-NO", "no-NO", "pt", "pt-PT",
        "ro-MD", "sq", "sv", "sv-SE", "th", "tr", "uk"
    })
    void fullAddressOutsideUsaHasNoUsState(String locale) {
        BaseFaker localFaker = new BaseFaker(new Locale(locale));
        for (int i = 0; i < 50; i++) {
            assertThat(localFaker.address().fullAddress())
                .doesNotContain("  ")
                .doesNotContainPattern(", [A-Z]{2} ");
        }
    }

    @RepeatedTest(50)
    void catalanFullAddressHasAtMostOneSecondaryAddress() {
        BaseFaker localFaker = new BaseFaker(new Locale("ca-CAT"));
        assertThat(localFaker.address().fullAddress()).doesNotContainPattern("(Esc\\.|Porta) \\d+.*(Esc\\.|Porta) \\d+");
    }

    @RepeatedTest(10)
    void malaysianFullAddress() {
        BaseFaker localFaker = new BaseFaker(new Locale("en-MS"));
        assertThat(localFaker.address().fullAddress()).matches("((Apt\\.|Suite) \\d+, )?No\\. \\d+, [^,]+, \\d{5} [^,]+");
    }

    @RepeatedTest(10)
    void southAfricanPostcode() {
        BaseFaker localFaker = new BaseFaker(new Locale("en-ZA"));
        assertThat(localFaker.address().postcode()).matches("\\d{4}");
        assertThat(localFaker.address().fullAddress()).matches(".+, [^,]+, \\d{4}");
    }

    @RepeatedTest(10)
    void dutchAddress() {
        assertThat(NL_FAKER.address().stateAbbr()).matches("[A-Z]{2}");
        assertThat(NL_FAKER.address().fullAddress()).matches("[A-Z].+, [0-9]{4} [A-Z]{2}, [A-Z].+");
    }

    @RepeatedTest(10)
    void belgianSAddress() {
        assertThat(BELGIAN_FAKER.address().stateAbbr()).matches("[A-Z]{3}");
        assertThat(BELGIAN_FAKER.address().fullAddress()).matches("[A-Z].+, [0-9]{4}, [A-Z].+");
    }

    @RepeatedTest(10)
    void belgianZipcode() {
        assertThat(Integer.valueOf(BELGIAN_FAKER.address().zipCode())).isBetween(1000, 9992);
    }

    @RepeatedTest(10)
    void australiaAddress() {
        assertThat(AU_FAKER.address().fullAddress()).matches("(Unit|[0-9]).+, [A-Z].+, [A-Z]{2,3} [0-9]{4}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"fr-FR", "fr-CA", "fr-CH"})
    void frenchStreetName(String locale) {
        Faker frenchFaker = new Faker(Locale.forLanguageTag(locale));
        List<String> prefixes = frenchFaker.fakeValuesService().fetchObject("address.street_prefix", frenchFaker.getContext());

        assertThat(prefixes).containsExactlyInAnyOrder(
            "Allée", "Voie", "Rue", "Avenue", "Boulevard", "Quai", "Passage", "Impasse", "Place");
        assertThat(frenchFaker.address().streetName()).matches("(" + String.join("|", prefixes) + ") .+");
    }

    @RepeatedTest(100)
    void canadianFrenchStreetAddress() {
        Faker canadianFaker = new Faker(Locale.CANADA_FRENCH);
        assertThat(canadianFaker.address().streetAddress()).matches("\\d+ \\p{Lu}.+");
    }

    @Test
    void dublinPostalDistricts() {
        List<String> districts = IE_FAKER.fakeValuesService().fetchObject("address.dublin-postcode", IE_FAKER.getContext());

        assertThat(districts).containsExactlyInAnyOrderElementsOf(DUBLIN_POSTAL_DISTRICTS);
    }

    @RepeatedTest(10)
    void irishAddress() {
        assertThat(IE_FAKER.address().fullAddress()).matches(IRISH_ADDRESS);
    }

    @RepeatedTest(10)
    void testCityCnSuffix() {
        assertThat(new Faker(Locale.CHINA).address().citySuffix()).matches("[\\u4e00-\\u9fa5]{1,7}(?:省|自治区)");
    }

    @Nested
    class IndonesianAddress {
        // the four provinces created in 2022 (UU 14, 15, 16 and 29 of 2022)
        private static final List<String> NEW_PROVINCES = List.of(
            "Papua Barat Daya", "Papua Pegunungan", "Papua Selatan", "Papua Tengah");

        @ParameterizedTest
        @ValueSource(strings = {"id", "id-ID"})
        void provinceListsAllThirtyEightProvinces(String languageTag) {
            BaseFaker idFaker = new BaseFaker(Locale.forLanguageTag(languageTag));
            List<String> provinces = idFaker.fakeValuesService().fetchObject("address.province", idFaker.getContext());
            assertThat(provinces).hasSize(38).doesNotHaveDuplicates().containsAll(NEW_PROVINCES);
        }
    }

    @Nested
    class VietnameseAddress {
        private static final BaseFaker EN_FAKER = new BaseFaker(Locale.ENGLISH);
        private static final List<String> ENGLISH_STREET_SUFFIXES = EN_FAKER.fakeValuesService()
            .fetchObject("address.street_suffix", EN_FAKER.getContext());

        private final BaseFaker viFaker = new BaseFaker(new Locale("vi"));

        // the 34 provincial-level units in place since the 2025 reorganization
        private static final Set<String> PROVINCES = Set.of(
            "An Giang", "Bắc Ninh", "Cà Mau", "Cao Bằng", "Cần Thơ", "Đà Nẵng", "Đắk Lắk", "Điện Biên",
            "Đồng Nai", "Đồng Tháp", "Gia Lai", "Hà Nội", "Hà Tĩnh", "Hải Phòng", "Hồ Chí Minh", "Huế",
            "Hưng Yên", "Khánh Hòa", "Lai Châu", "Lạng Sơn", "Lào Cai", "Lâm Đồng", "Nghệ An", "Ninh Bình",
            "Phú Thọ", "Quảng Ngãi", "Quảng Ninh", "Quảng Trị", "Sơn La", "Tây Ninh", "Thái Nguyên",
            "Thanh Hóa", "Tuyên Quang", "Vĩnh Long");

        @Test
        void stateListsTheCurrentProvincialUnits() {
            List<String> states = viFaker.fakeValuesService().fetchObject("address.state", viFaker.getContext());
            assertThat(states).hasSize(34).containsExactlyInAnyOrderElementsOf(PROVINCES);
        }

        @Test
        void everyProvincialUnitHasItsOwnCode() {
            List<String> codes = viFaker.fakeValuesService().fetchObject("address.state_abbr", viFaker.getContext());
            assertThat(codes).hasSameSizeAs(PROVINCES).doesNotHaveDuplicates().allMatch(code -> code.matches("[0-9]{2}"));
        }

        @Test
        void citiesAreNotProvincialUnits() {
            List<String> cities = viFaker.fakeValuesService().fetchObject("address.city_name", viFaker.getContext());
            assertThat(cities).isNotEmpty().doesNotHaveDuplicates().doesNotContainAnyElementsOf(PROVINCES);
        }

        @Test
        void cityAndStateAreVietnamese() {
            List<String> cities = viFaker.fakeValuesService().fetchObject("address.city_name", viFaker.getContext());
            assertThat(uniqueValues(() -> viFaker.address().state(), PROVINCES.size())).containsExactlyInAnyOrderElementsOf(PROVINCES);
            assertThat(uniqueValues(() -> viFaker.address().city(), cities.size())).containsExactlyInAnyOrderElementsOf(cities);
            assertThat(uniqueValues(() -> viFaker.address().cityName(), cities.size())).containsExactlyInAnyOrderElementsOf(cities);
        }

        @Test
        void streetNameHasNoEnglishSuffix() {
            assertThat(uniqueValues(() -> viFaker.address().streetName(), 20)).allSatisfy(streetName -> {
                assertThat(streetName).matches("(?:(?:Đường|Phố) )?[\\p{Lu}0-9][\\p{L}0-9 ]+");
                assertThat(streetName.split(" ")).doesNotContainAnyElementsOf(ENGLISH_STREET_SUFFIXES);
            });
        }

        @Test
        void streetAddressStartsWithAHouseNumber() {
            assertThat(uniqueValues(() -> viFaker.address().streetAddress(), 20)).allSatisfy(streetAddress ->
                assertThat(streetAddress)
                    .matches("[1-9][0-9]{0,2}(?:/[1-9][0-9]?)? (?:(?:Đường|Phố) )?[\\p{Lu}0-9][\\p{L}0-9 ]+"));
        }

        @Test
        void fullAddressEndsWithAProvincialUnit() {
            assertThat(uniqueValues(() -> viFaker.address().fullAddress(), 20)).allSatisfy(fullAddress -> {
                assertThat(fullAddress).matches("(?:(?:Phòng|Căn hộ) [1-9][0-9]{2}, )?[1-9][0-9/]* [^,]+, [^,]+");
                assertThat(fullAddress.substring(fullAddress.lastIndexOf(", ") + 2)).isIn(PROVINCES);
            });
        }

        @Test
        void secondaryAddressAndMailBoxAreVietnamese() {
            assertThat(uniqueValues(() -> viFaker.address().secondaryAddress(), 10)).allSatisfy(secondaryAddress ->
                assertThat(secondaryAddress).matches("(?:Phòng|Căn hộ) [1-9][0-9]{2}"));
            assertThat(uniqueValues(() -> viFaker.address().mailBox(), 10)).allSatisfy(mailBox ->
                assertThat(mailBox).matches("Hộp thư [1-9][0-9]{1,2}"));
        }

        private List<String> uniqueValues(Supplier<String> generator, int count) {
            return Stream.generate(viFaker.unique().of(generator)).limit(count).toList();
        }
    }

    @Nested
    class PakistaniAddress {
        // the provinces and territories since FATA merged into Khyber Pakhtunkhwa in 2018
        private static final Set<String> PROVINCES = Set.of(
            "Balochistan", "Khyber Pakhtunkhwa", "Punjab", "Sindh",
            "Islamabad Capital Territory", "Azad Jammu and Kashmir", "Gilgit-Baltistan");
        // postcode, city and address templates are picked at random, so generate several values per test
        // to make it very likely that every template is exercised
        private static final int SAMPLES = 20;

        @ParameterizedTest
        @ValueSource(strings = {"PK", "PAK"})
        void stateListsTheCurrentProvincesAndTerritories(String country) {
            BaseFaker pkFaker = new BaseFaker(new Locale("en", country));
            List<String> states = pkFaker.fakeValuesService().fetchObject("address.state", pkFaker.getContext());
            assertThat(states).hasSize(7).containsExactlyInAnyOrderElementsOf(PROVINCES);
        }

        @ParameterizedTest
        @ValueSource(strings = {"PK", "PAK"})
        void cityIsAPakistaniCity(String country) {
            BaseFaker pkFaker = new BaseFaker(new Locale("en", country));
            List<String> cities = pkFaker.fakeValuesService().fetchObject("address.city", pkFaker.getContext());
            assertThat(cities).contains("Karachi", "Lahore", "Islamabad").doesNotHaveDuplicates();
            assertThat(pkFaker.address().city()).isIn(cities);
            assertThat(pkFaker.address().cityName()).isIn(cities);
        }

        @ParameterizedTest
        @ValueSource(strings = {"PK", "PAK"})
        void stateAbbrListsTheIsoCodes(String country) {
            BaseFaker pkFaker = new BaseFaker(new Locale("en", country));
            List<String> abbrs = pkFaker.fakeValuesService().fetchObject("address.state_abbr", pkFaker.getContext());
            assertThat(abbrs).containsExactlyInAnyOrder("BA", "KP", "PB", "SD", "IS", "JK", "GB");
            assertThat(pkFaker.address().stateAbbr()).isIn(abbrs);
        }

        @ParameterizedTest
        @ValueSource(strings = {"PK", "PAK"})
        void postcodeIsFiveDigitsWithoutLeadingZero(String country) {
            BaseFaker pkFaker = new BaseFaker(new Locale("en", country));
            for (int i = 0; i < SAMPLES; i++) {
                assertThat(pkFaker.address().postcode()).matches("[1-9][0-9]{4}");
            }
        }

        @ParameterizedTest
        @ValueSource(strings = {"PK", "PAK"})
        void fullAddressEndsWithCityAndPostcode(String country) {
            BaseFaker pkFaker = new BaseFaker(new Locale("en", country));
            List<String> cities = pkFaker.fakeValuesService().fetchObject("address.city", pkFaker.getContext());
            for (int i = 0; i < SAMPLES; i++) {
                String fullAddress = pkFaker.address().fullAddress();
                String tail = fullAddress.substring(fullAddress.lastIndexOf(", ") + 2);
                assertThat(tail).matches(".+ [1-9][0-9]{4}");
                assertThat(tail.substring(0, tail.lastIndexOf(' '))).isIn(cities);
            }
        }
    }

    @Nested
    class UsPostcodesByState extends ProviderListTest<BaseFaker> {
        private static final String KEY = "address.postcode_by_state";
        private final BaseFaker usFaker = new BaseFaker(new Locale("en", "US"));

        @Override
        protected BaseFaker getFaker() {
            return usFaker;
        }

        @Override
        protected Collection<TestSpec> providerListTest() {
            // the states come from the data, so a newly added state is checked without touching this test
            Map<String, ?> postcodesByState = usFaker.fakeValuesService().fetchObject(KEY, usFaker.getContext());
            return postcodesByState.keySet().stream()
                .map(state -> TestSpec.of(() -> usFaker.address().zipCodeByState(state), KEY + "." + state, "[0-9]{5}"))
                .toList();
        }
    }
}
