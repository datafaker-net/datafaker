package net.datafaker.service;

import net.datafaker.internal.helper.LazyEvaluated;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.Yaml;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static net.datafaker.internal.helper.JavaNames.toJavaNames;
import static net.datafaker.internal.helper.WordUtils.capitalizeWord;

public class FakeValues implements FakeValuesInterface {
    private static final Map<FakeValuesContext, FakeValues> FAKE_VALUES_MAP = new ConcurrentHashMap<>();
    private final FakeValuesContext fakeValuesContext;
    private final LazyEvaluated<Map<String, Object>> values = new LazyEvaluated<>(() -> loadValues());

    private FakeValues(FakeValuesContext fakeValuesContext) {
        this.fakeValuesContext = fakeValuesContext;
    }

    static FakeValues of(FakeValuesContext fakeValuesContext) {
        return FAKE_VALUES_MAP.computeIfAbsent(fakeValuesContext, FakeValues::new);
    }

    @Nullable
    @Override
    public Map<String, Object> get(String key) {
        return getMap(values.get(), key);
    }

    @Nullable
    private Map<String, Object> loadFromUrl() {
        final URL url = fakeValuesContext.getUrl();
        if (url == null) {
            return null;
        }
        try (var stream = url.openStream()) {
            Map<String, Object> result = readFromStream(stream);
            if (result != null) {
                result.forEach((provider, value) -> prepareCustomValues(value, provider, provider));
            }
            enrichMapWithJavaNames(result);
            return result;
        } catch (IOException e) {
            throw new RuntimeException("Failed to read fake values from %s".formatted(url), e);
        }
    }

    private void prepareCustomValues(Object node, String provider, String path) {
        if (node instanceof Map<?, ?> rawMap) {
            @SuppressWarnings("unchecked")
            Map<Object, Object> map = (Map<Object, Object>) rawMap;
            map.replaceAll((key, value) -> {
                String keyPath = path + "." + key;
                if (value instanceof List<?> list) {
                    try {
                        WeightedYamlValues weighted = WeightedYamlValues.from(list, template -> {
                            List<Object> singleton = new ArrayList<>(List.of(template));
                            prefixUnqualifiedExpressions(singleton, provider);
                            return (String) singleton.get(0);
                        });
                        if (weighted != null) return weighted;
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("Failed to load '%s' from %s: %s"
                            .formatted(keyPath, fakeValuesContext.getUrl(), e.getMessage()), e);
                    }
                }
                prepareCustomValues(value, provider, keyPath);
                return value;
            });
        }
    }

    private Map<String, Object> loadValues() {
        Map<String, Object> result = loadFromUrl();
        if (result != null) return result;

        final Locale locale = fakeValuesContext.getLocale();
        final String fileName = fakeValuesContext.getFilename();
        final String languagePath = "/" + locale.getLanguage() + ".yml";
        final String[] paths;
        if (fileName.isEmpty()) {
            paths = new String[] {languagePath};
        } else if (fileName.endsWith(".yml")) {
            paths = new String[] {"/" + locale.getLanguage() + "/" + fileName, languagePath};
        } else {
            paths = new String[] {"/" + fileName + ".yml", languagePath};
        }

        boolean nativeImage = "runtime".equals(System.getProperty("org.graalvm.nativeimage.imagecode"));
        for (String path : paths) {
            // An absent locale override is normal. Strict Native Image treats unknown paths as missing metadata.
            if (nativeImage && !NativeYamlResources.PATHS.contains(path.substring(1))) {
                continue;
            }
            try (var stream = getClass().getResourceAsStream(path)) {
                result = readFromStream(stream);
                enrichMapWithJavaNames(result);
            } catch (IOException e) {
                throw new RuntimeException("Failed to read fake values from %s".formatted(path), e);
            }
            if (result != null) {
                return result;
            }
        }
        return Map.of();
    }

    private static class NativeYamlResources {
        private static final Set<String> PATHS = readIndex();

        private static Set<String> readIndex() {
            try (var stream = FakeValues.class.getResourceAsStream("/META-INF/datafaker/locale-resources.txt")) {
                if (stream == null) {
                    throw new IllegalStateException("Missing packaged Datafaker locale resource index");
                }
                try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    return reader.lines().collect(Collectors.toUnmodifiableSet());
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read the packaged Datafaker locale resource index", e);
            }
        }
    }

