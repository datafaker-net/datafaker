package net.datafaker.providers.base;

import net.datafaker.service.RandomService;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Generates random text in a flexible way.
 *
 * @since 1.7.0
 */
public class Text extends AbstractProvider<BaseProviders> {

    // indexed by flags: 1 uppercase, 2 special, 4 digit, 8 lowercase
    private static final TextRuleConfig[] STANDARD_CONFIGS = new TextRuleConfig[16];

    static {
        for (int i = 0; i < STANDARD_CONFIGS.length; i++) {
            STANDARD_CONFIGS[i] = standardConfig((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0);
        }
    }

    public Character character() {
        // text(1, 1, true) always returned an uppercase letter
        return EN_UPPERCASE.charAt(faker.random().nextInt(EN_UPPERCASE.length()));
    }

    public Character uppercaseCharacter() {
        return text(1, 1).toUpperCase(faker.getContext().getLocale()).charAt(0);
    }

    public Character lowercaseCharacter() {
        return EN_LOWERCASE.charAt(faker.random().nextInt(EN_LOWERCASE.length()));
    }

    /**
     * @return A lowercase string of 20 to 80 characters long.
     */
    public String text() {
        return text(false);
    }

    /**
     * @param includeDigit if digits should be included
     * @return A lowercase string of 20 to 80 characters long.
     */
    public String text(boolean includeDigit) {
        return text(20, 80, false, false, includeDigit);
    }

    /**
     * @param length The length of the string to return
     * @return A lowercase string of exact length
     */
    public String text(int length) {
        return text(length, length, false);
    }

    /**
     * @param minimumLength The minimum length (inclusive)
     * @param maximumLength The maximum length (inclusive)
     * @return A lowercase string between minimum and maximum length (inclusive)
     */
    public String text(int minimumLength, int maximumLength) {
        return text(minimumLength, maximumLength, false);
    }

    public String text(int minimumLength, int maximumLength, boolean includeUppercase) {
        return text(minimumLength, maximumLength, includeUppercase, false);
    }

    public String text(int minimumLength, int maximumLength, boolean includeUppercase, boolean includeSpecial) {
        return text(minimumLength, maximumLength, includeUppercase, includeSpecial, false);
    }

    /**
     * Uses {@link #text(int, int, boolean, boolean, boolean, boolean)} with {@code includeLowercase} set to {@code false}.
     *
     * @param minimumLength the minimum length (inclusive)
     * @param maximumLength the maximum length (inclusive)
     * @param includeUppercase whether to require an uppercase letter
     * @param includeSpecial whether to require a special symbol
     * @param includeDigit whether to require a digit
     * @return random text within the given length range
     * @throws IllegalArgumentException if {@code minimumLength > maximumLength}
     * @throws IllegalArgumentException if {@code maximumLength} is too short for the required characters
     */
    public String text(int minimumLength, int maximumLength, boolean includeUppercase, boolean includeSpecial, boolean includeDigit) {
        return text(minimumLength, maximumLength, includeUppercase, includeSpecial, includeDigit, false);
    }

    /**
     * Generates random text within the given length range. Lowercase letters are always eligible.
     * Each flag set to {@code true} requires at least one character from its group.
     * For example, {@code text(5, 15, true, false, true, true)} requires an uppercase letter, a digit, and a lowercase letter.
     *
     * @param minimumLength the minimum length (inclusive)
     * @param maximumLength the maximum length (inclusive)
     * @param includeUppercase whether to require an uppercase letter
     * @param includeSpecial whether to require a special symbol
     * @param includeDigit whether to require a digit
     * @param includeLowercase whether to require a lowercase letter
     * @return random text within the given length range
     * @see Text#DEFAULT_SPECIAL
     * @throws IllegalArgumentException if {@code minimumLength > maximumLength}
     * @throws IllegalArgumentException if {@code maximumLength} is too short for the required characters
     *     (uppercase letters, special symbols, digits, or lowercase letters)
     */
    public String text(int minimumLength, int maximumLength, boolean includeUppercase, boolean includeSpecial, boolean includeDigit, boolean includeLowercase) {
        if (minimumLength > maximumLength) {
            throw new IllegalArgumentException("Min length (%s) should not be greater than max length (%s)".formatted(
                minimumLength, maximumLength));
        }

        TextRuleConfig rules = STANDARD_CONFIGS[(includeUppercase ? 1 : 0) | (includeSpecial ? 2 : 0) | (includeDigit ? 4 : 0) | (includeLowercase ? 8 : 0)];
        int minLength = Math.max(minimumLength, rules.getNumberOfRequiredSymbols());
        if (minLength > maximumLength) {
            throw new IllegalArgumentException("Minimum number of required characters (%s) should not be greater than max length (%s)".formatted(
                minLength, maximumLength));
        }

        int length = minLength == maximumLength ? minLength : faker.random().nextInt(minLength, maximumLength);
        return text(length, rules);
    }

    private static TextRuleConfig standardConfig(boolean includeUppercase, boolean includeSpecial, boolean includeDigit, boolean includeLowercase) {
        int requiredLowercase = min(includeLowercase);
        int requiredUppercase = min(includeUppercase);
        int requiredSpecial = min(includeSpecial);
        int requiredDigit = min(includeDigit);
        TextSymbolsBuilder builder = TextSymbolsBuilder.builder().with(EN_LOWERCASE, requiredLowercase);
        if (includeUppercase) builder.with(EN_UPPERCASE, requiredUppercase);
        if (includeSpecial) builder.with(DEFAULT_SPECIAL, requiredSpecial);
        if (includeDigit) builder.with(DIGITS, requiredDigit);
        return builder.len(requiredLowercase + requiredUppercase + requiredSpecial + requiredDigit).build();
    }

    private static int min(boolean requireSomeKindOfSymbols) {
        return requireSomeKindOfSymbols ? 1 : 0;
    }

    public static final String EN_LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    public static final String EN_UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static final String DIGITS = "0123456789";
    public static final String DEFAULT_SPECIAL = "!@#$%^&*";

    public Text(BaseProviders faker) {
        super(faker);
    }

    public static class TextRuleConfig {
        private final char[][] textKeys;
        private final int[] required;
        // all textKeys joined, and the textKeys index each char came from
        private final char[] alphabet;
        private final int[] owner;
        // an index is taken from 16 random bits, or 32 for alphabets longer than 65536;
        // with 16 bits a value is rarely skipped (16 of 65536 for 70 symbols), so the skip branch is well predicted
        private final int shift;
        private final long mask;
        // 2^shift % size of the alphabet and of each of textKeys: values whose low bits are below it are skipped
        private final long alphabetThreshold;
        private final long[] thresholds;
        private final int fixedNumberOfCharacters;

        private final int numberOfRequiredSymbols;

        private TextRuleConfig(int fixedNumberOfCharacters, Map<String, Integer> map, int numberOfRequiredSymbols) {
            assert numberOfRequiredSymbols >= 0;
            assert fixedNumberOfCharacters >= numberOfRequiredSymbols;

            this.fixedNumberOfCharacters = fixedNumberOfCharacters;
            this.numberOfRequiredSymbols = numberOfRequiredSymbols;
            this.textKeys = new char[map.size()][];
            this.required = new int[map.size()];
            int total = map.keySet().stream().mapToInt(String::length).sum();
            this.alphabet = new char[total];
            this.owner = new int[total];
            // 16 random bits are enough to index up to 65536 symbols, larger alphabets need 32
            this.shift = total > 65536 ? 32 : 16;
            this.mask = (1L << shift) - 1;
            this.alphabetThreshold = threshold(total);
            this.thresholds = new long[map.size()];
            int i = 0;
            int pos = 0;
            for (Map.Entry<String, Integer> entry: map.entrySet()) {
                String key = entry.getKey();
                if (key.isEmpty() && entry.getValue() > 0) {
                    throw new IllegalArgumentException(
                        "No symbols to pick required characters (%s) from".formatted(entry.getValue()));
                }
                textKeys[i] = key.toCharArray();
                thresholds[i] = threshold(key.length());
                required[i] = entry.getValue();
                key.getChars(0, key.length(), alphabet, pos);
                Arrays.fill(owner, pos, pos + key.length(), i);
                pos += key.length();
                i++;
            }
        }

        private long threshold(int size) {
            return size == 0 ? 0 : (1L << shift) % size;
        }

        public int getFixedNumberOfCharacters() {
            return fixedNumberOfCharacters;
        }

        public int getNumberOfRequiredSymbols() {
            return numberOfRequiredSymbols;
        }

    }

    public static class TextSymbolsBuilder {
        private int length;
        private final Map<String, Integer> map = new HashMap<>();
        private boolean throwIfLengthSmall = false;

        private TextSymbolsBuilder() {
        }

        public static TextSymbolsBuilder builder() {
            return new TextSymbolsBuilder();
        }

        public TextSymbolsBuilder with(String listOfSymbols, int times) {
            if (times < 0) {
                throw new IllegalArgumentException("times should be non-negative: " + times);
            }
            map.put(listOfSymbols, times);
            return this;
        }

        public TextSymbolsBuilder with(String listOfSymbols) {
            return with(listOfSymbols, 0);
        }

        public TextSymbolsBuilder len(int len) {
            this.length = len;
            return this;
        }

        public TextSymbolsBuilder throwIfLengthSmall(boolean throwIfLengthSmall) {
            this.throwIfLengthSmall = throwIfLengthSmall;
            return this;
        }

        public TextRuleConfig build() {
            int minSize = map.values().stream().filter(t -> t > 0).reduce(0, Integer::sum);
            if (minSize > length && throwIfLengthSmall) {
                throw new IllegalArgumentException("Min length (%s) should be not smaller than number of required characters (%s)".formatted(length, minSize));
            }
            return new TextRuleConfig(length, map, minSize);
        }
    }

    /**
     * Allows to configure custom expected rules. Example
     * <pre>
     * {@code
     *     faker.text().text(Text.TextSymbolsBuilder.builder()
     *                 .len(5)
     *                 .with(EN_LOWERCASE, 1)
     *                 .with(EN_UPPERCASE, 1)
     *                 .with(DIGITS, 1);
     * }
     * </pre>
     * This will generate a text with length 5 containing minimum 1 lower case and 1 upper case symbol
     * from en locale and minimum 1 digit.
     * Custom symbol sets are also possible
     * <pre>
     * {@code
     *     final String ruLowerCase = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
     *     final String customSpecialSymbols = "!@#$%^*;'][{}";
     *     final int ruCnt = 3;
     *     final int specSmbCnt = 5;
     *     final Text.TextRuleConfig config = Text.TextSymbolsBuilder.builder()
     *         .len(faker.number().numberBetween(ruCnt + specSmbCnt, Math.max(ruCnt + specSmbCnt, 10)))
     *         .with(ruLowerCase, ruCnt)
     *         .with(customSpecialSymbols, specSmbCnt).build();
     *     final String text = faker.text().text(config);
     * }
     * </pre>
     * This will generate a string with length between 8 and 10.
     * The string will contain min 3 lower case symbols
     * from ru locale and minimum 5 symbols from the defined string var
     * {@code final String customSpecialSymbols = "!@#$%^*;'][{}";}.
     */
    public String text(TextRuleConfig textRuleConfig) {
        return text(Math.max(textRuleConfig.getFixedNumberOfCharacters(), textRuleConfig.getNumberOfRequiredSymbols()), textRuleConfig);
    }

    private String text(int length, TextRuleConfig textRuleConfig) {
        char[] alphabet = textRuleConfig.alphabet;
        if (alphabet.length == 0) {
            if (length > 0) {
                throw new IllegalArgumentException("No symbols to generate text of length (%s)".formatted(length));
            }
            return "";
        }
        char[][] symbolSets = textRuleConfig.textKeys;
        int[] setOfSymbol = textRuleConfig.owner;
        int missingRequired = textRuleConfig.getNumberOfRequiredSymbols();
        // with nothing required the shared array is only read, never decremented
        int[] requiredPerSet = missingRequired == 0
            ? textRuleConfig.required
            : Arrays.copyOf(textRuleConfig.required, textRuleConfig.required.length);
        RandomService random = faker.random();
        int bitsPerValue = textRuleConfig.shift;
        long valueMask = textRuleConfig.mask;
        long randomBits = 0;
        int randomBitsLeft = 0;
        char[] result = new char[length];
        int position = 0;
        // picks from the whole alphabet; once the rest is needed for missing required symbols, from those sets
        char[] symbols = alphabet;
        long skipThreshold = textRuleConfig.alphabetThreshold;
        int requiredSet = -1;
        while (position < length) {
            if (symbols == alphabet ? position == length - missingRequired : requiredPerSet[requiredSet] == 0) {
                do {
                    requiredSet++;
                } while (requiredPerSet[requiredSet] == 0);
                symbols = symbolSets[requiredSet];
                skipThreshold = textRuleConfig.thresholds[requiredSet];
                continue;
            }
            if (randomBitsLeft < bitsPerValue) {
                randomBits = random.nextLong();
                randomBitsLeft = 64;
            }
            long randomValue = randomBits & valueMask;
            randomBits >>>= bitsPerValue;
            randomBitsLeft -= bitsPerValue;
            int symbolIndex = index(randomValue, symbols.length, skipThreshold, bitsPerValue, valueMask);
            if (symbolIndex < 0) continue;
            if (symbols != alphabet) {
                requiredPerSet[requiredSet]--;
            } else if (requiredPerSet[setOfSymbol[symbolIndex]] > 0) {
                requiredPerSet[setOfSymbol[symbolIndex]]--;
                missingRequired--;
            }
            result[position++] = symbols[symbolIndex];
        }
        return String.valueOf(result);
    }

    // uniform index in [0, n) from a random value of shift bits, or -1 if the value is skipped;
    // threshold is 2^shift % n, mask is 2^shift - 1
    private static int index(long v, int n, long threshold, int shift, long mask) {
        long m = v * n;
        return (m & mask) < threshold ? -1 : (int) (m >>> shift);
    }
}
