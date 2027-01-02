package net.datafaker.service;

import com.github.curiousoddman.rgxgen.RgxGen;
import net.datafaker.annotations.PlainLookup;
import net.datafaker.internal.helper.BoundedCache;
import net.datafaker.internal.helper.NestedJsonExpression;
import net.datafaker.internal.helper.SingletonLocale;
import net.datafaker.internal.helper.WordUtils;
import net.datafaker.providers.base.AbstractProvider;
import net.datafaker.providers.base.Address;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.Name;
import net.datafaker.providers.base.ObjectMethods;
import net.datafaker.providers.base.ProviderRegistration;
import net.datafaker.transformations.CsvTransformer;
import net.datafaker.transformations.Field;
import net.datafaker.transformations.JsonTransformer;
import net.datafaker.transformations.Schema;
import net.datafaker.transformations.SimpleField;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static java.util.Locale.ROOT;
import static java.util.Objects.requireNonNull;
import static java.util.logging.Level.FINE;
import static java.util.logging.Level.SEVERE;
import static net.datafaker.transformations.Field.field;

public class FakeValuesService {
    /**
     * Numeric primitive types from the most to the least specific.
     */
    private static final List<Class<?>> NUMERIC_PRIMITIVES = List.of(Byte.TYPE, Short.TYPE, Integer.TYPE, Long.TYPE, Float.TYPE, Double.TYPE);
    private static final char[] DIGITS = "0123456789".toCharArray();
    private static final String[] EMPTY_ARRAY = new String[0];
    private static final Logger LOG = Logger.getLogger(FakeValuesService.class.getName());
    public static final Supplier<Map<String, Object>> MAP_STRING_OBJECT_SUPPLIER = ConcurrentHashMap::new;
    public static final Supplier<Map<String, String>> MAP_STRING_STRING_SUPPLIER = ConcurrentHashMap::new;

    private volatile LocaleData localeData = new LocaleData(Map.of(), List.of());
    public static final SingletonLocale DEFAULT_LOCALE = SingletonLocale.getRequired(Locale.ENGLISH);

    // ClassValue keeps per-class data on the class itself, so caching it does not stop a class loader from unloading.
    private static final ClassValue<Map<String, Collection<Method>>> CLASS_2_METHODS_CACHE = new ClassValue<>() {
        @Override
        protected Map<String, Collection<Method>> computeValue(Class<?> clazz) {
            Method[] classMethods = clazz.getMethods();
            Map<String, Collection<Method>> methodMap = new HashMap<>(classMethods.length);
            for (Method m : classMethods) {
                if (m.getDeclaringClass() == Object.class) {
                    continue;
                }
                methodMap.computeIfAbsent(m.getName().toLowerCase(ROOT), k -> new ArrayList<>()).add(m);
            }
            LOG.fine(() -> "Cached %s methods of %s".formatted(classMethods.length, clazz.getSimpleName()));
            return methodMap;
        }
    };
    private static final ClassValue<Optional<Constructor<?>>> CLASS_2_STRING_CONSTRUCTOR_CACHE = new ClassValue<>() {
        @Override
        protected Optional<Constructor<?>> computeValue(Class<?> toType) {
            for (Constructor<?> c : toType.getConstructors()) {
                if (c.getParameterCount() == 1 && c.getParameterTypes()[0] == String.class) {
                    return Optional.of(c);
                }
            }
            return Optional.empty();
        }
    };
    // methods a class declares itself with @PlainLookup
    private static final ClassValue<Set<String>> CLASS_2_PLAIN_LOOKUPS = new ClassValue<>() {
        @Override
        protected Set<String> computeValue(Class<?> clazz) {
            return Arrays.stream(clazz.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(PlainLookup.class))
                .map(Method::getName)
                .collect(Collectors.toUnmodifiableSet());
        }
    };
    // Unlike the caches above, this one holds datafaker objects. Stored on a class from a parent loader (such as String),
    // they would keep datafaker's own loader alive, so calls on such classes are not cached.
    private static final ClassValue<@Nullable BoundedCache<MethodCall, @Nullable MethodAndCoercedArgs>> CLASS_2_METHOD_ACCESSORS = new ClassValue<>() {
        @Override
        protected @Nullable BoundedCache<MethodCall, @Nullable MethodAndCoercedArgs> computeValue(Class<?> clazz) {
            return isLoadedBySameOrChildLoader(clazz) ? new BoundedCache<>(64) : null;
        }
    };

    private static final JsonTransformer<Object> JSON_TRANSFORMER = JsonTransformer.builder().build();

    // RgxGen initializes character set indexes on first use. Confine generators to the calling thread.
    private static final ThreadLocal<CompiledRegex[]> REGEX_CACHE = ThreadLocal.withInitial(() -> new CompiledRegex[32]);
    private static final int MAX_CACHED_REGEX_LENGTH = 1024;

    // Share parsed syntax without retaining Faker instances, arbitrarily large templates or an unbounded number of keys.
    private static final int MAX_CACHED_KEY_LENGTH = 1024;
    private static final int MAX_CACHED_RESOLVERS = 1024;
    private static final BoundedCache<String, String[]> ARGS_2_SPLITTED_ARGS = new BoundedCache<>(1024);
    private static final BoundedCache<String, String[]> KEY_2_SPLITTED_KEY = new BoundedCache<>(1024);
    private static final BoundedCache<String, String> NAME_2_YAML = new BoundedCache<>(1024);
    private static final BoundedCache<String, String> REMOVED_UNDERSCORE = new BoundedCache<>(1024);
    private static final BoundedCache<String, String[]> SPLIT_EXPRESSIONS = new BoundedCache<>(256);

    public void updateFakeValuesInterfaceMap(List<SingletonLocale> locales) {
        if (localeData.sources.keySet().containsAll(locales)) {
            return;
        }
        synchronized (this) {
            Map<SingletonLocale, FakeValuesInterface> current = localeData.sources;
            if (!current.keySet().containsAll(locales)) {
                Map<SingletonLocale, FakeValuesInterface> sources = new IdentityHashMap<>(current.size() + locales.size());
                sources.putAll(current);
                for (SingletonLocale locale : locales) {
                    sources.computeIfAbsent(locale, this::getCachedFakeValue);
                }
                localeData = new LocaleData(sources, locales);
            }
        }
    }

    private FakeValuesInterface getCachedFakeValue(SingletonLocale locale) {
        if (DEFAULT_LOCALE == locale) {
            return FakeValuesGrouping.getEnglishFakeValueGrouping();
        }

        return FakeValues.of(FakeValuesContext.of(locale.getLocale()));
    }

