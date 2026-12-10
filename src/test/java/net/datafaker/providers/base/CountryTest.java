package net.datafaker.providers.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

class CountryTest extends BaseFakerTest {

    private static final List<String> ISO2_UPPER = List.of(Locale.getISOCountries());
    private static final List<String> ISO2_LOWER = ISO2_UPPER.stream().map(code -> code.toLowerCase(Locale.ROOT)).toList();
    private static final List<String> ISO3_UPPER = new ArrayList<>(Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA3));
    private static final List<String> ISO3_LOWER = ISO3_UPPER.stream().map(code -> code.toLowerCase(Locale.ROOT)).toList();

    private final Country country = faker.country();

    @RepeatedTest(10)
    void testFlag() {
        assertThat(country.flag()).matches("^https://flagcdn\\.com/w580/[a-z]{2}+\\.png$");
    }

    @ParameterizedTest
    @ValueSource(strings = {"w580", "w320", "h80", "32x24"})
    void testFlagWithSizeProducesValidUrl(String size) {
        assertThatNoException().isThrownBy(() -> new URL(country.flag(size, Country.ImageFormat.PNG)));
    }

    @ParameterizedTest
    @EnumSource(Country.ImageFormat.class)
    void testFlagWithFormatProducesValidUrl(Country.ImageFormat format) {
        assertThatNoException().isThrownBy(() -> new URL(country.flag("w320", format)));
    }

    @Test
    void testCurrency() {
        assertThat(faker.country().currency()).isNotEmpty();
    }

    @Test
    void testCurrencyCode() {
        assertThat(faker.country().currencyCode()).isNotEmpty();
    }

    @Override
    protected Collection<TestSpec> providerListTest() {
        return List.of(TestSpec.of(country::capital, "country.capital", "([\\p{L}0-9+,. '-])+"));
    }

    @RepeatedTest(10)
    void testCountryCode2() {
        assertThat(country.countryCode2()).isIn(ISO2_LOWER);
        assertThat(country.countryCode2(false)).isIn(ISO2_UPPER);
    }

    @RepeatedTest(10)
    void testCountryCode3() {
        assertThat(country.countryCode3()).isIn(ISO3_LOWER);
        assertThat(country.countryCode3(false)).isIn(ISO3_UPPER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh-CN", "ja"})
    void testNameIsLocalizedJdkDisplayName(String languageTag) {
        Locale locale = Locale.forLanguageTag(languageTag);
        List<String> expected = displayNames(locale);
        BaseFaker localizedFaker = new BaseFaker(locale);
        for (int i = 0; i < 100; i++) {
            assertThat(localizedFaker.country().name()).isIn(expected);
            assertThat(country.name(locale)).isIn(expected);
        }
    }

    private static List<String> displayNames(Locale locale) {
        return Arrays.stream(Locale.getISOCountries())
            .map(code -> new Locale("", code).getDisplayCountry(locale))
            .toList();
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 澳大利亚, 堪培拉",
        "zh-TW, 澳洲, 坎培拉"
    })
    void chineseCountry(String locale, String expectedName, String expectedCapital) {
        BaseFaker chineseFaker = new BaseFaker(Locale.forLanguageTag(locale));
        Country chineseCountry = chineseFaker.country();
        testProviderList(TestSpec.of(chineseCountry::name, "country.name", "\\p{IsHan}+"), chineseFaker);
        testProviderList(TestSpec.of(chineseCountry::capital, "country.capital", "\\p{IsHan}+"), chineseFaker);
        testProviderList(TestSpec.of(chineseCountry::countryCode2, "country.code2", "[a-z]{2}"), chineseFaker);
        testProviderList(TestSpec.of(chineseCountry::countryCode3, "country.code3", "[a-z]{3}"), chineseFaker);
        assertThat(getBaseList(chineseFaker, "country.name")).contains(expectedName);
        assertThat(getBaseList(chineseFaker, "country.capital")).contains(expectedCapital);
    }
}
