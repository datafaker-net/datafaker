package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.assertj.core.api.Condition;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static net.datafaker.providers.base.Text.DEFAULT_SPECIAL;
import static net.datafaker.providers.base.Text.DIGITS;
import static net.datafaker.providers.base.Text.EN_LOWERCASE;
import static net.datafaker.providers.base.Text.EN_UPPERCASE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.withinPercentage;

class TextTest {
    private static final Pattern characterPattern = Pattern.compile("[A-Z]");
    private final Faker faker = new Faker();

    @Test
    void textShouldContain3RULowerCaseAnd5CustomSpecialSymbols() {
        final String ruLowerCase = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
        final String customSpecialSymbols = "!@#$%^&*;'][{}";
        final int ruCnt = 3;
        final int specSmbCnt = 5;
        final Text.TextRuleConfig config = Text.TextSymbolsBuilder.builder()
            .len(faker.number().numberBetween(ruCnt + specSmbCnt, Math.max(ruCnt + specSmbCnt, 10)))
            .with(ruLowerCase, ruCnt)
            .with(customSpecialSymbols, specSmbCnt).build();

        for (int i = 0; i < 10; i++) {
            final String text = faker.text().text(config);
            assertThat(text).matches(s -> {
                int j = 0;
                int curRuCnt = 0;
                while (j < s.length() && curRuCnt < ruCnt) {
                    if (ruLowerCase.indexOf(s.charAt(j++)) >= 0) curRuCnt++;
                }
                return curRuCnt >= ruCnt;
            }).matches(s -> {
                int j = 0;
                int curSpecSmbCnt = 0;
                while (j < s.length() && curSpecSmbCnt < specSmbCnt) {
                    if (customSpecialSymbols.indexOf(s.charAt(j++)) >= 0) curSpecSmbCnt++;
                }
                return curSpecSmbCnt >= specSmbCnt;
            });
        }
    }

