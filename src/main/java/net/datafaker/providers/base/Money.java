package net.datafaker.providers.base;

import java.util.Arrays;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static java.util.Comparator.comparing;

/**
 * Support for different kind of money currencies.
 *
 * @since 1.5.0
 */
public class Money extends AbstractProvider<BaseProviders> {

    private static final List<Currency> AVAILABLE_CURRENCIES = loadAvailableCurrencies();

    // The currency of every ISO 3166 country. This leaves out obsolete currencies (DEM, FRF, ITL, etc.),
    // fund codes (CLF, MXV, etc.), precious metals (XAU, XAG, XPT, XPD), accounting units
    // (XDR, XFO, XFU, etc.) and the testing and no-currency codes (XTS, XXX). Several countries share
    // a currency (EUR, USD), so keep one of each.
    // Sort them to make seeded Fakers reproducible.
    private static List<Currency> loadAvailableCurrencies() {
        return Arrays.stream(Locale.getISOCountries())
            .map(country -> Currency.getInstance(new Locale("", country)))
            .filter(Objects::nonNull) // a few territories have no currency
            .distinct()
            .sorted(comparing(Currency::getCurrencyCode))
            .toList();
    }

    public Money(BaseProviders faker) {
        super(faker);
    }

    /**
     * Returns a random currency name localized to the faker's locale.
     *
     * @see Currency#getDisplayName(Locale)
     * @return a localized currency name.
     */
    public String currency() {
        return getRandomCurrency().getDisplayName(faker.getContext().getLocale());
    }

    /**
     * Returns a random ISO 4217 currency code (ex. EUR, USD)
     *
     * @see Currency#getCurrencyCode()
     * @return an ISO 4217 currency code
     */
    public String currencyCode() {
        return getRandomCurrency().getCurrencyCode();
    }

    /**
     * Returns the 3-digit ISO 4217 numeric code of a random currency.
     *
     * @see Currency#getNumericCodeAsString()
     * @return an ISO 4217 currency numeric code
     * @since 2.2.0
     */
    public String currencyNumericCode() {
        return getRandomCurrency().getNumericCodeAsString();
    }

    /**
     * Returns a random currency symbol localized to the faker's locale.
     *
     * @see Currency#getSymbol(Locale)
     * @return a localized ISO 4217 currency symbol
     * @since 2.2.0
     */
    public String currencySymbol() {
        return getRandomCurrency().getSymbol(faker.getContext().getLocale());
    }

    // for tests
    static List<Currency> availableCurrencies() {
        return AVAILABLE_CURRENCIES;
    }

    private Currency getRandomCurrency() {
        return faker.selection().oneOf(AVAILABLE_CURRENCIES);
    }
}
