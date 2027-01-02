package net.datafaker.service;

import net.datafaker.service.files.EnFile;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;

import static java.util.Collections.emptyList;

public final class FakeValuesGrouping implements FakeValuesInterface {
    private static final FakeValuesGrouping ENGLISH_FAKE_VALUE_GROUPING = new FakeValuesGrouping();
    private final Map<String, Collection<FakeValuesInterface>> fakeValues = new HashMap<>();

    static {
        EnFile.getFiles().forEach(file -> {
            ENGLISH_FAKE_VALUE_GROUPING.add(FakeValues.of(FakeValuesContext.of(Locale.ENGLISH, file.getFile(), file.getPath())));
        });
    }

    public FakeValuesGrouping() {
    }

    public FakeValuesGrouping(FakeValues values) {
        add(values);
    }

    public void add(FakeValuesInterface fakeValue) {
        if (fakeValue instanceof FakeValues values) {
            values.getPaths().forEach(p ->
                fakeValues.computeIfAbsent(p, key -> new LinkedHashSet<>()).add(fakeValue));
        } else if (fakeValue instanceof FakeValuesGrouping grouping) {
            grouping.fakeValues.forEach((key, values) -> fakeValues.put(key, new LinkedHashSet<>(values)));
        } else {
            throw new RuntimeException(fakeValues.getClass().getName() + " not supported (please raise an issue)");
        }
    }

    @Nullable
    @Override
    public Map<String, Object> get(String key) {
        Collection<FakeValuesInterface> sources = fakeValues.getOrDefault(key, emptyList());
        if (sources.size() == 1) {
            return sources.iterator().next().get(key);
        }
        Map<String, Object> result = null;
        for (FakeValuesInterface source : sources) {
            Map<String, Object> values = source.get(key);
            if (values != null) {
                if (result == null) {
                    result = new HashMap<>();
                }
                mergeInto(result, values);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static <K> void mergeInto(Map<K, Object> target, Map<K, Object> values) {
        values.forEach((key, value) -> {
            if (value instanceof Map<?, ?> section && target.get(key) instanceof Map<?, ?> existing) {
                // existing is shared with other fakers
                Map<Object, Object> merged = new HashMap<>((Map<Object, Object>) existing);
                mergeInto(merged, (Map<Object, Object>) section);
                target.put(key, merged);
            } else {
                target.put(key, value);
            }
        });
    }

    public static FakeValuesGrouping getEnglishFakeValueGrouping() {
        return ENGLISH_FAKE_VALUE_GROUPING;
    }
}
