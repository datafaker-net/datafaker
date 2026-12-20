package net.datafaker.service;

import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

import static java.util.Objects.requireNonNullElse;

public class RandomService {
    private static final char[] HEX_UP = "0123456789ABCDEF".toCharArray();
    private static final char[] HEX_LOWER = "0123456789abcdef".toCharArray();
    private static final RandomGenerator DEFAULT_RANDOM = new RandomGenerator() {
        @Override
        public long nextLong() {
            return ThreadLocalRandom.current().nextLong();
        }
    };
    private final RandomGenerator random;

    /**
     * Uses the default thread-local random generator.
     */
    public RandomService() {
        this(DEFAULT_RANDOM);
    }

    /**
     * @param random the generator to use, or null for the default thread-local generator
     */
    public RandomService(@Nullable RandomGenerator random) {
        this.random = requireNonNullElse(random, DEFAULT_RANDOM);
    }

    public int nextInt() {
        return random.nextInt();
    }

    public int nextInt(int maxExclusive) {
        return random.nextInt(maxExclusive);
    }

    /**
     * Returns a random integer between {@code minInclusive} and {@code maxInclusive}, including both bounds.
     */
    public int nextInt(int minInclusive, int maxInclusive) {
        if (minInclusive > maxInclusive)
            throw new IllegalArgumentException("Min (%s) > Max (%s)".formatted(minInclusive, maxInclusive));
        if (maxInclusive == Integer.MAX_VALUE)
            return (int) random.nextLong(minInclusive, (long) maxInclusive + 1);

        return random.nextInt(minInclusive, maxInclusive + 1);
    }

    public int nextInt(Range<Integer> range) {
        return (int) nextLong(range.cast(Integer::longValue));
    }

    @SuppressWarnings("unused")
    public float nextFloat() {
        return random.nextFloat();
    }

    public long nextLong() {
        return random.nextLong();
    }

    public long nextLong(long maxExclusive) {
        if (maxExclusive <= 0) {
            throw new IllegalArgumentException("bound must be positive: " + maxExclusive);
        }
        return nextLong(0, maxExclusive);
    }

    public long nextLong(Range<Long> range) {
        // Normalize to an inclusive [lower, upper] range first. The Range
        // factories guarantee it is non-empty, but a directly constructed
        // Range may not be.
        long lower = switch (range.from().end()) {
            case INCLUSIVE -> range.from().value();
            case EXCLUSIVE -> {
                if (range.from().value() == Long.MAX_VALUE) {
                    throw new IllegalArgumentException("Empty range: " + range);
                }
                yield range.from().value() + 1;
            }
        };
        long upper = switch (range.to().end()) {
            case INCLUSIVE -> range.to().value();
            case EXCLUSIVE -> {
                if (range.to().value() == Long.MIN_VALUE) {
                    throw new IllegalArgumentException("Empty range: " + range);
                }
                yield range.to().value() - 1;
            }
        };
        if (lower > upper) {
            throw new IllegalArgumentException("Empty range: " + range);
        }
        if (lower == upper) {
            return lower;
        }
        if (upper < Long.MAX_VALUE) {
            return random.nextLong(lower, upper + 1);
        }
        // upper == Long.MAX_VALUE, so upper + 1 would overflow. Shift the
        // sampling window down by one and shift the result back up, which
        // keeps every value in [lower, Long.MAX_VALUE] equally likely and
        // actually reachable (previously MAX_VALUE itself never occurred,
        // and a range consisting only of MAX_VALUE threw instead).
        if (lower == Long.MIN_VALUE) {
            return random.nextLong();
        }
        return random.nextLong(lower - 1, Long.MAX_VALUE) + 1;
    }

    /**
     * A random long value within given range.
     * If {@code min == max} then method always returns {@code min}.
     * Otherwise, {@code max} is exclusive.
     *
     * @param min lower bound (inclusive)
     * @param max upper bound (exclusive in most cases)
     * @return a random long value between {@code min} and {@code max}
     */
    public long nextLong(long min, long max) {
        return min == max ?
            min :
            random.nextLong(min, max);
    }

    public double nextDouble() {
        return random.nextDouble();
    }

    /**
     * Scales the underlying generator's sample by {@code max - min} and adds {@code min}.
     * The endpoints are used in the supplied order. If {@code min > max}, the sample moves from
     * {@code min} down toward {@code max}. Floating-point rounding can produce {@code max}
     * even when the generator's sample is less than one.
     *
     * @param min the starting endpoint
     * @param max the ending endpoint
     * @return the scaled sample
     */
    public double nextDouble(double min, double max) {
        return min + (nextDouble() * (max - min));
    }

    public boolean nextBoolean() {
        return random.nextBoolean();
    }

    public byte[] nextRandomBytes(int numberOfBytes) {
        final byte[] randomBytes = new byte[numberOfBytes];
        random.nextBytes(randomBytes);
        return randomBytes;
    }

    /**
     * @deprecated Use {@link net.datafaker.providers.base.Selection#oneOf(Class) faker.selection().oneOf(Enum)} instead
     */
    @Deprecated(since = "3.0.0", forRemoval = true)
    public <T extends Enum<T>> T nextEnum(Class<T> klass) {
        T[] enumConstants = klass.getEnumConstants();
        return enumConstants[nextInt(enumConstants.length)];
    }

    public String hex() {
        return hex(8);
    }

    public String hex(int length) {
        return hex(length, true);
    }

    public String hex(int length, boolean upper) {
        if (length <= 0) {
            return ""; // Keep the existing behavior instead of throwing an error.
        }
        char[] hexArray = upper ? HEX_UP : HEX_LOWER;
        final char[] hexChars = new char[length];
        final byte[] randomBytes = nextRandomBytes(length);
        for (int i = 0; i < length; i++) {
            hexChars[i] = hexArray[((char) randomBytes[i]) % hexArray.length];
        }
        return new String(hexChars);
    }

    public RandomGenerator getRandomInternal() {
        return random;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RandomService that)) return false;

        return Objects.equals(random, that.random);
    }

    @Override
    public int hashCode() {
        if (random == DEFAULT_RANDOM) return 1;
        return random.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "@" + random;
    }
}
