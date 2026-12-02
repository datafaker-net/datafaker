package net.datafaker.internal.helper;

import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;

/**
 * A fixed-size cache that keeps one entry per slot, chosen by the key's hash code. A new key replaces the entry in its
 * slot, so the cache never holds more than {@code size} entries and never prevents keys or values from being
 * collected once they are evicted. Lookups and updates are thread safe; two threads may compute the same value.
 * <p>
 * Keys must be immutable and implement {@code equals} and {@code hashCode}. Null results are not cached.
 */
public final class BoundedCache<K, V extends @Nullable Object> {
    private final AtomicReferenceArray<Entry<K, V>> entries;

    public BoundedCache(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive, but was " + size);
        }
        this.entries = new AtomicReferenceArray<>(size);
    }

    public V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
        int slot = Math.floorMod(key.hashCode(), entries.length());
        Entry<K, V> cached = entries.get(slot);
        if (cached != null && key.equals(cached.key())) {
            return cached.value();
        }
        V value = mappingFunction.apply(key);
        if (value != null) {
            entries.set(slot, new Entry<>(key, value));
        }
        return value;
    }

    private record Entry<K, V extends @Nullable Object>(K key, V value) {
    }
}
