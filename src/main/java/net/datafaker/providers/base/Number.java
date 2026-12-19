package net.datafaker.providers.base;

import net.datafaker.service.Range;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @since 0.8.0
 */
public class Number extends AbstractProvider<BaseProviders> {

    private static final char[] DIGITS = "0123456789".toCharArray();

    protected Number(BaseProviders faker) {
        super(faker);
    }

    /**
     * Returns a random number from 0-9 (both inclusive)
     */
    public int randomDigit() {
        return faker.random().nextInt(0, 9);
    }

    /**
     * Returns an array of random numbers from 0 to 9 (both inclusive) of given length
     */
    public int[] randomDigits(int length) {
        int[] result = new int[length];
        for (int i = 0; i < length; i++) {
            result[i] = randomDigit();
        }
        return result;
    }

    /**
     * Returns a random number from 1-9 (both inclusive)
     */
    public int randomDigitNotZero() {
        return faker.random().nextInt(1, 9);
    }

    /**
     * Returns a positive number
     */
    public int positive() {
        return numberBetween(1, Integer.MAX_VALUE);
    }

    /**
     * Returns a negative number
     */
    public int negative() {
        return numberBetween(0, Integer.MIN_VALUE);
    }

    /**
     * @param min the lower bound (include min)
     * @param max the upper bound (not include max)
     * @return a random number on faker.number() between min and max
     * if min = max, return min
     */
    public int numberBetween(int min, int max) {
        if (min == max) return min;
        final int realMin = Math.min(min, max);
        final int realMax = Math.max(min, max);
        final int amplitude = realMax - realMin;
        if (amplitude >= 0) {
            return faker.random().nextInt(amplitude) + realMin;
        }
        return (int) numberBetween(realMin, (long) realMax);
    }

    /**
     * @param min the lower bound (inclusive)
     * @param max the upper bound (exclusive in most cases)
     * @return a random number on faker.number() between min and max
     * if min = max, return min
     */
    public double numberBetween(double min, double max) {
        return faker.random().nextDouble(min, max);
    }

    /**
     * @param min the lower bound (include min)
     * @param max the upper bound (not include max)
     * @return a random number on faker.number() between min and max
     * if min = max, return min
     */
    public long numberBetween(long min, long max) {
        if (min == max) return min;
        final long realMin = Math.min(min, max);
        final long realMax = Math.max(min, max);
        final long amplitude = realMax - realMin;
        if (amplitude >= 0) {
            return faker.random().nextLong(Range.inclusiveExclusive(realMin, realMax));
        }
        return decimalBetween(realMin, realMax).longValue();
    }

    /**
     * @param numberOfDigits the number of digits the generated value should have
     */
    public long randomNumber(int numberOfDigits) {
        if (numberOfDigits <= 0) {
            throw new IllegalArgumentException("Number of digits must be positive");
        }
        // A long holds at most 19 decimal digits (Long.MAX_VALUE has 19), so larger
        // requests cannot be represented: both 'min' and 'max' below would overflow.
        if (numberOfDigits > 19) {
            throw new IllegalArgumentException("Number of digits must not exceed 19 (the maximum a long can hold)");
        }
        long min = pow(10, numberOfDigits - 1);
        // For 19 digits the exclusive upper bound 10^19 overflows a long, so cap it at Long.MAX_VALUE.
        long max = numberOfDigits == 19 ? Long.MAX_VALUE : min * 10;
        return faker.random().nextLong(min, max);
    }

    private long pow(long value, int d) {
        if (d == 0) return 1;
        if (d == 1) return value;
        if ((d & 1) == 0) {
            long pow = pow(value, d >> 1);
            return pow * pow;
        } else {
            return value * pow(value, d - 1);
        }
    }

    /**
     * Returns a random number
     */
    public long randomNumber() {
        return faker.random().nextLong();
    }

    public double randomDouble(int maxNumberOfDecimals, int min, int max) {
        return randomDouble(maxNumberOfDecimals, min, (long) max);
    }

    /**
     * Returns a random double
     *
     * @param maxNumberOfDecimals maximum number of places
     * @param min                 minimum value
     * @param max                 maximum value
     */
    public double randomDouble(int maxNumberOfDecimals, long min, long max) {
        return decimalBetween(min, max)
            .setScale(maxNumberOfDecimals, RoundingMode.HALF_DOWN)
            .doubleValue();
    }

    /**
     * @param min the lower bound (include min)
     * @param max the upper bound (not include max)
     * @return decimalBetween on faker.number() between min and max
     * if min = max, return min
     */
    private BigDecimal decimalBetween(long min, long max) {
        if (min == max) {
            return BigDecimal.valueOf(min);
        }

        final BigDecimal trueMin = BigDecimal.valueOf(min);
        final BigDecimal trueMax = BigDecimal.valueOf(max);
        final BigDecimal random = BigDecimal.valueOf(faker.random().nextDouble());

        return trueMin.add(trueMax.subtract(trueMin).multiply(random));
    }

    public String digits(int count) {
        final char[] tmp = new char[count];
        int filled = 0;
        while (filled < count) {
            byte[] input = faker.random().nextRandomBytes(count - filled);
            for (byte b : input) {
                int value = b & 0xFF;
                // 250 is the largest multiple of 10 that is not more than 256. A value from 250 to 255 is drawn
                // again, because it would give the digits 0 to 5 one more chance than the other digits.
                if (value < 250) {
                    tmp[filled++] = DIGITS[value % 10];
                }
            }
        }
        return new String(tmp);
    }

    public String digit() {
        return digits(1);
    }
}
