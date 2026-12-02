package net.datafaker.internal.helper;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CopyOnWriteMapTest {
    @Test
    void concurrentUpdatesKeepAllEntriesAndInitializeOnce() throws Exception {
        int workers = 8;
        int entriesPerWorker = 50;
        var entries = new CopyOnWriteMap<Integer, Integer>(HashMap::new);
        var total = new CopyOnWriteMap<String, Integer>(HashMap::new);
        var initializations = new AtomicInteger();
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(workers);
        var futures = new ArrayList<Future<?>>(workers);

        try {
            for (int worker = 0; worker < workers; worker++) {
                int firstKey = worker * entriesPerWorker;
                futures.add(executor.submit(() -> {
                    start.await();
                    total.computeIfAbsent("count", key -> {
                        initializations.incrementAndGet();
                        return 0;
                    });
                    for (int entry = 0; entry < entriesPerWorker; entry++) {
                        entries.put(firstKey + entry, entry);
                        total.merge("count", 1, Integer::sum);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(initializations).hasValue(1);
        assertThat(entries).hasSize(workers * entriesPerWorker);
        assertThat(total).containsEntry("count", workers * entriesPerWorker);
    }

    @Test
    void getOrDefaultAcceptsANullDefault() {
        var map = new CopyOnWriteMap<String, String>(HashMap::new);
        map.put("present", "value");

        assertThat(map.getOrDefault("missing", null)).isNull();
        assertThat(map.getOrDefault("missing", "fallback")).isEqualTo("fallback");
        assertThat(map.getOrDefault("present", null)).isEqualTo("value");
    }

    @Test
    void concurrentComputeCallsAreAtomic() throws Exception {
        int workers = 8;
        int incrementsPerWorker = 500;
        var counters = new CopyOnWriteMap<String, Integer>(HashMap::new);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(workers);
        var futures = new ArrayList<Future<?>>(workers);

        try {
            for (int worker = 0; worker < workers; worker++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < incrementsPerWorker; i++) {
                        counters.compute("count", (key, value) -> value == null ? 1 : value + 1);
                        counters.computeIfPresent("count", (key, value) -> value);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(counters.get("count")).isEqualTo(workers * incrementsPerWorker);
    }

    @Test
    void replaceAllCreatesANewSnapshot() {
        var map = new CopyOnWriteMap<String, Integer>(HashMap::new);
        map.put("a", 1);
        map.put("b", 2);
        var before = map.entrySet();

        map.replaceAll((key, value) -> value * 10);

        assertThat(map).containsEntry("a", 10).containsEntry("b", 20);
        assertThat(before).extracting(Map.Entry::getValue).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void replaceAllDoesNotOverwriteChangesMadeByItsFunction() {
        var map = new CopyOnWriteMap<String, Integer>(HashMap::new);
        map.put("a", 1);

        assertThatThrownBy(() -> map.replaceAll((key, value) -> {
            map.put("b", 2);
            return value * 10;
        })).isInstanceOf(ConcurrentModificationException.class);
        assertThat(map).containsExactlyInAnyOrderEntriesOf(Map.of("a", 1, "b", 2));
    }

    @Test
    void followsTheMapEqualityContract() {
        var map = new CopyOnWriteMap<String, Integer>(HashMap::new);
        map.put("a", 1);

        assertThat(map).isEqualTo(Map.of("a", 1));
        assertThat(Map.of("a", 1)).isEqualTo(map);
        assertThat(map.hashCode()).isEqualTo(Map.of("a", 1).hashCode());
    }

    @Test
    void retainsNullMappingsFromPutAllAndReplaceAll() {
        var map = new CopyOnWriteMap<String, String>(HashMap::new);
        map.put("other", "value");
        map.putAll(Collections.singletonMap("present", null));
        assertThat(map.getOrDefault("present", "fallback")).isNull();
        assertThat(map.getOrDefault("missing", "fallback")).isEqualTo("fallback");

        map.replaceAll((key, value) -> null);
        assertThat(map).containsEntry("present", null).containsEntry("other", null);
    }

    @Test
    void identityBackedMapUsesTheSameHashAsAnEqualRegularMap() {
        var map = new CopyOnWriteMap<String, String>(IdentityHashMap::new);
        String key = new String("key");
        map.put(key, new String("value"));
        var regular = Map.of(key, new String("value"));

        assertThat(map.equals(regular)).isTrue();
        assertThat(regular.equals(map)).isTrue();
        assertThat(map.hashCode()).isEqualTo(regular.hashCode());
        assertThat(map.containsKey(new String("key"))).isFalse();
    }
}