    @Test
    void exceptionIfLengthIsShorterThanNumberOfRequiredSymbols() {
        assertThatThrownBy(() ->
            faker.text().text(Text.TextSymbolsBuilder.builder()
                .len(1)
                .with(EN_LOWERCASE, 1)
                .with(EN_UPPERCASE, 1)
                .with(DIGITS, 1)
                .throwIfLengthSmall(true)
                .build()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Min length (1) should be not smaller than number of required characters (3)");
    }

    @Test
    void everyTextShouldContainLowerCaseUpperCaseAndDigit() {
        int count = 0;
        final Text.TextRuleConfig config = Text.TextSymbolsBuilder.builder()
            .len(faker.number().numberBetween(6, 10))
            .with(EN_LOWERCASE, 1)
            .with(EN_UPPERCASE, 1)
            .with(DIGITS, 1).build();
        while (count++ < 1000) {
            String text = faker.text().text(config);
            assertThat(text).is(new Condition<>(pw -> {
                    for (int i = 0; i < pw.length(); i++) {
                        if (Character.isLowerCase(pw.charAt(i))) {
                            return true;
                        }
                    }
                    return false;
                }, "contains lower case"))
                .is(new Condition<>(pw -> {
                    for (int i = 0; i < pw.length(); i++) {
                        if (Character.isUpperCase(pw.charAt(i))) {
                            return true;
                        }
                    }
                    return false;
                }, "contains upper case"))
                .is(new Condition<>(pw -> {
                    for (int i = 0; i < pw.length(); i++) {
                        if (Character.isDigit(pw.charAt(i))) {
                            return true;
                        }
                    }
                    return false;
                }, "contains upper case"));
        }
    }

    @RepeatedTest(10)
    void testCharacter() {
        Character character = faker.text().character();
        assertThat(character.toString()).matches(characterPattern);
    }

    @RepeatedTest(10)
    void testUppercaseCharacter() {
        Character character = faker.text().uppercaseCharacter();
        assertThat(character).isUpperCase();
    }

    @RepeatedTest(10)
    void testLowercaseCharacter() {
        Character character = faker.text().lowercaseCharacter();
        assertThat(character).isLowerCase();
    }

    @Test
    void testFixedLengthText() {
        for (int i = 0; i < 10; i++) {
            String text = faker.text().text(i);
            assertThat(text).hasSize(i).matches("[a-z]*");
        }
    }

    @RepeatedTest(10)
    void testDefaultLengthText() {
        String text = faker.text().text();
        assertThat(text).hasSizeBetween(20, 80).matches("[a-z]{20,80}");
    }

    @RepeatedTest(10)
    void upTo64LowerCase() {
        assertThat(faker.text().text(1, 64, false, false, false)).matches("[a-z]{1,64}");
        assertThat(faker.text().text(2, 64, false, false, false)).matches("[a-z]{2,64}");
        assertThat(faker.text().text(64, 64, false, false, false)).matches("[a-z]{64}");
    }

    @Test
    void zeroLength() {
        assertThat(faker.text().text(0, 0, false, false, false)).isEqualTo("");
    }

    @Test
    void oneLowerCase() {
        assertThat(faker.text().text(1, 1, false, false, false)).matches("[a-z]");
        assertThat(faker.text().text(0, 1, false, false, false)).matches("[a-z]?");
    }

    @RepeatedTest(10)
    void oneWithUpperCase() {
        assertThat(faker.text().text(1, 1, true, false, false)).matches("[A-Z]");
    }

    @RepeatedTest(10)
    void oneWithDigit() {
        assertThat(faker.text().text(1, 1, false, false, true)).matches("[0-9]");
    }

    @RepeatedTest(10)
    void oneWithSpecialSymbol() {
        assertThat(faker.text().text(1, 1, false, true, false)).matches("[" + DEFAULT_SPECIAL + "]");
    }

    @RepeatedTest(10)
    void twoWithUpperCaseAndDigit() {
        assertThat(faker.text().text(2, 2, true, false, true)).matches("[A-Z0-9]{2}");
    }

    @RepeatedTest(10)
    void twoWithLowerAndUpperCaseAndDigit() {
        assertThat(faker.text().text(2, 2, true, false, true)).matches("[a-zA-Z0-9]{2}");
        assertThat(faker.text().text(3, 3, true, true, true)).matches("[a-zA-Z0-9" + DEFAULT_SPECIAL + "]{3}");
    }

    @Test
    void minLengthCannotBeGreaterThanMaxLength() {
        assertThatThrownBy(() -> faker.text().text(22, 21, false, false, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Min length (22) should not be greater than max length (21)");

        assertThatThrownBy(() -> faker.text().text(3, 2, true, true, true))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Min length (3) should not be greater than max length (2)");
    }

    @Test
    void isNotEnoughLengthToContainAllRequiredSymbols() {
        assertThatThrownBy(() -> faker.text().text(0, 0, true, false, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Minimum number of required characters (1) should not be greater than max length (0)");
        assertThatThrownBy(() -> faker.text().text(1, 2, true, true, true))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Minimum number of required characters (3) should not be greater than max length (2)");
        assertThatThrownBy(() -> faker.text().text(1, 3, true, true, true, true))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Minimum number of required characters (4) should not be greater than max length (3)");
    }

    @RepeatedTest(10)
    void minimumLengthIsNotEnoughToContainAllRequiredSymbols() {
        assertThat(faker.text().text(1, 4, true, false, true)).matches("[a-zA-Z0-9]{2,4}");
    }

    @Test
    void generatesDifferentLengthsConcurrentlyWithTheSameRules() {
        Text text = faker.text();
        IntStream.range(4, 68).parallel().forEach(length ->
            assertThat(text.text(length, length, true, true, true, true))
                .hasSize(length)
                .containsPattern("[a-z]")
                .containsPattern("[A-Z]")
                .containsPattern("[0-9]")
                .containsPattern("[" + DEFAULT_SPECIAL + "]"));
    }

    @RepeatedTest(10)
    void includesGrantsAtLeastOneCharacterFromGroup() {
        assertThat(faker.text().text(1, 6, true, true, true, true))
            .matches("^(?=.*[a-z]).+$")
            .matches("^(?=.*[A-Z]).+$")
            .matches("^(?=.*[0-9]).+$")
            .matches("^(?=.*[" + DEFAULT_SPECIAL + "]).+$")
            .hasSizeBetween(4, 6);
    }

    @Test
    void charactersAreUniform() {
        String text = new Faker(new Random(42)).text().text(Text.TextSymbolsBuilder.builder()
            .len(1_000_000)
            .with(EN_LOWERCASE)
            .with(DIGITS)
            .build());

        assertUniform(text.chars().mapToObj(c -> (char) c), EN_LOWERCASE.length() + DIGITS.length(), 3);
    }

    @Test
    void requiredCharactersAreUniform() {
        Faker seeded = new Faker(new Random(42));
        // length 1 with 1 required digit: the only character is always picked as a required one
        Text.TextRuleConfig config = Text.TextSymbolsBuilder.builder()
            .len(1)
            .with(DIGITS, 1)
            .build();

        Stream<Character> chars = IntStream.range(0, 1_000_000).mapToObj(i -> seeded.text().text(config).charAt(0));
        assertUniform(chars, DIGITS.length(), 1);
    }

    @Test
    void textFromMoreThan65536Symbols() {
        String text = faker.text().text(Text.TextSymbolsBuilder.builder()
            .len(10)
            .with("ab".repeat(40_000))
            .build());

        assertThat(text).matches("[ab]{10}");
    }

    @Test
    void textWithoutSymbols() {
        Text.TextRuleConfig empty = Text.TextSymbolsBuilder.builder().len(5).build();

        assertThatThrownBy(() -> faker.text().text(empty))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("No symbols to generate text of length (5)");
        assertThat(faker.text().text(Text.TextSymbolsBuilder.builder().len(0).build())).isEmpty();
    }

    @Test
    void emptyRequiredSymbols() {
        assertThatThrownBy(() -> Text.TextSymbolsBuilder.builder().len(5).with(EN_LOWERCASE).with("", 2).build())
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("No symbols to pick required characters (2) from");
    }

    private static void assertUniform(Stream<Character> chars, int symbols, double percentage) {
        Map<Character, Long> counts = chars.collect(Collectors.groupingBy(c -> c, Collectors.counting()));
        double expected = (double) counts.values().stream().mapToLong(Long::longValue).sum() / symbols;

        assertThat(counts).hasSize(symbols);
        assertThat(counts.values()).allSatisfy(count ->
            assertThat(count.doubleValue()).isCloseTo(expected, withinPercentage(percentage)));
    }
}
