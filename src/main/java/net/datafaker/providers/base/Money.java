package net.datafaker.providers.base;

import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.Locale;

/**
 * Support for different kind of money currencies.
 *
 * @since 1.5.0
 */
public class Money extends AbstractProvider<BaseProviders> {

    // Currency.getAvailableCurrencies() returns a HashSet whose iteration order depends on identity hash codes,
    // so it differs between JVM runs. Sort it to make seeded Fakers reproducible.
    private static final List<Currency> AVAILABLE_CURRENCIES = Currency.getAvailableCurrencies().stream()
        .filter(currency -> currency.getNumericCode() > 0)
        .sorted(Comparator.comparing(Currency::getCurrencyCode))
        .toList();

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

    private Currency getRandomCurrency() {
        int randomIndex = faker.random().nextInt(AVAILABLE_CURRENCIES.size());
        return AVAILABLE_CURRENCIES.get(randomIndex);
    }

}
