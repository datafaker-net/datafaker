package net.datafaker.providers.base;

import fr.marcwrobel.jbanking.bic.Bic;
import fr.marcwrobel.jbanking.checkdigit.IbanCheckDigit;
import fr.marcwrobel.jbanking.iban.BbanStructure;
import fr.marcwrobel.jbanking.iban.Iban;
import net.datafaker.providers.base.Finance.CreditCardType;
import org.apache.commons.validator.routines.CreditCardValidator;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static java.util.Objects.requireNonNullElse;
import static org.assertj.core.api.Assertions.assertThat;

class FinanceTest {

    private static final Set<String> JBANKING_SUPPORTED_COUNTRY_CODES = Arrays.stream(BbanStructure.values())
        .map(Enum::name)
        .collect(Collectors.toUnmodifiableSet());
    private static final CreditCardValidator CREDIT_CARD_VALIDATOR = CreditCardValidator.genericCreditCardValidator();

    private final BaseFaker faker = new BaseFaker();
    private final Finance finance = faker.finance();

    @RepeatedTest(100)
    void creditCard() {
        assertThatCreditCardIsValid(finance.creditCard().replace("-", ""), null, CREDIT_CARD_VALIDATOR);
    }

    @RepeatedTest(100)
    void bic() {
        String bic = finance.bic();
        assertThat(Bic.isValid(bic)).as("BIC '%s' should be valid", bic).isTrue();
    }

    @RepeatedTest(100)
    void iban() {
        String iban = finance.iban();
        assertIbanIsValid(iban, iban.substring(0, 2));
        assertThat(Finance.ibanSupportedCountries()).contains(iban.substring(0, 2));
    }

    @Test
    void ibanWithCountryCode() {
        String ibanDe = finance.iban("DE");
        assertIbanIsValid(ibanDe, "DE");
        assertThat(ibanDe).matches("DE\\d{20}");
    }

    @Test
    void ibanCountryCodes() {
        assertThat(Finance.ibanSupportedCountries()).isNotEmpty().hasSizeGreaterThan(100);
    }

    @Test
    void ibanWithAllCountryCodes() {
        Set<String> ibanCountryCodes = Finance.ibanSupportedCountries();
        for (var givenCountryCode : ibanCountryCodes) {
            final String iban = finance.iban(givenCountryCode).toUpperCase(faker.getContext().getLocale());
            assertIbanIsValid(iban, givenCountryCode);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"BE", "ES", "ME", "NO"})
    void ibanHasValidNationalCheckDigits(String countryCode) {
        for (int i = 0; i < 100; i++) {
            String iban = finance.iban(countryCode);
            assertIbanIsValid(iban, countryCode);
            assertThat(hasValidNationalCheckDigits(iban))
                .as("IBAN '%s' should have valid national check digits", iban)
                .isTrue();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"BE68539007547034", "ES9121000418450200051332", "ME25505000012345678951", "NO9386011117947"})
    void nationalCheckDigitsOfIbanRegistryExamples(String iban) {
        assertThat(hasValidNationalCheckDigits(iban)).isTrue();
    }

