package net.datafaker.internal.helper;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoundedCacheTest {

    @Test
    void computesAValueOnceAndReturnsItFromTheCache() {
        BoundedCache<String, String> cache = new BoundedCache<>(8);
        AtomicInteger computations = new AtomicInteger();

        String first = cache.computeIfAbsent("key", k -> k + computations.incrementAndGet());
        String second = cache.computeIfAbsent(new String("key"), k -> k + computations.incrementAndGet());

        assertThat(first).isEqualTo("key1");
        assertThat(second).isSameAs(first);
        assertThat(computations).hasValue(1);
    }

    @Test
    void aKeyInTheSameSlotReplacesTheEarlierEntry() {
        BoundedCache<Integer, String> cache = new BoundedCache<>(1);

        assertThat(cache.computeIfAbsent(1, k -> "one")).isEqualTo("one");
        assertThat(cache.computeIfAbsent(2, k -> "two")).isEqualTo("two");
        assertThat(cache.computeIfAbsent(1, k -> "one again")).isEqualTo("one again");
    }

    @Test
    void negativeHashCodesMapToAValidSlot() {
        BoundedCache<Integer, String> cache = new BoundedCache<>(3);

        assertThat(cache.computeIfAbsent(Integer.MIN_VALUE, k -> "min")).isEqualTo("min");
        assertThat(cache.computeIfAbsent(-7, k -> "minus seven")).isEqualTo("minus seven");
    }

    @Test
    void rejectsNullValuesAndNonPositiveSizes() {
        BoundedCache<String, String> cache = new BoundedCache<>(4);

        assertThatThrownBy(() -> cache.computeIfAbsent("key", k -> null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BoundedCache<String, String>(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
