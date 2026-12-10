package net.datafaker.providers.base;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Provides methods for generating country-related data such as names, codes, capitals, and flags.
 * <p>
 * Country display names and ISO 3166 codes are derived from JDK {@link Locale} data, while capitals
 * are resolved from {@code country.yml}.
 * <p>
 * Flag images are served by <a href="https://flagcdn.com">flagcdn.com</a>
 * (see <a href="https://flagpedia.net/download/api">Flagpedia API</a>).
 *
 * @since 0.8.0
 */
public class Country extends AbstractProvider<BaseProviders> {

    private static final String FLAG_BASE_URL = "https://flagcdn.com/";
    private static final List<Locale> COUNTRY_ENTRIES = Arrays.stream(Locale.getISOCountries())
        .map(code -> new Locale.Builder().setRegion(code).build())
        .sorted(Comparator.comparing(Locale::getCountry))
        .toList();
    private static final List<String> CODE3_OF_COUNTRIES = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA3).stream()
        .sorted(Comparator.naturalOrder())
        .toList();

    protected Country(BaseProviders faker) {
        super(faker);
    }

    /**
     * Generates a <em>PNG</em> flag URL for a random country at size ({@code w580}).
     *
     * @return a flag image URL string
     */
    public String flag() {
        return flag("w580", ImageFormat.PNG);
    }

    /**
     * Generates a flag URL for a random country.
     * <p>
     * For {@link ImageFormat#SVG} the {@code size} argument is ignored.<br>
     * See the <a href="https://flagpedia.net/download/api">Flagpedia API</a> for valid size strings.
     *
     * @param size   a {@code flagcdn.com} size string, e.g. {@code "w320"}, {@code "h80"}, {@code "32x24"}
     * @param format the desired image format
     * @return a flag image URL string
     */
    public String flag(String size, ImageFormat format) {
        String url = FLAG_BASE_URL;
        if (ImageFormat.SVG != format) {
            url += size + '/';
        }
        return url + countryCode2() + '.' + format.getExtension();
    }

    /**
     * Returns a random two-letter ISO 3166-1 alpha-2 country code in <strong>lowercase</strong>.
     *
     * @return a 2-letter lowercase country code
     */
    public String countryCode2() {
        return countryCode2(true);
    }

    /**
     * Returns a random two-letter ISO 3166-1 alpha-2 country code.
     *
     * @param toLowerCase in lowercase if {@code true}, or uppercase otherwise
     * @return a 2-letter country code
     */
    public String countryCode2(boolean toLowerCase) {
        String result = faker.selection().oneOf(COUNTRY_ENTRIES).getCountry();
        if (toLowerCase) {
            return result.toLowerCase(Locale.ROOT);
        }
        return result;
    }

    /**
     * Returns a random three-letter ISO 3166-1 alpha-3 country code in <strong>lowercase</strong>.
     *
     * @return a 3-letter lowercase country code
     */
    public String countryCode3() {
        return countryCode3(true);
    }

    /**
     * Returns a random three-letter ISO 3166-1 alpha-3 country code.
     *
     * @param toLowerCase in lowercase if {@code true}, or uppercase otherwise
     * @return a 3-letter country code
     */
    public String countryCode3(boolean toLowerCase) {
        String result = faker.selection().oneOf(CODE3_OF_COUNTRIES);
        if (toLowerCase) {
            return result.toLowerCase(Locale.ROOT);
        }
        return result;
    }

    /**
     * Returns a random capital city.
     *
     * @return a capital city name
     */
    public String capital() {
        return resolve("country.capital");
    }

    /**
     * Returns a random currency name localized to the faker's locale,
     * without any relation to a specific country.
     *
     * @see Money#currency()
     * @return a localized currency name
     */
    public String currency() {
        return faker.money().currency();
    }

    /**
     * @see Money#currencyCode()
     * @return an ISO 4217 currency code
     */
    public String currencyCode() {
        return faker.money().currencyCode();
    }

    /**
     * Returns a random country name localized in the faker's locale,
     * falling back to English when the locale has no name for the country.
     *
     * @return a localized country name
     */
    public String name() {
        return name(faker.getContext().getLocale());
    }

    /**
     * Returns a random country name localized for the given {@link Locale},
     * falling back to English when it has no name for the country.
     *
     * @param locale the locale to display the country name in
     * @return a localized country name
     */
    public String name(Locale locale) {
        return displayCountry(faker.selection().oneOf(COUNTRY_ENTRIES), locale);
    }

    static String displayCountry(Locale country, Locale locale) {
        String name = country.getDisplayCountry(locale);
        // Without a name for the country, the JDK returns its code
        return name.equalsIgnoreCase(country.getCountry()) ? country.getDisplayCountry(Locale.ENGLISH) : name;
    }

    /**
     * Image format for flag URLs.
     */
    public enum ImageFormat {
        JPG,
        PNG,
        SVG,
        WEBP;

        private final String extension;

        ImageFormat() {
            this.extension = name().toLowerCase(Locale.ROOT);
        }

        public String getExtension() {
            return extension;
        }
    }

}
