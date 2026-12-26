package net.datafaker.service;

public class GenerationUtils {
    private static final char[] DIGITS = "0123456789".toCharArray();

    // Based on Integer.MAX_VALUE the max value is 1_000_000_000
    // assuming that every digit should have equal chance.
    private static final int INT_LIMIT_DIGITS = 9;
    private static final int[] TENS = initTens();

    private static final int LETTERS_PER_LONG = 12;
    private static final long LETTERS_BOUND = 95_428_956_661_682_176L; // 26^12
    // shorter runs take one int per letter
    private static final int MIN_LETTERS_FOR_LONG = 4;

    private static int generateNumber(RandomService randomService, int amountOfDigits) {
        if (amountOfDigits > INT_LIMIT_DIGITS || amountOfDigits < 1) {
            // should never happen
            // in case it happened most probably there is a bug in a method invoking this
            throw new IllegalArgumentException("Invalid amount of digits: " + amountOfDigits);
        }
        return randomService.nextInt(TENS[amountOfDigits + 1]);
    }

    static int generateAndSetNumber(int position, char[] target, char symbol, RandomService randomService) {
        int symbolCounter = 0;
        int generated = 0;
        do {
            symbolCounter++;

            if (symbolCounter - generated == INT_LIMIT_DIGITS) {
                final int r = generateNumber(randomService, INT_LIMIT_DIGITS);
                insertNumber(r, INT_LIMIT_DIGITS, target, position + generated);
                generated += INT_LIMIT_DIGITS;
            }
        } while (position + symbolCounter < target.length && target[position + symbolCounter] == symbol);

        final int diff = symbolCounter - generated;
        if (diff > 0) {
            final int r = generateNumber(randomService, diff);
            insertNumber(r, diff, target, position + generated);
        }
        return symbolCounter;
    }

    private static int[] initTens() {
        int[] tens  = new int[INT_LIMIT_DIGITS + 2];
        tens[0] = 1;
        for (int i = 1; i < tens.length; i++) {
            tens[i] = tens[i-1] * 10;
        }
        return tens;
    }

    private static void insertNumber(int number, int amountOfDigits, char[] target, int offset) {
        // divide by the constant 10, not TENS[k]: the JIT turns it into a multiplication and a shift
        for (int k = 0; k < amountOfDigits; k++) {
            target[offset + k] = DIGITS[number % 10];
            number /= 10;
        }
    }

    // Replaces up to LETTERS_PER_LONG '?' starting at position with random letters, returns how many.
    static int generateAndSetLetters(int position, char[] target, int baseChar, RandomService randomService) {
        int limit = Math.min(position + LETTERS_PER_LONG, target.length);
        int end = position + 1;
        while (end < limit && target[end] == '?') {
            end++;
        }
        if (end - position < MIN_LETTERS_FOR_LONG) {
            for (int i = position; i < end; i++) {
                target[i] = (char) (baseChar + randomService.nextInt(26));
            }
        } else {
            long r = randomService.nextLong(LETTERS_BOUND);
            for (int i = position; i < end; i++) {
                target[i] = (char) (baseChar + r % 26);
                r /= 26;
            }
        }
        return end - position;
    }
}