    /**
     * Allows adding paths to files with custom data. Data should be in YAML format.
     *
     * @param locale the locale for which a path is going to be added.
     * @param path   path to a file with YAML structure
     * @throws IllegalArgumentException in case of invalid path
     */
    public void addPath(Locale locale, Path path) {
        requireNonNull(locale);
        //noinspection ConstantValue
        if (path == null || Files.notExists(path) || Files.isDirectory(path) || !Files.isReadable(path)) {
            throw new IllegalArgumentException("Path should be an existing readable file: \"%s\"".formatted(path));
        }
        try {
            addUrl(locale, path.toUri().toURL());
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Failed to read \"%s\"".formatted(path), e);
        }
    }

    /**
     * Allows adding urls of files with custom data. Data should be in YAML format.
     *
     * @param locale  the locale for which an url is going to be added.
     * @param url     url of a file with YAML structure
     * @throws IllegalArgumentException in case of invalid url
     */
    public synchronized void addUrl(Locale locale, URL url) {
        requireNonNull(locale, "locale is required");
        requireNonNull(url, "url should be an existing readable file");
        final FakeValues fakeValues = FakeValues.of(FakeValuesContext.of(locale, url));
        final SingletonLocale sLocale = SingletonLocale.get(locale);
        LocaleData current = localeData;
        Map<SingletonLocale, FakeValuesInterface> sources = new IdentityHashMap<>(current.sources);
        sources.merge(sLocale, fakeValues,
            (prevValue, newValue) -> {
                FakeValuesGrouping fvg = new FakeValuesGrouping();
                fvg.add(prevValue);
                fvg.add(newValue);
                return fvg;
            });
        localeData = new LocaleData(sources, current.primaryChain);
    }

    /**
     * Fetch a random value from an array item specified by the key
     */
    @Nullable
    public Object fetch(String key, FakerContext context) {
        List<?> valuesArray = null;
        final Object o = fetchObject(key, context);
        if (o instanceof WeightedYamlValues weighted) {
            return weighted.select(context.getRandomService());
        }
        if (o instanceof List<?> list) {
            valuesArray = list;
            final int size = valuesArray.size();
            if (size == 0) {
                return null;
            }
            if (size == 1) {
                return valuesArray.get(0);
            }
        }
        return valuesArray == null
            ? null : valuesArray.get(context.getRandomService().nextInt(valuesArray.size()));
    }

    /**
     * Same as {@link #fetch(String, FakerContext)} but casts the result to a String
     */
    @Nullable
    public String fetchString(String key, FakerContext context) {
        Object value = fetch(key, context);
        return value == null ? null : value.toString();
    }

    private record SafeFetchResolver(FakeValuesService service, String simpleDirective) implements ValueResolver {

        @Nullable
        @Override
        public Object resolve(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
            return service.fetchResolved(simpleDirective, context, current, root);
        }

        @Override
        public boolean resolved() {
            return true;
        }
    }

    /**
     * Safely fetches a key.
     * <p>
     * If the value is null, it will return an empty string.
     * <p>
     * If it is a list, it will assume it is a list of strings and select a random value from it.
     * <p>
     * If the retrieved value is a slash encoded regular expression such as {@code /[a-b]/} then
     * the regex will be converted to a regexify expression and returned (ex. {@code #regexify '[a-b]'})
     * <p>
     * Otherwise, it will just return the value as a string.
     *
     * @param key           the key to fetch from the YML structure.
     * @param defaultIfNull the value to return if the fetched value is null
     * @return see above
     */
    @Nullable
    public String safeFetch(String key, FakerContext context, @Nullable String defaultIfNull) {
        return asString(fetchObject(key, context), context, defaultIfNull);
    }

    @Nullable
    private String asString(@Nullable Object o, FakerContext context, @Nullable String defaultIfNull) {
        if (o == null || o instanceof Map) return defaultIfNull;
        if (o instanceof WeightedYamlValues weighted) {
            o = weighted.select(context.getRandomService());
        }
        if (o instanceof List<?> list) {
            final int size = list.size();
            final Object value = switch (size) {
                case 0 -> null;
                case 1 -> list.get(0);
                default -> list.get(context.getRandomService().nextInt(size));
            };
            // YAML lists may hold numbers or booleans as well as strings
            return value == null ? defaultIfNull : value.toString();
        }
        final String str = o.toString();
        if (isSlashDelimitedRegex(str)) {
            return "#{regexify '%s'}".formatted(trimRegexSlashes(str).replace("'", "''"));
        }
        return str;
    }

    /**
     * Return the object selected by the key from yaml file.
     *
     * @param key key contains path to an object. Path segment is separated by
     *            dot. E.g. name.first_name
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T fetchObject(String key, FakerContext context) {
        LocaleData data = localeData;
        List<SingletonLocale> chain = context.getLocaleChain();
        return (T) fetchObject(key, data, chain, data.lookup(chain));
    }

    @Nullable
    private Object fetchObject(String key, LocaleData data, List<SingletonLocale> chain, LocaleLookup lookup) {
        Object cached = lookup.values.get(key);
        if (cached != null) {
            return cached;
        }
        Object found = findValue(key, data, chain);
        if (found == null) {
            return null;
        }
        Object value = found instanceof List<?> list ? aliasesOrSelf(key, list, data, chain) : found;
        return lookup.values.computeIfAbsent(key, ignored -> value);
    }

    /**
     * Returns true if the value of the key comes from the English data bundled with Datafaker,
     * so neither the locale nor custom data has its own value.
     * <p>
     * <b>Internal:</b> this method is public only because the providers are in another package.
     * It is not part of the supported API and may change or be removed without notice.
     */
    public boolean isBundledEnglishValue(String key, FakerContext context) {
        Object value = fetchObject(key, context);
        return value != null && value == findValue(split(key), FakeValuesGrouping.getEnglishFakeValueGrouping());
    }

    @Nullable
    private Object findValue(String key, LocaleData data, List<SingletonLocale> chain) {
        String[] path = split(key);
        for (SingletonLocale locale : chain) {
            Object value = findValue(path, data.sources.get(locale));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static @Nullable Object findValue(String[] path, @Nullable FakeValuesInterface source) {
        Object currentValue = source;
        for (int p = 0; currentValue != null && p < path.length; p++) {
            String currentPath = path[p];
            if (currentValue instanceof Map<?, ?> map) {
                currentValue = map.get(currentPath);
            } else if (currentValue instanceof FakeValuesInterface values) {
                currentValue = values.get(currentPath);
            } else {
                currentValue = null;
            }
        }
        return currentValue;
    }

    // name.first_name: [#{Name.femaleFirstName}, #{Name.maleFirstName}] keeps both target lists to pick from directly
    private Object aliasesOrSelf(String key, List<?> list, LocaleData data, List<SingletonLocale> chain) {
        int dot = key.indexOf('.');
        if (dot < 0 || dot != key.lastIndexOf('.') || list.isEmpty()) {
            return list;
        }
        // the YAML loader qualifies references as #{Provider.x}; other forms keep the normal resolution
        String prefix = WordUtils.capitalizeWord(key.substring(0, dot));
        String keyPrefix = key.substring(0, dot + 1);
        String[][] targets = new String[list.size()][];
        String[] methods = new String[targets.length];
        for (int i = 0; i < targets.length; i++) {
            String name = list.get(i) instanceof String item ? aliasName(item, prefix) : null;
            if (name == null) {
                return list;
            }
            String targetKey = keyPrefix + javaNameToYamlName(name);
            if (!(findValue(targetKey, data, chain) instanceof List<?> target)) {
                return list;
            }
            String[] values = plainStrings(target);
            if (values == null) {
                return list;
            }
            targets[i] = values;
            methods[i] = name;
        }
        return new AliasValues(list, targets, prefix, methods);
    }

    // x for an item that is exactly #{Prefix.x}; templates like "#{Name.a} #{Name.b}" are rejected
    private static @Nullable String aliasName(String item, String prefix) {
        String head = "#{" + prefix + ".";
        return item.startsWith(head) && item.indexOf('}') == item.length() - 1
            ? item.substring(head.length(), item.length() - 1) : null;
    }

    private static String @Nullable [] plainStrings(List<?> list) {
        if (list.isEmpty()) {
            return null;
        }
        String[] values = new String[list.size()];
        for (int i = 0; i < values.length; i++) {
            if (!(list.get(i) instanceof String value) || value.contains("}")) {
                return null;
            }
            values[i] = value;
        }
        return values;
    }

    // fully resolved value of key: an alias pick as it is, anything else through resolveExpression
    private @Nullable String fetchResolved(String key, FakerContext context, @Nullable Object current,
                                           @Nullable ProviderRegistration root) {
        String expression;
        // shortcut only if root's methods would run on this exact service (not a subclass) and context
        if (root == null || getClass() != FakeValuesService.class
            || root.fakeValuesService() != this || root.getContext() != context) {
            expression = safeFetch(key, context, null);
        } else {
            Object value = fetchObject(key, context);
            if (value instanceof AliasValues aliases && aliases.canPick(current, root)) {
                return aliases.pick(context);
            }
            expression = asString(value, context, null);
        }
        return expression == null ? null : resolveExpression(expression, current, root, context);
    }

    private String[] split(String string) {
        return cached(KEY_2_SPLITTED_KEY, string, (__) -> {
            int size = 0;
            final char splitChar = '.';
            final int length = string.length();
            for (int i = 0; i < length; i++) {
                if (string.charAt(i) == splitChar) {
                    size++;
                }
            }

            String[] result = new String[size + 1];
            final char[] chars = string.toCharArray();
            int start = 0;
            int j = 0;
            for (int i = 0; i < length; i++) {
                if (string.charAt(i) == splitChar) {
                    if (i - start > 0) {
                        result[j++] = String.valueOf(chars, start, i - start);
                    }
                    start = i + 1;
                }
            }
            result[j] = String.valueOf(chars, start, chars.length - start);
            result[0] = result[0].toLowerCase(ROOT);
            return result;
        });
    }

    /**
     * Returns a string with the '#' characters in the parameter replaced with random digits between 0-9 inclusive or
     * random digits in the range from 1-9 when Ø (not zero) is used.
     * <p>
     * For example, the string "ABC##EFG" could be replaced with a string like "ABC99EFG".
     */
    public String numerify(String numberString, FakerContext context) {
        return bothify(numberString, context, false, true, false);
    }

    /**
     * Applies both a {@link #numerify(String, FakerContext)} and a {@link #letterify(String, FakerContext)}
     * over the incoming string.
     */
    public String bothify(String string, FakerContext context) {
        return bothify(string, context, false);
    }

    /**
     * Applies both a {@link #numerify(String, FakerContext)} and a {@link #letterify(String, FakerContext, boolean)}
     * over the incoming string.
     */
    public String bothify(String input, FakerContext context, boolean isUpper) {
        return bothify(input, context, isUpper, true, true);
    }

    private String bothify(String input, FakerContext context, boolean isUpper, boolean numerify, boolean letterify) {
        final int baseChar = isUpper ? 'A' : 'a';
        boolean changed = false;
        final char[] res = input.toCharArray();
        RandomService randomService = context.getRandomService();
        for (int i = 0; i < res.length; i++) {
            switch (res[i]) {
                case '#' -> {
                    if (numerify) {
                        changed = true;
                        i += GenerationUtils.generateAndSetNumber(i, res, res[i], randomService) - 1;
                    }
                }
                case 'Ø' -> {
                    if (numerify) {
                        changed = true;
                        res[i] = DIGITS[randomService.nextInt(1, 9)];
                    }
                }
                case '?' -> {
                    if (letterify) {
                        changed = true;
                        i += GenerationUtils.generateAndSetLetters(i, res, baseChar, randomService) - 1;
                    }
                }
                default -> {
                }
            }
        }

        return changed ? String.valueOf(res) : input;
    }

    /**
     * Generates a String that matches the given regular expression.
     */
    public String regexify(String regex, FakerContext context) {
        RgxGen rgxGen = compiledRegex(regex);
        return rgxGen.generate(context.getRandomService().getRandomInternal());
    }

    private static RgxGen compiledRegex(String regex) {
        if (regex.length() > MAX_CACHED_REGEX_LENGTH) {
            return RgxGen.parse(regex);
        }
        CompiledRegex[] cache = REGEX_CACHE.get();
        int slot = Math.floorMod(regex.hashCode(), cache.length);
        CompiledRegex compiled = cache[slot];
        if (compiled == null || !regex.equals(compiled.regex())) {
            compiled = new CompiledRegex(regex, RgxGen.parse(regex));
            cache[slot] = compiled;
        }
        return compiled.generator();
    }

    /**
     * Generates a String by example. The output string will have the same pattern as the input string.
     */
    public @Nullable String examplify(@Nullable String example, FakerContext context) {
        if (example == null) {
            return null;
        }
        final char[] chars = example.toCharArray();

        for (int i = 0; i < chars.length; i++) {
            if (Character.isLetter(chars[i])) {
                chars[i] = letterify("?", context, Character.isUpperCase(chars[i])).charAt(0);
            } else if (Character.isDigit(chars[i])) {
                chars[i] = DIGITS[context.getRandomService().nextInt(10)];
            }
        }

        return String.valueOf(chars);

    }

    /**
     * Returns a string with the '?' characters in the parameter replaced with random alphabetic
     * characters.
     * <p>
     * For example, the string "12??34" could be replaced with a string like "12AB34".
     */
    public String letterify(String letterString, FakerContext context) {
        return this.letterify(letterString, context, false);
    }

    /**
     * Returns a string with the '?' characters in the parameter replaced with random alphabetic
     * characters.
     * <p>
     * For example, the string "12??34" could be replaced with a string like "12AB34".
     */
    public String letterify(String letterString, FakerContext context, boolean isUpper) {
        return bothify(letterString, context, isUpper, false, true);
    }

    /**
     * Returns a string with the char2replace characters in the parameter replaced with random alphabetic
     * characters from options
     */
    public String templatify(String letterString, char char2replace, FakerContext context, String... options) {
        return templatify(letterString, Map.of(char2replace, options), context);
    }

    /**
     * Returns a string with the optionsMap.getKeys() characters in the parameter replaced with random alphabetic
     * characters from corresponding optionsMap.values()
     */
    public String templatify(String letterString, Map<Character, String[]> optionsMap, FakerContext context) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < letterString.length(); i++) {
            final char key = letterString.charAt(i);
            if (optionsMap.containsKey(key)) {
                final String[] options = optionsMap.get(key);
                requireNonNull(options, "Array with available options should be non null");
                sb.append(options[context.getRandomService().nextInt(options.length)]);
            } else {
                sb.append(key);
            }
        }
        return sb.toString();
    }

    /**
     * Resolves a key to a method on an object or throws an exception.
     * <p>
     * #{hello} with result in a method call to current.hello();
     * <p>
     * #{Person.hello_someone} will result in a method call to person.helloSomeone();
     */
    public String resolve(String key, Object current, BaseFaker root, FakerContext context) {
        return resolveWithDefaultMessage(key, current, root, context);
    }

    public String resolve(String key, AbstractProvider<?> provider, FakerContext context) {
        return resolveWithDefaultMessage(key, provider, provider.getFaker(), context);
    }

    private String resolveWithDefaultMessage(String key, Object current, @Nullable ProviderRegistration root, FakerContext context) {
        String resolved = resolveKey(key, current, root, context);
        if (resolved == null) {
            throw new IllegalArgumentException(key + " resulted in null expression");
        }
        return resolved;
    }

    /**
     * Resolves a key to a method on an object or throws an exception with specified message.
     * <p>
     * #{hello} with result in a method call to current.hello();
     * <p>
     * #{Person.hello_someone} will result in a method call to person.helloSomeone();
     */
    public String resolve(String key, Object current, @Nullable ProviderRegistration root, Supplier<String> exceptionMessage, FakerContext context) {
        String resolved = resolveKey(key, current, root, context);
        if (resolved == null) {
            throw new IllegalArgumentException(exceptionMessage.get());
        }
        return resolved;
    }

    // fully resolved value of key, or null if the key has none
    private @Nullable String resolveKey(String key, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
        if (root != null) {
            return fetchResolved(key, context, current, root);
        }
        String expression = fetchExpression(key, context);
        return expression == null ? null : resolveExpression(expression, current, root, context);
    }

    private @Nullable String fetchExpression(String key, FakerContext context) {
        LocaleData data = localeData;
        List<SingletonLocale> chain = context.getLocaleChain();
        LocaleLookup lookup = data.lookup(chain);
        String cached = lookup.expressions.get(key);
        if (cached != null) {
            return cached;
        }
        Object value = fetchObject(key, data, chain, lookup);
        if (value instanceof WeightedYamlValues) {
            return asString(value, context, null);
        }
        return lookup.expressions.computeIfAbsent(key, ignored -> asString(value, context, null));
    }

    /**
     * Resolves an expression using the current faker.
     */
    public String expression(String expression, BaseFaker faker, FakerContext context) {
        return expression(expression, null, faker, context);
    }

    private String expression(String expression, @Nullable Object current, ProviderRegistration root, FakerContext context) {
        if (!expression.contains("}") && expression.contains("#{")) {
            splitExpressions(expression, expression.length()); // throws, since there is no closing brace
        }
        return resolveExpression(expression, current, root, context);
    }

    /**
     * Resolves an expression in file using the current faker.
     */
    public String fileExpression(Path path, BaseFaker faker, FakerContext context) {
        try {
            return Files.readAllLines(path)
                .stream().map(t -> expression(t, faker, context))
                .collect(Collectors.joining(System.lineSeparator()));
        } catch (IOException e) {
            throw new RuntimeException("Failed to read \"%s\"".formatted(path), e);
        }
    }

    /**
     * Generates csv based on input column expressions and number of lines.
     * This method uses default separator, quote and always prints header.
     */
    public String csv(int limit, String... columnExpressions) {
        return csv(CsvTransformer.DEFAULT_SEPARATOR, CsvTransformer.DEFAULT_QUOTE, true, limit, columnExpressions);
    }

    /**
     * Generates csv based on input.
     */
    public String csv(String delimiter, char quote, boolean withHeader, int limit, String... columnExpressions) {
        return csv(delimiter, quote, withHeader, limit, UnaryOperator.identity(), columnExpressions);
    }

    /**
     * Generates csv based on input. Column names and values are evaluated before they are quoted and escaped.
     */
    public String csv(String delimiter, char quote, boolean withHeader, int limit, UnaryOperator<String> evaluator, String... columnExpressions) {
        if ((columnExpressions.length & 1) == 1) {
            throw new IllegalArgumentException("Total number of column names and column values should be even (received %s columns: %s)".formatted(
                columnExpressions.length, Arrays.toString(columnExpressions)));
        }
        Field<String, String>[] fields = new Field[columnExpressions.length >> 1];
        for (int i = 0; i < columnExpressions.length; i += 2) {
            final int index = i;
            final String name = withHeader ? evaluator.apply(columnExpressions[index]) : columnExpressions[index];
            fields[i >> 1] = Field.field(name, () -> evaluator.apply(columnExpressions[index + 1]));
        }
        Schema<String, String> schema = Schema.of(fields);
        return CsvTransformer.<String>builder().separator(delimiter).quote(quote).header(withHeader)
            .build().generate(schema, limit);
    }

    /**
     * Generates json based on input.
     */
    public String json(String... fieldExpressions) {
        return json(fieldExpressions, UnaryOperator.identity());
    }

    /**
     * Generates json based on input. Field names and values are evaluated before they are escaped.
     */
    public String json(String[] fieldExpressions, UnaryOperator<String> evaluator) {
        if ((fieldExpressions.length & 1) == 1) {
            throw new IllegalArgumentException("Total number of field names and field values should be even (received %s fields: %s)".formatted(
                fieldExpressions.length, Arrays.toString(fieldExpressions)));
        }

        List<SimpleField<Object, ?>> fields = new ArrayList<>();
        for (int i = 0; i < fieldExpressions.length; i += 2) {
            final String name = evaluator.apply(fieldExpressions[i]);
            final Object value = NestedJsonExpression.of(fieldExpressions[i + 1], evaluator);
            fields.add(field(name, () -> value));
        }
        Schema<Object, ?> schema = Schema.of(fields.toArray(new SimpleField[0]));
        return JSON_TRANSFORMER.generate(schema, 1);
    }

    /**
     * Generates json based on input.
     */
    public String jsona(String... fieldExpressions) {
        return jsona(fieldExpressions, UnaryOperator.identity());
    }

    /**
     * Generates json based on input. Field names and values are evaluated before they are escaped.
     */
    public String jsona(String[] fieldExpressions, UnaryOperator<String> evaluator) {
        if (fieldExpressions.length % 3 != 0) {
            throw new IllegalArgumentException(("Total number of field names and field values should be dividable by 3 " +
                "(received %s field expressions: %s)").formatted(fieldExpressions.length, Arrays.toString(fieldExpressions)));
        }

        List<SimpleField<Object, ?>> fields = new ArrayList<>();
        for (int i = 0; i < fieldExpressions.length; i += 3) {
            final int index = i;
            final String name = evaluator.apply(fieldExpressions[index + 1]);
            if (fieldExpressions[i] != null && Integer.parseInt(fieldExpressions[index]) > 0) {
                Object[] objects = new Object[Integer.parseInt(fieldExpressions[index])];
                Arrays.setAll(objects, ignored -> NestedJsonExpression.of(fieldExpressions[index + 2], evaluator));
                fields.add(field(name, () -> objects));
            } else {
                final Object value = NestedJsonExpression.of(fieldExpressions[index + 2], evaluator);
                fields.add(field(name, () -> value));
            }
        }
        Schema<Object, ?> schema = Schema.of(fields.toArray(new SimpleField[0]));
        return JSON_TRANSFORMER.generate(schema, 1);
    }

    /**
     * processes expression in the style #{X.y} using the current objects as the 'current' location
     * within the yml file (or the {@link BaseFaker} object hierarchy as it were).
     * <p>
     * #{Address.streetName} would get resolved to {@link BaseFaker#address()}'s {@link Address#streetName()}
     * #{address.street} would get resolved to the YAML like locale: faker: address: street:
     * Combinations are supported as well: "#{x} #{y}"
     * <p>
     * Recursive templates are supported.  if "#{x}" resolves to "#{Address.streetName}" then "#{x}" resolves to
     * {@link BaseFaker#address()}'s {@link Address#streetName()}.
     */
    protected String resolveExpression(String expression, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
        // indexOf(<String>) is faster than indexOf(<char>) since it has jvm intrinsic
        if (!expression.contains("}")) {
            return expression;
        }
        final int expressionLength = expression.length();
        final String[] expressions = splitExpressions(expression, expressionLength);
        if (expressions.length == 2 && expressions[0].isEmpty()) {
            return resolveDirective(expressions[1], current, root, context);
        }
        final StringBuilder result = new StringBuilder(expressionLength);
        for (int i = 0; i < expressions.length; i++) {
            // odd are expressions, even are not expressions, just strings
            final String expr = expressions[i];
            if ((i & 1) == 0) {
                if (!expr.isEmpty()) {
                    result.append(expr);
                }
                continue;
            }
            result.append(resolveDirective(expr, current, root, context));
        }
        return result.toString();
    }

    private String resolveDirective(String expression, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
        SingletonLocale locale = context.getSingletonLocale();
        LocaleData data = localeData;
        RegExpContext cached = data.resolvers.get(expression);
        ValueResolver resolver = cached != null && cached.matches(current, root, context, locale) ? cached.resolver() : null;
        Object value = resolver == null ? STALE : resolver.resolve(current, root, context);
        String resolved;
        if (value != STALE) {
            resolved = value == null ? null : finish(resolver, value, current, root, context);
        } else {
            int j = 0;
            int length = expression.length();
            while (j < length && !Character.isWhitespace(expression.charAt(j))) j++;
            String directive = expression.substring(0, j);
            while (j < length && Character.isWhitespace(expression.charAt(j))) j++;
            String arguments = j == length ? "" : expression.substring(j);
            resolved = directive.isEmpty() ? null : resExp(directive, splitArguments(arguments, expression), current, root, context, locale, expression, data);
        }
        if (resolved == null) {
            throw new RuntimeException("Unable to resolve #{" + expression + "} directive for FakerContext " + context + ".");
        }
        return resolved;
    }

    // values of a resolved() resolver are final; other values may still hold #{...}
    private String finish(ValueResolver resolver, Object value, @Nullable Object current,
                          @Nullable ProviderRegistration root, FakerContext context) {
        return resolver.resolved()
            ? (String) value
            : resolveExpression(WordUtils.asText(value), current, root, context);
    }

    private String[] splitArguments(String arguments, String expression) {
        final int length;
        if (arguments == null || (length = arguments.length()) == 0) {
            return EMPTY_ARRAY;
        }
        return cached(ARGS_2_SPLITTED_ARGS, arguments, (__) -> {
            List<String> result = new ArrayList<>();
            int start = 0;
            boolean argsStarted = false;
            boolean argExpected = true;
            for (int i = 0; i < length; i++) {
                if (argsStarted) {
                    int cnt = 0;
                    while (i < length && arguments.charAt(i) == '\'') {
                        cnt++;
                        i++;
                    }
                    if ((cnt & 1) == 1) {
                        result.add(arguments.substring(start, i - 1).replace("''", "'"));
                        argsStarted = false;
                        i--; // the character after the closing quote is not checked yet
                    }
                } else {
                    final char c = arguments.charAt(i);
                    if (c == '\'' && argExpected) {
                        argsStarted = true;
                        argExpected = false;
                        start = i + 1;
                    } else if (c == ',' && !argExpected) {
                        argExpected = true;
                    } else if (!Character.isWhitespace(c)) {
                        throw new IllegalArgumentException("Arguments must be in single quotes and separated by a comma: #{" + expression + "}");
                    }
                }
            }
            if (argsStarted || argExpected) {
                throw new IllegalArgumentException("Arguments must be in single quotes and separated by a comma: #{" + expression + "}");
            }
            return result.toArray(EMPTY_ARRAY);
        });
    }

    private String[] splitExpressions(String expression, int length) {
        return cached(SPLIT_EXPRESSIONS, expression, (__) -> parseExpressions(expression, length));
    }

    /**
     * The accessor cache keeps the arguments and their coerced values, so large arguments are not cached.
     */
    static boolean isCacheable(String methodName, String[] args) {
        long length = methodName.length();
        for (String arg : args) {
            length += arg.length();
            if (length > MAX_CACHED_KEY_LENGTH) {
                return false;
            }
        }
        return length <= MAX_CACHED_KEY_LENGTH;
    }

    static boolean isLoadedBySameOrChildLoader(Class<?> clazz) {
        ClassLoader own = FakeValuesService.class.getClassLoader();
        if (own == null) {
            return true;
        }
        for (ClassLoader loader = clazz.getClassLoader(); loader != null; loader = loader.getParent()) {
            if (loader == own) {
                return true;
            }
        }
        return false;
    }

    private static <V> V cached(BoundedCache<String, V> cache, String key, Function<String, V> compute) {
        return key.length() > MAX_CACHED_KEY_LENGTH ? compute.apply(key) : cache.computeIfAbsent(key, compute);
    }

    private static String[] parseExpressions(String expression, int length) {
        int cnt = 0;
        for (int i = 0; i < length; i++) {
            if (expression.charAt(i) == '}') {
                cnt++;
            }
        }
        List<String> list = new ArrayList<>((cnt << 1) + 1);
        boolean isExpression = false;
        int start = 0;
        int quoteCnt = 0;
        for (int i = 0; i < length; i++) {
            final char c = expression.charAt(i);
            if (isExpression) {
                if (c == '}' && (quoteCnt & 1) == 0) {
                    list.add(expression.substring(start, i).strip());
                    start = i + 1;
                    isExpression = false;
                } else if (c == '\'') {
                    quoteCnt++;
                }
            } else if (i < length - 1 && c == '#' && expression.charAt(i + 1) == '{') {
                list.add(expression.substring(start, i));
                isExpression = true;
                start = i + 2;
                i++;
            }
        }
        // with a brace inside an unclosed quote, the quote is reported when the arguments are split
        if (isExpression && ((quoteCnt & 1) == 0 || expression.indexOf('}', start) < 0)) {
            throw new IllegalArgumentException("Missing closing brace: " + expression);
        }
        if (start < length) {
            list.add(expression.substring(start));
        }
        return list.toArray(EMPTY_ARRAY);
    }

    private @Nullable String resExp(String directive, String[] args, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context,
                          SingletonLocale locale, String expr, LocaleData data) {
        List<ValueResolver> res = resolveExpression(directive, args, current, root, context);
        LOG.fine(() -> "resExp(%s [%s]) current: %s, root: %s, context: %s, expr: %s -> res: %s".formatted(directive, Arrays.toString(args), current, root, context, expr, res));
        for (ValueResolver resolver : res) {
            Object value = resolver.resolve(current, root, context);
            if (value != null) {
                // if null, an older entry stays: it may still serve another faker
                ValueResolver cached = resolver.cached();
                if (cached != null) {
                    data.cacheResolver(expr, RegExpContext.of(current, root, context, locale, cached));
                }
                return finish(resolver, value, current, root, context);
            }
        }
        return null;
    }

    /**
     * Search Order
     * <ul>
     *  <li>Search for methods on the current object</li>
     *  <li>local keys in Yaml File</li>
     *  <li>Search for methods on faker child objects</li>
     *   <li>Search for keys in yaml file by transforming object reference to yaml reference</li>
     * </ul>
     */
    private List<ValueResolver> resolveExpression(String directive, String[] args, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
        final int dotIndex = getDotIndex(directive);

        List<ValueResolver> res = new ArrayList<>();
        if (args.length == 0) {
            // resolve method references on CURRENT object like #{number_between '1','10'} on Number or
            // #{ssn_valid} on IdNumber
            if (dotIndex == -1) {
                if (current instanceof AbstractProvider<?> provider) {
                    final Method method = BaseFaker.getMethod(provider, directive);
                    if (method != null) {
                        res.add(new MethodAndCoercedArgsResolver(new MethodAndCoercedArgs(method, args), current));
                        return res;
                    }
                }
                res.add(resolveFromMethodOn(current, directive, args));
            }
            if (dotIndex > 0 && root != null) {
                String providerClassName = directive.substring(0, dotIndex);
                String methodName = directive.substring(dotIndex + 1);
                AbstractProvider<?> ap = root.getProvider(providerClassName);
                Method method = ap == null ? null : ObjectMethods.getMethodByName(ap, methodName);
                if (method != null) {
                    res.add(new MethodAndCoercedArgsResolver(new MethodAndCoercedArgs(method, args), ap));
                    return res;
                }
            }
        }
        final String simpleDirective = (dotIndex >= 0 || current == null)
            ? directive
            : classNameToYamlName(current) + "." + directive;
        // simple fetch of a value from the yaml file. the directive may have been mutated
        // such that if the current yml object is car: and directive is #{wheel} then
        // car.wheel will be looked up in the YAML file.
        // It's only "simple" if there aren't args
        if (args.length == 0) {
            res.add(new SafeFetchResolver(this, simpleDirective));
        }

        // resolve method references on faker object like #{regexify '[a-z]'}
        if (dotIndex == -1 && root != null) {
            MethodAndCoercedArgs accessor = retrieveMethodAccessor(root, directive, args);
            ValueResolver format = resolveFormat(accessor);
            res.add(format == null ? resolveFromMethodOn(root, accessor) : format);
        }

        // Resolve Faker Object method references like #{ClassName.method_name}
        if (dotIndex >= 0 && root != null) {
            res.add(resolveFakerObjectAndMethod(root, directive, dotIndex, args));
        }

        // last ditch effort.  Due to Ruby's dynamic nature, something like 'Address.street_title' will resolve
        // because 'street_title' is a dynamic method on the Address object.  We can't do this in Java so we go
        // through the normal resolution above, but if we will can't resolve it, we once again do a 'safeFetch' as we
        // did first, but FIRST we change the Object reference Class.method_name with a yml style internal reference ->
        // class.method_name (lowercase)
        if (dotIndex >= 0) {
            final String key = javaNameToYamlName(simpleDirective);
            res.add(new SafeFetchResolver(this, key));
        }

        return res;
    }


    // csv, json and jsona evaluate their arguments themselves, so they need the current object; null for other directives
    private @Nullable ValueResolver resolveFormat(@Nullable MethodAndCoercedArgs accessor) {
        if (accessor == null || accessor.method().getDeclaringClass() != BaseFaker.class) {
            return null;
        }
        Object[] coerced = accessor.coerced();
        return switch (accessor.method().getName()) {
            case "json" -> new FormatResolver(this, evaluator -> json((String[]) coerced[0], evaluator));
            case "jsona" -> new FormatResolver(this, evaluator -> jsona((String[]) coerced[0], evaluator));
            case "csv" -> new FormatResolver(this, coerced.length == 2
                ? evaluator -> csv(CsvTransformer.DEFAULT_SEPARATOR, CsvTransformer.DEFAULT_QUOTE, true, (int) coerced[0], evaluator, (String[]) coerced[1])
                : evaluator -> csv(evaluator.apply((String) coerced[0]), (char) coerced[1], (boolean) coerced[2], (int) coerced[3], evaluator, (String[]) coerced[4]));
            default -> null;
        };
    }

    /**
     * @param expression input expression
     * @return true if s is non-null and is a slash delimited regex (ex. {@code /[ab]/})
     */
    private boolean isSlashDelimitedRegex(String expression) {
        return expression != null && expression.length() > 1 && expression.startsWith("/") && expression.endsWith("/");
    }

    /**
     * Given a {@code slashDelimitedRegex} such as {@code /[ab]/}, removes the slashes and returns only {@code [ab]}
     *
     * @param slashDelimitedRegex a non null slash delimited regex (ex. {@code /[ab]/})
     * @return the regex without the slashes (ex. {@code [ab]})
     */
    private String trimRegexSlashes(String slashDelimitedRegex) {
        return slashDelimitedRegex.substring(1, slashDelimitedRegex.length() - 1);
    }

    private int getDotIndex(String directive) {
        // indexOf(<String>) is faster than indexOf(<char>) since it has jvm intrinsic
        return directive.indexOf(".");
    }

    /**
     * @return a yaml style name from the classname of the supplied object (PhoneNumber => phone_number)
     */
    private String classNameToYamlName(Object current) {
        return javaNameToYamlName(current.getClass().getSimpleName());
    }

    /**
     * @return a yaml style name like 'phone_number' from a java style name like 'PhoneNumber'
     */
    private String javaNameToYamlName(String expression) {
        return cached(NAME_2_YAML, expression, (__) -> {

            final int length = expression.length();
            final boolean firstLetterUpperCase = length > 0 && Character.isUpperCase(expression.charAt(0));
            int cnt = firstLetterUpperCase ? 1 : 0;
            for (int i = 1; i < length; i++) {
                if (Character.isUpperCase(expression.charAt(i))) {
                    cnt++;
                }
            }
            if (cnt == 0) {
                return expression;
            }
            final char[] res = new char[length + (firstLetterUpperCase ? cnt - 1 : cnt)];
            int pos = 0;
            for (int i = 0; i < length; i++) {
                final char c = expression.charAt(i);
                if (cnt > 0) {
                    if (Character.isUpperCase(c)) {
                        if (pos > 0) {
                            res[pos++] = '_';
                        }
                        res[pos++] = Character.toLowerCase(c);
                        cnt--;
                    } else {
                        res[pos++] = c;
                    }
                } else {
                    res[pos++] = c;
                }
            }
            return new String(res);
        });
    }


    /**
     * Given a directive like 'firstName', attempts to resolve it to a method.  For example if obj is an instance of
     * {@link Name} then this method would return {@link Name#firstName()}.  Returns {@link #NULL_VALUE} if the directive
     * is nested (i.e. has a '.') or the method doesn't exist on the <em>obj</em> object.
     */
    private ValueResolver resolveFromMethodOn(@Nullable Object obj, String directive, String[] args) {
        return obj == null ? NULL_VALUE : resolveFromMethodOn(obj, retrieveMethodAccessor(obj, directive, args));
    }

    private ValueResolver resolveFromMethodOn(Object obj, @Nullable MethodAndCoercedArgs accessor) {
        if (accessor == null) {
            return NULL_VALUE;
        }
        // #{name} is only a provider, without a method to call
        final boolean isProvider = obj instanceof ProviderRegistration
            && AbstractProvider.class.isAssignableFrom(accessor.method().getReturnType());
        return isProvider ? NULL_VALUE : new MethodAndCoercedArgsResolver(accessor, obj);
    }

    /**
     * Accepts a {@link BaseFaker} instance and a name.firstName style 'key' which is resolved to the return value of:
     * {@link BaseFaker#name()}'s {@link Name#firstName()} method.
     *
     * @throws RuntimeException if there's a problem invoking the method, or it doesn't exist.
     */
    private ValueResolver resolveFakerObjectAndMethod(ProviderRegistration faker, String key, int dotIndex, String[] args) {
        final String[] classAndMethod;
        if (dotIndex == -1) {
            classAndMethod = new String[]{key};
        } else {
            classAndMethod = new String[]{key.substring(0, dotIndex), dotIndex == key.length() - 1 ? "" : key.substring(dotIndex + 1)};
        }

        try {
            String fakerMethodName = removeUnderscoreChars(classAndMethod[0]);
            final MethodAndCoercedArgs fakerAccessor = retrieveMethodAccessor(faker, fakerMethodName, EMPTY_ARRAY);
            if (fakerAccessor == null) {
                LOG.fine(() -> "Can't find top level faker object named " + fakerMethodName + ".");
                return NULL_VALUE;
            }
            Object objectWithMethodToInvoke = fakerAccessor.invoke(faker);
            String nestedMethodName = removeUnderscoreChars(classAndMethod[1]);
            final MethodAndCoercedArgs accessor = retrieveMethodAccessor(objectWithMethodToInvoke, nestedMethodName, args);
            if (accessor == null) {
                return NULL_VALUE;
            }

            // doWith can replace the result of random(), so it is taken on each call; other getters keep their own target
            if (fakerAccessor.method().getName().equals("random") && accessor.method().getDeclaringClass() == RandomService.class) {
                return (current, root, context) -> MethodAndCoercedArgsResolver.invokeAndToString(accessor, root.random());
            }
            return new MethodAndCoercedArgsResolver(accessor, objectWithMethodToInvoke);
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new RuntimeException("Failed to resolve faker object and method for %s (dotIndex=%s, args=%s)"
                .formatted(key, dotIndex, Arrays.toString(args)), e);
        }
    }

    private MethodAndCoercedArgs retrieveMethodAccessor(Object object, String methodName, String[] args) {
        Class<?> clazz = object.getClass();

        var cache = isCacheable(methodName, args) ? CLASS_2_METHOD_ACCESSORS.get(clazz) : null;
        MethodAndCoercedArgs accessor = cache == null
            ? accessor(clazz, methodName, args)
            : cache.computeIfAbsent(new MethodCall(methodName, args), (__) -> accessor(clazz, methodName, args));
        if (accessor == null) {
            LOG.fine(() -> "Can't find method on %s called %s.".formatted(object.getClass().getSimpleName(), methodName));
        }
        return accessor;
    }

    /**
     * Find an accessor by name ignoring case.
     */
    private MethodAndCoercedArgs accessor(Class<?> clazz, final String accessorName, String[] args) {
        LOG.fine(() -> "Find accessor named %s on %s with args %s".formatted(accessorName, clazz.getSimpleName(), Arrays.toString(args)));
        String name = removeUnderscoreChars(accessorName);

        Collection<Method> methods = CLASS_2_METHODS_CACHE.get(clazz).getOrDefault(name, List.of());
        if (methods.isEmpty()) {
            LOG.fine(() -> "Didn't find accessor named %s on %s with args %s".formatted(accessorName, clazz.getSimpleName(), Arrays.toString(args)));
            return null;
        }
        LOG.fine(() -> "Found accessor named %s on %s in cache: %s".formatted(accessorName, clazz.getSimpleName(), methods));

        MethodAndCoercedArgs selected = selectAccessor(methods, args);
        if (selected == null) {
            LOG.fine(() -> "Didn't find accessor named %s on %s with args %s (methods=%s)".formatted(accessorName, clazz.getSimpleName(), Arrays.toString(args), methods));
        }
        return selected;
    }

    @Nullable
    MethodAndCoercedArgs selectAccessor(Collection<Method> methods, String[] args) {
        List<MethodAndCoercedArgs> applicable = new ArrayList<>(methods.size());
        for (Method method : methods) {
            int parameterCount = method.getParameterCount();
            // A varargs method also accepts zero values for its varargs parameter
            if (parameterCount == args.length || method.isVarArgs() && args.length >= parameterCount - 1) {
                Object[] coerced = parameterCount == 0 ? EMPTY_ARRAY : coerceArguments(method, args);
                if (coerced != null) {
                    applicable.add(new MethodAndCoercedArgs(method, coerced));
                }
            }
        }
        if (applicable.size() < 2) {
            return applicable.isEmpty() ? null : applicable.get(0);
        }
        // At each position, discard less specific types across all remaining candidates before considering the next
        // argument. Mixing arity and specificity in a pairwise comparison can make the preference cyclic.
        List<MethodAndCoercedArgs> candidates = applicable;
        for (int i = 0; i < args.length && candidates.size() > 1; i++) {
            int position = i;
            var remaining = candidates;
            candidates = remaining.stream().filter(candidate -> {
                Class<?> type = parameterTypeAt(candidate.method(), position);
                return remaining.stream().noneMatch(other -> moreSpecific(parameterTypeAt(other.method(), position), type));
            }).toList();
        }
        return candidates.stream().min(Comparator
            .<MethodAndCoercedArgs>comparingInt(candidate -> fixedParameterCount(candidate.method())).reversed()
            .thenComparing(candidate -> candidate.method().isVarArgs())
            // Only keeps the choice deterministic for overloads that are equally specific
            .thenComparing(candidate -> candidate.method().toString())).orElse(null);
    }

    private static int fixedParameterCount(Method method) {
        return method.getParameterCount() - (method.isVarArgs() ? 1 : 0);
    }

    private static Class<?> parameterTypeAt(Method method, int position) {
        Class<?>[] parameters = method.getParameterTypes();
        if (method.isVarArgs() && position >= parameters.length - 1) {
            return parameters[parameters.length - 1].getComponentType();
        }
        return parameters[position];
    }

    /**
     * Whether {@code candidate} is a strictly more specific parameter type than {@code other}.
     * <ul>
     *     <li>numeric primitives and their wrappers are ranked by {@link #NUMERIC_PRIMITIVES};</li>
     *     <li>{@code char} and {@code boolean} (and their wrappers) rank after the numeric types and are not ranked
     *     against each other;</li>
     *     <li>a primitive beats its own wrapper;</li>
     *     <li>a primitive or a wrapper beats any other reference type;</li>
     *     <li>an enum beats the string types it could also be parsed from;</li>
     *     <li>otherwise a subtype beats its supertypes.</li>
     * </ul>
     * No other reference type beats a primitive or a wrapper, so the relation stays acyclic.
     */
    private static boolean moreSpecific(Class<?> candidate, Class<?> other) {
        if (candidate == other) {
            return false;
        }
        Class<?> candidatePrimitive = wrapperToPrimitive(candidate);
        Class<?> otherPrimitive = wrapperToPrimitive(other);
        int candidateRank = primitiveRank(candidatePrimitive);
        int otherRank = primitiveRank(otherPrimitive);
        if (candidateRank >= 0 && otherRank >= 0) {
            if (candidateRank != otherRank) {
                return candidateRank < otherRank;
            }
            return candidatePrimitive == otherPrimitive && candidate.isPrimitive();
        }
        if (candidateRank >= 0) {
            return true;
        }
        if (candidate.isEnum() && other.isAssignableFrom(String.class)) {
            return true;
        }
        return other.isAssignableFrom(candidate);
    }

    private String removeUnderscoreChars(String string) {
        return cached(REMOVED_UNDERSCORE, string, (__) -> {
            // indexOf(<String>) is faster than indexOf(<char>) since it has jvm intrinsic
            if (!string.contains("_")) {
                return string.toLowerCase(ROOT);
            }
            final char[] res = string.toCharArray();
            int offset = 0;
            int length = 0;
            final int strLen = string.length();
            for (int i = strLen - 1; i >= offset; i--) {
                while (i > offset && string.charAt(i - offset) == '_') {
                    offset++;
                }
                res[i] = res[i - offset];
                if (res[i] != '_') {
                    length++;
                }
            }
            return String.valueOf(res, strLen - length, length).toLowerCase(ROOT);
        });
    }

    /**
     * Coerce arguments in <em>args</em> into the appropriate types (if possible) for the parameter arguments
     * to <em>accessor</em>.
     *
     * @return array of coerced values if successful, null otherwise
     */
    private Object[] coerceArguments(Method accessor, String[] args) {
        final int parameterCount = accessor.getParameterCount();
        final Object[] coerced = new Object[parameterCount];
        final Class<?>[] parameterTypes = accessor.getParameterTypes();
        for (int i = 0; i < parameterCount; i++) {
            final boolean isVarArg = i == parameterCount - 1 && accessor.isVarArgs();
            if (isVarArg) {
                // The varargs parameter takes all remaining arguments, possibly none
                final Class<?> componentType = parameterTypes[i].getComponentType();
                final Object values = Array.newInstance(componentType, args.length - i);
                for (int j = i; j < args.length; j++) {
                    final Object value = coerceArgument(primitiveToWrapper(componentType), args[j]);
                    if (value == COERCION_FAILED || value == null && componentType.isPrimitive()) {
                        return null;
                    }
                    Array.set(values, j - i, value);
                }
                coerced[i] = values;
            } else {
                final Object value = coerceArgument(primitiveToWrapper(parameterTypes[i]), args[i]);
                if (value == COERCION_FAILED || value == null && parameterTypes[i].isPrimitive()) {
                    return null;
                }
                coerced[i] = value;
            }
        }
        return coerced;
    }

    private static final Object COERCION_FAILED = new Object();

    /**
     * @return the argument coerced to {@code toType}, or {@link #COERCION_FAILED}
     */
    private static Object coerceArgument(Class<?> toType, String arg) {
        try {
            if (toType.isEnum()) {
                Method method = toType.getMethod("valueOf", String.class);
                return method.invoke(null, arg.substring(arg.indexOf(".") + 1));
            } else if (toType == Character.class) {
                if (arg == null) {
                    return null;
                }
                return arg.length() == 1 ? arg.charAt(0) : COERCION_FAILED;
            } else if (Boolean.class == toType) {
                return "true".equalsIgnoreCase(arg) || "false".equalsIgnoreCase(arg) ? Boolean.valueOf(arg) : COERCION_FAILED;
            } else if (Integer.class == toType) {
                return Integer.valueOf(arg);
            } else if (Long.class == toType) {
                return Long.valueOf(arg);
            } else if (Double.class == toType) {
                return Double.valueOf(arg);
            } else if (Float.class == toType) {
                return Float.valueOf(arg);
            } else if (Byte.class == toType) {
                return Byte.valueOf(arg);
            } else if (Short.class == toType) {
                return Short.valueOf(arg);
            } else if (toType == Object.class || CharSequence.class.isAssignableFrom(toType)) {
                return arg;
            } else if (BigDecimal.class.isAssignableFrom(toType)) {
                return new BigDecimal(arg);
            } else if (BigInteger.class.isAssignableFrom(toType)) {
                return new BigInteger(arg);
            } else {
                Constructor<?> ctor = CLASS_2_STRING_CONSTRUCTOR_CACHE.get(toType).orElse(null);
                if (ctor == null) {
                    LOG.fine(() -> "Unable to coerce %s to %s: no %s(String) constructor".formatted(arg, toType.getSimpleName(), toType.getSimpleName()));
                    return COERCION_FAILED;
                }
                return ctor.newInstance(arg);
            }
        } catch (InstantiationException | IllegalAccessException | IllegalArgumentException |
                 InvocationTargetException | NoSuchMethodException e) {
            Throwable cause = unwrap(e);
            Level level = cause instanceof IllegalArgumentException || cause instanceof NoSuchMethodException ? FINE : SEVERE;
            // Overload resolution tries every candidate, so failures are common: only build the message when it is logged
            final String typeName = toType.getSimpleName();
            LOG.log(level, e, () -> "Unable to coerce %s to %s via %s(String) constructor".formatted(arg, typeName, typeName));
            return COERCION_FAILED;
        }
    }

    private static final Map<Class<?>, Class<?>> PRIMITIVE_WRAPPER_MAP = new IdentityHashMap<>();

    static {
        PRIMITIVE_WRAPPER_MAP.put(Boolean.TYPE, Boolean.class);
        PRIMITIVE_WRAPPER_MAP.put(Byte.TYPE, Byte.class);
        PRIMITIVE_WRAPPER_MAP.put(Character.TYPE, Character.class);
        PRIMITIVE_WRAPPER_MAP.put(Short.TYPE, Short.class);
        PRIMITIVE_WRAPPER_MAP.put(Integer.TYPE, Integer.class);
        PRIMITIVE_WRAPPER_MAP.put(Long.TYPE, Long.class);
        PRIMITIVE_WRAPPER_MAP.put(Double.TYPE, Double.class);
        PRIMITIVE_WRAPPER_MAP.put(Float.TYPE, Float.class);
        PRIMITIVE_WRAPPER_MAP.put(Void.TYPE, Void.class);
    }

    private static final Map<Class<?>, Class<?>> WRAPPER_PRIMITIVE_MAP = new IdentityHashMap<>();

    static {
        PRIMITIVE_WRAPPER_MAP.forEach((primitive, wrapper) -> WRAPPER_PRIMITIVE_MAP.put(wrapper, primitive));
    }

    /**
     * @return the rank of a primitive type (lower is more specific), or -1 for a reference type
     */
    private static int primitiveRank(Class<?> type) {
        int numericRank = NUMERIC_PRIMITIVES.indexOf(type);
        if (numericRank >= 0) {
            return numericRank;
        }
        return type == Character.TYPE || type == Boolean.TYPE ? NUMERIC_PRIMITIVES.size() : -1;
    }

    private static Class<?> wrapperToPrimitive(Class<?> cls) {
        return WRAPPER_PRIMITIVE_MAP.getOrDefault(cls, cls);
    }

    public static Class<?> primitiveToWrapper(final Class<?> cls) {
        if (cls != null && cls.isPrimitive()) {
            return PRIMITIVE_WRAPPER_MAP.get(cls);
        }
        return cls;
    }

    /**
     * simple wrapper class around an accessor and a list of coerced arguments.
     * this is useful as we get to find the method and coerce the arguments in one
     * shot, returning both when successful.  This saves us from doing it more than once (coercing args).
     */
    record MethodAndCoercedArgs(Method method, Object[] coerced) {
        MethodAndCoercedArgs {
            requireNonNull(method, "method cannot be null");
            requireNonNull(coerced, "coerced arguments cannot be null");
        }

        private Object invoke(Object on) throws InvocationTargetException, IllegalAccessException {
            return method.invoke(on, coerced);
        }

        @Override
        public String toString() {
            return "%s[method=%s.%s(), coerced=%s]".formatted(getClass().getSimpleName(),
                method.getDeclaringClass().getSimpleName(), method.getName(), Arrays.toString(coerced));
        }
    }

    // A registration publishes its sources and fresh caches together. In-flight lookups can only update the old caches.
    private static final class LocaleData {
        private final Map<SingletonLocale, FakeValuesInterface> sources;
        private final List<SingletonLocale> primaryChain;
        private final LocaleLookup primaryLookup = new LocaleLookup();
        private final Map<List<SingletonLocale>, LocaleLookup> lookups = new ConcurrentHashMap<>();
        private final Map<String, RegExpContext> resolvers = new ConcurrentHashMap<>();
        private final Queue<String> resolverOrder = new ConcurrentLinkedQueue<>();

        private LocaleData(Map<SingletonLocale, FakeValuesInterface> sources, List<SingletonLocale> primaryChain) {
            this.sources = sources;
            this.primaryChain = List.copyOf(primaryChain);
        }

        // removes the oldest entry when the cache is full
        private void cacheResolver(String expression, RegExpContext resolver) {
            if (expression.length() <= MAX_CACHED_KEY_LENGTH && resolvers.put(expression, resolver) == null) {
                resolverOrder.add(expression);
                // checked after put, so concurrent puts cannot leave the cache over the limit
                if (resolvers.size() > MAX_CACHED_RESOLVERS) {
                    resolvers.remove(resolverOrder.remove());
                }
            }
        }

        private LocaleLookup lookup(List<SingletonLocale> chain) {
            if (chain == primaryChain || primaryChain.equals(chain)) {
                return primaryLookup;
            }
            LocaleLookup result = lookups.get(chain);
            return result == null ? lookups.computeIfAbsent(List.copyOf(chain), ignored -> new LocaleLookup()) : result;
        }
    }

    // A list whose items only refer to plain lists; get/size expose the original items.
    private static final class AliasValues extends AbstractList<Object> {
        private final List<?> values;
        private final String[][] targets;
        private final String prefix;
        private final List<String> methods;
        private @Nullable AliasCheck check;

        private AliasValues(List<?> values, String[][] targets, String prefix, String[] methods) {
            this.values = values;
            this.targets = targets;
            this.prefix = prefix;
            this.methods = List.of(methods);
        }

        // Only pick directly for methods that just resolve their own key; others transform the value or are overridden.
        // Checked again for another current, e.g. root.name() switched to a Name subclass; same key as resolver cache.
        private boolean canPick(@Nullable Object current, ProviderRegistration root) {
            AliasCheck last = check;
            if (last == null || !holds(last.current(), current) || !holds(last.root(), root)) {
                @Nullable AbstractProvider<?> ap = root.getProvider(prefix);
                // e.g. root.name() returns another faker's Name: its methods read that faker's YAML, not root's
                boolean allowed = ap != null && ap.getFaker() == root
                    && CLASS_2_PLAIN_LOOKUPS.get(ap.getClass()).containsAll(methods);
                last = new AliasCheck(weak(current), new WeakReference<>(root), allowed);
                check = last;
            }
            return last.allowed();
        }

        // Same random calls as resolving the reference: pick an item, then a value of its list.
        private String pick(FakerContext context) {
            String[] target = pick(targets, context);
            return pick(target, context);
        }

        private static <T> T pick(T[] array, FakerContext context) {
            return array.length == 1 ? array[0] : array[context.getRandomService().nextInt(array.length)];
        }

        @Override
        public Object get(int index) {
            return values.get(index);
        }

        @Override
        public int size() {
            return values.size();
        }
    }

    private record AliasCheck(@Nullable WeakReference<Object> current, WeakReference<ProviderRegistration> root,
                              boolean allowed) {
    }

    private static final class LocaleLookup {
        private final Map<String, Object> values = MAP_STRING_OBJECT_SUPPLIER.get();
        private final Map<String, String> expressions = MAP_STRING_STRING_SUPPLIER.get();
    }

    // Caches outlive the caller, so they hold its objects weakly: a shared service must not keep a Faker reachable.
    private record RegExpContext(@Nullable WeakReference<Object> current, @Nullable WeakReference<ProviderRegistration> root,
                                 WeakReference<FakerContext> context, SingletonLocale locale, ValueResolver resolver) {

        private static RegExpContext of(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context,
                                        SingletonLocale locale, ValueResolver resolver) {
            return new RegExpContext(weak(current), weak(root), new WeakReference<>(context), locale, resolver);
        }

        private boolean matches(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context,
                                SingletonLocale locale) {
            return holds(this.current, current) && holds(this.root, root) && holds(this.context, context) && this.locale == locale;
        }
    }

    private static <T> @Nullable WeakReference<T> weak(@Nullable T object) {
        return object == null ? null : new WeakReference<>(object);
    }

    // a cleared reference matches no object, not even null
    private static <T> boolean holds(@Nullable WeakReference<T> reference, @Nullable T object) {
        return reference == null ? object == null : object != null && reference.refersTo(object);
    }

    /**
     * A cache key for a method name and its arguments, compared by content rather than by array identity.
     */
    private static final class MethodCall {
        private final String methodName;
        private final String[] args;
        private final int hash;

        private MethodCall(String methodName, String[] args) {
            this.methodName = methodName;
            this.args = args;
            this.hash = 31 * methodName.hashCode() + Arrays.hashCode(args);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof MethodCall that && hash == that.hash
                && methodName.equals(that.methodName) && Arrays.equals(args, that.args);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private record CompiledRegex(String regex, RgxGen generator) {
    }

    private interface ValueResolver {
        // STALE if the object a cached resolver calls was collected
        @Nullable
        Object resolve(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context);

        // whether resolve() returns a String with no #{...} left to resolve
        default boolean resolved() {
            return false;
        }

        // the copy kept in the resolver cache, null if it must not be cached
        default @Nullable ValueResolver cached() {
            return this;
        }
    }

    private static final Object STALE = new Object();

    // The faker or provider a cached resolver calls, held weakly.
    private static final class WeakTarget extends WeakReference<Object> {
        private WeakTarget(Object target) {
            super(target);
        }
    }

    private static @Nullable Object targetOf(Object target) {
        return target instanceof WeakTarget weak ? weak.get() : target;
    }

    private static final ValueResolver NULL_VALUE = (current, root, context) -> null;

    private record MethodAndCoercedArgsResolver(MethodAndCoercedArgs accessor, Object obj) implements ValueResolver {
        @Override
        public Object resolve(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
            Object on = targetOf(obj);
            return on == null ? STALE : invokeAndToString(accessor, on);
        }

        // Only fakers and providers are cached: other objects may be temporary, e.g. the String in #{toString.length}.
        // A provider created on each call is reused until GC.
        @Override
        public @Nullable ValueResolver cached() {
            return obj instanceof AbstractProvider<?> || obj instanceof ProviderRegistration
                ? new MethodAndCoercedArgsResolver(accessor, new WeakTarget(obj)) : null;
        }

        private static Object invokeAndToString(MethodAndCoercedArgs accessor, Object objectWithMethodToInvoke) {
            try {
                return accessor.invoke(objectWithMethodToInvoke);
            } catch (InvocationTargetException | IllegalAccessException e) {
                throw new RuntimeException("Failed to invoke %s on %s".formatted(accessor, objectWithMethodToInvoke), unwrap(e));
            }
        }
    }

    private record FormatResolver(FakeValuesService service, Function<UnaryOperator<String>, String> format) implements ValueResolver {
        @Override
        public Object resolve(@Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
            return format.apply(value -> service.expression(value, current, root, context));
        }

        @Override
        public boolean resolved() {
            return true;
        }
    }

    private static Throwable unwrap(Throwable e) {
        return e instanceof InvocationTargetException reflection ? unwrap(reflection.getTargetException()) : e;
    }
}