    private void enrichMapWithJavaNames(@Nullable Map<String, Object> result) {
        if (result != null) {
            Map<String, Object> map = null;
            for (var entry : result.entrySet()) {
                final String key = entry.getKey();
                Object value = entry.getValue();
                if (value instanceof Map<?, ?> rawMap) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> entryMap = (Map<String, Object>) rawMap;
                    prefixUnqualifiedExpressions(entryMap, key);
                    Map<String, Object> nestedMap = new HashMap<>(entryMap.size());
                    for (var e : entryMap.entrySet()) {
                        nestedMap.put(toJavaNames(e.getKey(), true), e.getValue());
                    }
                    entryMap.putAll(nestedMap);
                }
                // indexOf(<String>) is faster than indexOf(<char>) since it has jvm intrinsic
                if (key.contains("_")) {
                    if (map == null) {
                        map = new HashMap<>();
                    }
                    map.put(toJavaNames(key, false), value);
                }
            }
            if (map != null) {
                result.putAll(map);
            }
        }
    }

    /**
     * Rewrites unqualified expressions like {@code #{first_name}} inside string lists under a
     * provider section into qualified ones like {@code #{Name.firstName}}. The provider name comes
     * from the top-level YAML key (e.g. {@code name}, {@code address}). Doing this once at load
     * time avoids racy in-place mutation of cached lists during concurrent fetches.
     */
    static void prefixUnqualifiedExpressions(Object node, String providerKey) {
        if (node instanceof Map<?, ?> nested) {
            for (Object v : nested.values()) {
                prefixUnqualifiedExpressions(v, providerKey);
            }
        } else if (node instanceof List<?> rawList) {
            @SuppressWarnings("unchecked")
            List<Object> list = (List<Object>) rawList;
            rewriteList(list, providerKey);
        }
    }

    private static void rewriteList(List<Object> list, String providerKey) {
        final String capitalizedProvider = capitalizeWord(providerKey);
        for (int i = 0; i < list.size(); i++) {
            Object itemValue = list.get(i);
            if (!(itemValue instanceof String item)) {
                continue;
            }
            final int itemLength = item.length();
            if (itemLength < 2) {
                continue;
            }
            int j = 0;
            StringBuilder sb = null;
            int start = 0;
            while (j < itemLength) {
                char c;
                while (j < itemLength - 2 && !(item.charAt(j) == '#' && item.charAt(j + 1) == '{')) {
                    j++;
                }
                int startWord = j + 2;
                boolean letterOrDigitOnly = true;
                j = startWord;
                while (j < itemLength && (c = item.charAt(j)) != '}') {
                    letterOrDigitOnly &= Character.isLetter(c) || Character.isDigit(c) || c == '_';
                    j++;
                }
                if (start < itemLength && startWord < itemLength && letterOrDigitOnly) {
                    if (sb == null) {
                        sb = new StringBuilder();
                    }
                    sb.append(item, start, startWord);
                    sb.append(capitalizedProvider).append(".").append(toJavaNames(item.substring(startWord, j), true)).append("}");
                    start = j + 1;
                }
            }
            if (sb != null) {
                if (start < itemLength) {
                    sb.append(item, start, itemLength);
                }
                list.set(i, sb.toString());
            }
        }
    }

    @Nullable
    private Map<String, Object> readFromStream(@Nullable InputStream stream) {
        if (stream == null) return null;
        final Map<String, Object> valuesMap = new Yaml().loadAs(stream, Map.class);
        Map<String, Object> localeBased = getMap(valuesMap, fakeValuesContext.getLocale().getLanguage());
        if (localeBased == null) {
            localeBased = getMap(valuesMap, fakeValuesContext.getFilename());
        }
        return getMap(localeBased, "faker");
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static Map<String, Object> getMap(Map<String, Object> map, String key) {
        return (Map<String, Object>) map.get(key);
    }

    @Nullable
    Set<String> getPaths() {
        return fakeValuesContext.getPath() != null ?
            Set.of(fakeValuesContext.getPath()) :
            keysOf(values.get());
    }

    @Nullable
    private static Set<String> keysOf(@Nullable Map<String, ?> map) {
        return map == null || map.isEmpty() ? null : map.keySet();
    }

    Locale getLocale() {
        return fakeValuesContext.getLocale();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FakeValues that)) return false;
        return Objects.equals(fakeValuesContext, that.fakeValuesContext);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(fakeValuesContext);
    }

    @Override
    public String toString() {
        return "FakeValues{%s}".formatted(fakeValuesContext);
    }
}
