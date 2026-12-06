package net.datafaker.service;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.Locality;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.Locale.ENGLISH;
import static org.assertj.core.api.Assertions.assertThat;

class FakerContextTest {
    private final RandomService random = new RandomService();

    @Test
    void localeChain() {
        assertThat(chain(ENGLISH)).containsExactly(ENGLISH);
        assertThat(chain(new Locale("et", "EE"))).containsExactly(new Locale("et", "EE"), new Locale("et"), new Locale("", "EE"), ENGLISH);
        assertThat(chain(new Locale("hu_HU"))).containsExactly(new Locale("hu", "HU"), new Locale("hu"), new Locale("", "HU"), ENGLISH);
    }

    @Test
    void setLocaleProvidesTheFallbackChainForANewLocale() {
        FakerContext context = new FakerContext(ENGLISH, random);
        Locale locale = new Locale("qaa", "XA");
        context.setLocale(locale);

        assertThat(context.getLocaleChain()).isEqualTo(context.localeChain(locale));
    }

    @Test
    void setLocaleNormalizesTheLocaleLikeTheConstructor() {
        FakerContext context = new FakerContext(ENGLISH, random);
        context.setLocale(new Locale("pt_br"));

        assertThat(context.getLocale()).isEqualTo(new Locale("pt", "BR"));
        assertThat(context.getLocale()).isEqualTo(new FakerContext(new Locale("pt_br"), random).getLocale());
        assertThat(context.getLocaleChain()).containsExactlyElementsOf(context.localeChain(new Locale("pt", "BR")));
    }

    @Test
    void setLocaleKeepsScriptAndVariant() {
        FakerContext context = new FakerContext(ENGLISH, random);

        context.setLocale(Locale.forLanguageTag("zh-Hant"));
        assertThat(context.getLocale()).isEqualTo(Locale.forLanguageTag("zh-Hant"));
        assertThat(context.getLocaleChain()).containsExactlyElementsOf(context.localeChain(Locale.forLanguageTag("zh-Hant")));

        context.setLocale(new Locale("en", "US", "POSIX"));
        assertThat(context.getLocale()).isEqualTo(new Locale("en", "US", "POSIX"));

        // An ill-formed variant is dropped as before
        context.setLocale(new Locale("en", "US", "Traditional_WIN"));
        assertThat(context.getLocale()).isEqualTo(new Locale("en", "US"));
    }

    @ParameterizedTest
    @MethodSource("supportedLanguagesAndCountries")
    void appendsDefaultCountryForGivenLanguage(String language, String country) {
        assertThat(chain(new Locale(language))).containsExactly(
            new Locale(language),
            new Locale("", country),
            ENGLISH
        );
    }

    private static Stream<Arguments> supportedLanguagesAndCountries() {
        return new Locality(new BaseFaker()).allSupportedLocales().stream()
            .filter(lang -> lang.length() == 2)
            .filter(lang -> !"en".equals(lang))
            .map(lang -> Arguments.of(lang, languageCountry().getOrDefault(lang, lang)));
    }

    private static Map<String, String> languageCountry() {
        return Map.ofEntries(
            Map.entry("be", "BY"),
            Map.entry("cs", "CZ"),
            Map.entry("da", "DK"),
            Map.entry("el", "GR"),
            Map.entry("et", "EE"),
            Map.entry("he", "IL"),
            Map.entry("hy", "AM"),
            Map.entry("ja", "JP"),
            Map.entry("ka", "GE"),
            Map.entry("ko", "KR"),
            Map.entry("nb", "NO"),
            Map.entry("sq", "AL"),
            Map.entry("sv", "SE"),
            Map.entry("ta", "IN"),
            Map.entry("uk", "UA"),
            Map.entry("vi", "VN"),
            Map.entry("zh", "CN")
        );
    }

    private List<Locale> chain(Locale locale) {
        return new FakerContext(locale, random).getLocaleChain().stream()
            .map(singletonLocale -> singletonLocale.getLocale())
            .toList();
    }
}