    /**
     * The check digits inside the BBAN, like python-stdnum checks them (be.iban, es.ccc, me.iban, no.kontonr).
     */
    private static boolean hasValidNationalCheckDigits(String iban) {
        String bban = iban.substring(4);
        return switch (iban.substring(0, 2)) {
            case "BE" -> {
                long check = Long.parseLong(bban.substring(0, 10)) % 97;
                yield Long.parseLong(bban.substring(10)) == (check == 0 ? 97 : check);
            }
            case "ES" -> bban.substring(8, 10).equals(
                spanishCheckDigit("00" + bban.substring(0, 8)) + spanishCheckDigit(bban.substring(10)));
            case "ME" -> new BigInteger(bban).mod(BigInteger.valueOf(97)).intValue() == 1;
            case "NO" -> {
                int[] weights = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2, 1};
                int sum = 0;
                for (int i = 0; i < weights.length; i++) {
                    sum += weights[i] * (bban.charAt(i) - '0');
                }
                yield sum % 11 == 0;
            }
            default -> throw new IllegalArgumentException(iban);
        };
    }

    private static String spanishCheckDigit(String tenDigits) {
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            sum += (tenDigits.charAt(i) - '0') << i; // weights 2^i
        }
        int check = sum % 11;
        return String.valueOf(check < 2 ? check : 11 - check);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @EnumSource(CreditCardType.class)
    void creditCardWithType(CreditCardType type) {
        String cc = finance.creditCard(type).replace("-", "");
        assertThatCreditCardIsValid(cc, type, CREDIT_CARD_VALIDATOR);
    }

    @Test
    void costaRicaIbanMustBeValid() {
        final String givenCountryCode = "CR";
        final BaseFaker faker = new BaseFaker();
        final String ibanFaker = finance.iban(givenCountryCode).toUpperCase(faker.getContext().getLocale());
        assertIbanIsValid(ibanFaker, givenCountryCode);
    }

    private static void assertIbanIsValid(String iban, String expectedCountryCode) {
        assertThat(iban).startsWith(expectedCountryCode);
        assertThat(IbanCheckDigit.INSTANCE.validate(iban))
            .as("IBAN '%s' should have valid check digits", iban)
            .isTrue();

        if (JBANKING_SUPPORTED_COUNTRY_CODES.contains(expectedCountryCode)) {
            assertThat(Iban.isValid(iban)).as("IBAN '%s' should be valid", iban).isTrue();
            assertThat(new Iban(iban).getCountryCode()).isEqualTo(expectedCountryCode);
        }
    }

    @RepeatedTest(100)
    void visaCard() {
        String creditCard = finance.creditCard(CreditCardType.VISA).replace("-", "");
        assertThat(creditCard).startsWith("4").hasSize(16);
        assertThatCreditCardIsValid(creditCard, CreditCardType.VISA, CREDIT_CARD_VALIDATOR);
    }

    @RepeatedTest(100)
    void discoverCard() {
        String creditCard = finance.creditCard(CreditCardType.DISCOVER).replace("-", "");
        assertThat(creditCard).startsWith("6").hasSize(16);
        assertThatCreditCardIsValid(creditCard, CreditCardType.DISCOVER, CREDIT_CARD_VALIDATOR);
    }

    @RepeatedTest(100)
    void unionpayCard() {
        List<String> startingDigits = List.of("62", "64", "65", "81");
        String creditCard = finance.creditCard(CreditCardType.UNIONPAY).replace("-", "");
        assertThatCreditCardIsValid(creditCard, CreditCardType.UNIONPAY, CreditCardValidator.genericCreditCardValidator(16));
        assertThat(startingDigits)
            .as("UnionPay card '%s' should start with one of %s", creditCard, startingDigits)
            .anyMatch(prefix -> creditCard.startsWith(prefix));
    }

    @RepeatedTest(100)
    void usRoutingNumber() {
        String rtn = finance.usRoutingNumber();
        assertThat(rtn).matches("\\d{9}");
        int check = 0;
        for (int index = 0; index < 3; index++) {
            final int pos = index * 3;
            check += Character.getNumericValue(rtn.charAt(pos)) * 3;
            check += Character.getNumericValue(rtn.charAt(pos + 1)) * 7;
            check += Character.getNumericValue(rtn.charAt(pos + 2));
        }
        assertThat(check % 10).isZero();
    }

    /**
     * Asserts that the given credit card number is valid according to the specified validator.
     *
     * @param creditCard the card number to validate
     * @param type the expected card type, or {@code null} if unspecified
     * @param creditCardValidator the validator instance used for verification
     */
    private void assertThatCreditCardIsValid(String creditCard, @Nullable CreditCardType type, CreditCardValidator creditCardValidator) {
        assertThat(creditCard)
            .satisfies(cc -> {
                assertThat(creditCardValidator.isValid(cc))
                    .as("Credit card %s (%s) should be valid according to %s",
                        cc, requireNonNullElse(type, "unspecified"), creditCardValidator.getClass().getName())
                    .isTrue();
            });
    }

}
