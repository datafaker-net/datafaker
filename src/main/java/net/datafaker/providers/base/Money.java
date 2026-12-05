package net.datafaker.providers.base;

import java.util.Currency;
import java.util.List;
import java.util.Locale;

/**
 * Support for different kind of money currencies.
 *
 * @since 1.5.0
 */
public class Money extends AbstractProvider<BaseProviders> {

    private final List<Currency> availableCurrencies;

    public Money(BaseProviders faker) {
        super(faker);
        this.availableCurrencies = List.copyOf(Currency.getAvailableCurrencies());
    }

    /**
     * This method returns a currency value in a more descriptive manner like "United States dollar", etc.
     *
     * @see Currency#getDisplayName(Locale)
     * @return detailed currency value.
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
     * @see Currency#getSymbol(Locale)
     * @return an ISO 4217 currency symbol
     * @since 2.2.0
     */
    public String currencySymbol() {
        return getRandomCurrency().getSymbol(faker.getContext().getLocale());
    }

    private Currency getRandomCurrency() {
        int randomIndex = faker.random().nextInt(availableCurrencies.size());
        return availableCurrencies.get(randomIndex);
    }

}
