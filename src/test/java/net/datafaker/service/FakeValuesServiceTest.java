package net.datafaker.service;

import net.datafaker.Faker;
import net.datafaker.annotations.PlainLookup;
import net.datafaker.internal.helper.SingletonLocale;
import net.datafaker.providers.base.AbstractProvider;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.BaseProviders;
import net.datafaker.providers.base.Name;
import net.datafaker.providers.base.ProviderRegistration;
import org.apache.commons.validator.routines.checkdigit.LuhnCheckDigit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.HOURS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class FakeValuesServiceTest {

    private final Faker faker = spy(new Faker(new Locale("test")));
    private final FakerContext context = faker.getContext();
    private final FakeValuesService fakeValuesService = new FakeValuesService();

    @BeforeEach
    final void before() {
        fakeValuesService.updateFakeValuesInterfaceMap(context.getLocaleChain());
    }

    @Test
    void fetchStringShouldReturnValue() {
        assertThat(fakeValuesService.fetchString("property.dummy", context)).isIn("x", "y", "z");
    }

    @Test
    void fetchShouldReturnValue() {
        assertThat(fakeValuesService.fetch("property.dummy", context)).isIn("x", "y", "z");
    }

    @Test
    void fetchObjectShouldReturnValue() {
        List<String> dummy = fakeValuesService.fetchObject("property.dummy", context);
        assertThat(dummy).isEqualTo(List.of("x", "y", "z"));
    }

    @Test
    void safeFetchShouldReturnValueInList() {
        assertThat(fakeValuesService.safeFetch("property.dummy", context, null)).isIn("x", "y", "z");
    }

    @Test
    void safeFetchShouldReturnSimpleList() {
        assertThat(fakeValuesService.safeFetch("property.simple", context, null)).isEqualTo("hello");
    }

    @Test
    void safeFetchShouldReturnEmptyStringWhenPropertyDoesntExist() {
        assertThat(fakeValuesService.safeFetch("property.dummy2", context, "")).isEmpty();
    }

    @Test
    void bothify2Args() {
        DummyService dummy = new DummyService();

        BaseFaker f = new BaseFaker();

        String value = fakeValuesService.resolve("property.bothify_2", dummy, f, context);
        assertThat(value).matches("[A-Z]{2}\\d{2}");
    }

    @Test
    void regexifyDirective() {
        DummyService dummy = new DummyService();

        String value = fakeValuesService.resolve("property.regexify1", dummy, faker, context);
        assertThat(value).isIn("55", "44", "45", "54");
        verify(faker).regexify("[45]{2}");
    }

    @Test
    void regexifySlashFormatDirective() {
        DummyService dummy = new DummyService();

        String value = fakeValuesService.resolve("property.regexify_slash_format", dummy, faker, context);
        assertThat(value).isIn("55", "44", "45", "54");
        verify(faker).regexify("[45]{2}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/it's [a-z]/"})
    void customYamlWithSlashFormat(String value, @TempDir Path tempDir) throws IOException {
        Path values = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                custom_values:
                  value: "%s"
            """.formatted(value));
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, values);

        assertThat(custom.expression("#{custom_values.value}")).matches("/|it's [a-z]");
    }

    @Test
    void regexifyDirective2() {
        DummyService dummy = new DummyService();

        String value = fakeValuesService.resolve("property.regexify_cell", dummy, faker, context);
        assertThat(value).isIn("479", "459");
        verify(faker).regexify("4[57]9");
    }

    @Test
    void resolveKeyToPropertyWithAPropertyWithoutAnObject() {
        // #{hello} -> DummyService.hello

        // given
        DummyService dummy = new DummyService("Yo!");

        // when
        final String actual = fakeValuesService.resolve("property.simpleResolution", dummy, faker, context);

        // then
        assertThat(actual).isEqualTo("Yo!");
    }

    @Test
    void resolvesSameDirectiveAgainstDifferentCurrentObjects() {
        assertThat(fakeValuesService.resolve("property.simpleResolution", new DummyService("first"), faker, context))
            .isEqualTo("first");
        assertThat(fakeValuesService.resolve("property.simpleResolution", new DummyService("second"), faker, context))
            .isEqualTo("second");
    }

    @Test
    void englishYamlRegistrationDoesNotLeakBetweenFakers(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  custom_value: [custom]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        Faker defaults = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, addition);

        assertThat(custom.fakeValuesService().fetchString("name.custom_value", custom.getContext())).isEqualTo("custom");
        assertThat(defaults.fakeValuesService().fetchString("name.custom_value", defaults.getContext())).isNull();
    }

    @Test
    void customYamlNumbersAndBooleansResolveAsStrings(@TempDir Path tempDir) throws IOException {
        Path numbers = Files.writeString(tempDir.resolve("numbers.yml"), """
            en:
              faker:
                numeric_values:
                  single: 5
                  enabled: true
                  several: [7, 7]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, numbers);

        assertThat(custom.expression("#{numeric_values.single}")).isEqualTo("5");
        assertThat(custom.expression("#{numeric_values.enabled}")).isEqualTo("true");
        assertThat(custom.expression("#{numeric_values.several}")).isEqualTo("7");
        assertThat(custom.fakeValuesService().fetchString("numeric_values.several", custom.getContext())).isEqualTo("7");
    }

    @Test
    void customYamlExtendsSection(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                commerce:
                  product_name:
                    adjective: [Custom]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, addition);

        // material and product are not in the custom file, so they come from the bundled one
        assertThat(custom.commerce().productName()).startsWith("Custom ");
        // other fakers still see the bundled adjectives
        assertThat(new Faker(Locale.ENGLISH).commerce().productName()).doesNotStartWith("Custom ");
    }

    @Test
    void customYamlWithNumericKeys(@TempDir Path tempDir) throws IOException {
        Path first = Files.writeString(tempDir.resolve("first.yml"), """
            en:
              faker:
                custom_values:
                  numbers:
                    1: one
            """);
        Path second = Files.writeString(tempDir.resolve("second.yml"), """
            en:
              faker:
                custom_values:
                  numbers:
                    2: two
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, first);
        custom.addPath(Locale.ENGLISH, second);

        Object numbers = custom.fakeValuesService().fetchObject("custom_values.numbers", custom.getContext());
        assertThat(numbers).isEqualTo(Map.of(1, "one", 2, "two"));
    }

    @Test
    void customYamlWithEmptySection(@TempDir Path tempDir) throws IOException {
        String yaml = """
            en:
              faker:
                custom_values: {}
            """;
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, Files.writeString(tempDir.resolve("first.yml"), yaml));
        custom.addPath(Locale.ENGLISH, Files.writeString(tempDir.resolve("second.yml"), yaml));

        Object section = custom.fakeValuesService().fetchObject("custom_values", custom.getContext());
        assertThat(section).isEqualTo(Map.of());
    }

    @Test
    void resolvesAFetchedValueOnce(@TempDir Path tempDir) throws IOException {
        Path values = Files.writeString(tempDir.resolve("nested.yml"), """
            en:
              faker:
                custom_values:
                  outer: ["#{custom_values.inner}"]
                  inner: [done]
            """);
        List<String> resolved = new ArrayList<>();
        FakeValuesService service = new FakeValuesService() {
            @Override
            protected String resolveExpression(String expression, @Nullable Object current, @Nullable ProviderRegistration root, FakerContext context) {
                resolved.add(expression);
                return super.resolveExpression(expression, current, root, context);
            }
        };
        Faker faker = new Faker(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        faker.addPath(Locale.ENGLISH, values);
        // the first call fills the resolver cache, the second uses it
        for (int i = 0; i < 2; i++) {
            resolved.clear();
            assertThat(faker.expression("#{custom_values.outer}")).isEqualTo("done");
            assertThat(resolved).containsOnlyOnce("done");
        }
    }

    @Test
    void customYamlReplacesWarmedLocaleFallbacks(@TempDir Path tempDir) throws IOException {
        Faker german = new Faker(Locale.GERMANY);
        FakeValuesService service = german.fakeValuesService();
        FakerContext localeContext = german.getContext();
        String key = "rick_and_morty.characters";
        assertThat(german.rickAndMorty().character()).isNotBlank();
        assertThat(service.resolve(key, null, null, () -> key, localeContext)).isNotBlank();

        Path english = Files.writeString(tempDir.resolve("custom-en.yml"), """
            en:
              faker:
                rick_and_morty:
                  characters: [English override]
            """);
        german.addPath(Locale.ENGLISH, english);
        assertThat(german.rickAndMorty().character()).isEqualTo("English override");
        assertThat(service.resolve(key, null, null, () -> key, localeContext)).isEqualTo("English override");

        Path local = Files.writeString(tempDir.resolve("custom-de.yml"), """
            de:
              faker:
                rick_and_morty:
                  characters: [German override]
            """);
        german.addPath(Locale.GERMANY, local);
        assertThat(german.rickAndMorty().character()).isEqualTo("German override");
        assertThat(service.resolve(key, null, null, () -> key, localeContext)).isEqualTo("German override");
    }

    @Test
    void resolveKeyToPropertyWithAList() {
        // property.resolutionWithList -> #{hello}
        // #{hello} -> DummyService.hello
        class Property extends AbstractProvider<BaseProviders> {
            private Property(BaseProviders faker) {
                super(faker);
                ClassLoader classLoader = getClass().getClassLoader();
                URL resource = classLoader.getResource("test.yml");
                faker.addUrl(new Locale("test"), resource);
            }

            public String hello() {
                return "Yo!";
            }

            public String hello2() {
                return "Yo2!";
            }

            public String resolutionWithList() {
                return resolve("property.resolutionWithList");
            }
        }
        class PropertyFaker extends BaseFaker {
            private PropertyFaker() {
                super(new Locale("test"));
            }

            public Property property() {
                return getProvider(Property.class, Property::new);
            }
        }
        var testFaker = new PropertyFaker();
        Property provider = testFaker.getProvider("Property");
        String actual = provider.resolutionWithList();
        assertThat(actual).startsWith("Yo");
    }

    @Test
    void resolvesQualifiedDirectivesFromYamlWithoutARootFaker() {
        Faker english = new Faker(Locale.ENGLISH);
        FakeValuesService service = english.fakeValuesService();

        String name = service.resolve("name.name", null, null, () -> "name.name is missing", english.getContext());

        assertThat(name).isNotBlank().doesNotContain("#{");
    }

    @Test
    void failsOnAMissingKeyWithoutARootFaker() {
        Faker english = new Faker(Locale.ENGLISH);
        FakeValuesService service = english.fakeValuesService();

        assertThatThrownBy(() -> service.resolve("name.nothing", null, null, () -> "name.nothing is missing", english.getContext()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("name.nothing is missing");
    }

    @Test
    void onlyCachesMethodCallsWithSmallArguments() {
        assertThat(FakeValuesService.isCacheable("numerify", new String[] {"###"})).isTrue();
        assertThat(FakeValuesService.isCacheable("numerify", new String[] {"#".repeat(1016)})).isTrue();
        assertThat(FakeValuesService.isCacheable("numerify", new String[] {"#".repeat(1017)})).isFalse();
        assertThat(FakeValuesService.isCacheable("join", new String[] {"a".repeat(600), "b".repeat(600)})).isFalse();
    }

    @Test
    void resolvesMethodCallsWithLargeArguments() {
        String template = "#".repeat(5000);

        assertThat(faker.expression("#{numerify '" + template + "'}")).hasSize(5000).containsOnlyDigits();
    }

    @Test
    void retriesAnExpressionAfterArgumentCoercionFails() {
        String expression = "#{RetryProvider.retry 'ready'}";
        var retryFaker = new RetryFaker();
        assertThatThrownBy(() -> retryFaker.expression(expression)).hasMessageContaining("Unable to resolve");

        RetryArgument.accepting.set(true);
        try {
            assertThat(retryFaker.expression(expression)).isEqualTo("ready");
        } finally {
            RetryArgument.accepting.remove();
        }
    }

    public static class RetryArgument {
        private static final ThreadLocal<Boolean> accepting = ThreadLocal.withInitial(() -> false);
        private final String value;

        public RetryArgument(String value) {
            if (!accepting.get()) {
                throw new IllegalArgumentException("Not ready");
            }
            this.value = value;
        }
    }

    public static class RetryProvider extends AbstractProvider<BaseProviders> {
        RetryProvider(BaseProviders faker) {
            super(faker);
        }

        public String retry(RetryArgument argument) {
            return argument.value;
        }
    }

    public static class RetryFaker extends BaseFaker {
        public RetryProvider retryProvider() {
            return getProvider(RetryProvider.class, RetryProvider::new);
        }
    }

    @Test
    void testLocaleChain() {
        final List<SingletonLocale> chain = context.localeChain(Locale.SIMPLIFIED_CHINESE);

        assertThat(chain).map(SingletonLocale::getLocale).contains(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE, Locale.ENGLISH);
    }

    @Test
    void choosesBetweenVarargsOverloadsWithDifferentParameterCounts() {
        assertThat(new JoinerFaker().expression("#{Joiner.join 'a','b','c'}")).isEqualTo("a+b,c");
    }

    @Test
    void prefersMoreFixedParametersWhenEffectiveTypesAreTheSame() throws ReflectiveOperationException {
        Method varargsOnly = Joiner.class.getMethod("join", String[].class);
        Method firstAndVarargs = Joiner.class.getMethod("join", String.class, String[].class);
        String[] args = {"a", "b"};

        assertThat(fakeValuesService.selectAccessor(List.of(varargsOnly, firstAndVarargs), args).method()).isEqualTo(firstAndVarargs);
        assertThat(fakeValuesService.selectAccessor(List.of(firstAndVarargs, varargsOnly), args).method()).isEqualTo(firstAndVarargs);
    }

    @Test
    void aMoreSpecificSharedParameterWinsOverMoreFixedParameters() throws ReflectiveOperationException {
        Method stringFirst = Joiner.class.getMethod("join", String.class, String[].class);
        Method charSequenceFirst = Joiner.class.getMethod("join", CharSequence.class, String.class, String.class, String[].class);
        String[] args = {"a", "b", "c", "d"};

        assertThat(fakeValuesService.selectAccessor(List.of(stringFirst, charSequenceFirst), args).method()).isEqualTo(stringFirst);
        assertThat(fakeValuesService.selectAccessor(List.of(charSequenceFirst, stringFirst), args).method()).isEqualTo(stringFirst);
    }

    @Test
    void selectsTheSameOverloadForEveryOrderOfThreeApplicableMethods() throws ReflectiveOperationException {
        Method a = Joiner.class.getMethod("join", String.class, String[].class);
        Method b = Joiner.class.getMethod("join", Choice.class, String.class, String[].class);
        Method c = Joiner.class.getMethod("join", CharSequence.class, String.class, String.class, String[].class);
        String[] args = {"ON", "a", "b", "c"};

        for (List<Method> methods : List.of(List.of(a, b, c), List.of(a, c, b), List.of(b, a, c),
                                            List.of(b, c, a), List.of(c, a, b), List.of(c, b, a))) {
            assertThat(fakeValuesService.selectAccessor(methods, args).method()).isEqualTo(b);
        }
        assertThat(new JoinerFaker().expression("#{Joiner.join 'ON','a','b','c'}")).isEqualTo("ON:a:b,c");
    }

    public enum Choice {
        ON
    }

    public static class Joiner extends AbstractProvider<BaseProviders> {
        Joiner(BaseProviders faker) {
            super(faker);
        }

        public String join(String... parts) {
            return String.join(",", parts);
        }

        public String join(String first, String... rest) {
            return first + "+" + String.join(",", rest);
        }

        public String join(Choice choice, String second, String... rest) {
            return choice + ":" + second + ":" + String.join(",", rest);
        }

        public String join(CharSequence first, String second, String third, String... rest) {
            return first + "-" + second + "-" + third + "-" + String.join(",", rest);
        }
    }

    public static class JoinerFaker extends BaseFaker {
        public Joiner joiner() {
            return getProvider(Joiner.class, Joiner::new);
        }
    }

    @ParameterizedTest
    @MethodSource("equallyApplicableOverloads")
    void prefersTheNarrowerOverloadRegardlessOfOrder(Method expected, Method other, String arg) {
        String[] args = {arg};
        assertThat(fakeValuesService.selectAccessor(List.of(expected, other), args).method()).isEqualTo(expected);
        assertThat(fakeValuesService.selectAccessor(List.of(other, expected), args).method()).isEqualTo(expected);
    }

    static Stream<Arguments> equallyApplicableOverloads() throws ReflectiveOperationException {
        return Stream.of(
            Arguments.of(overload("number", Integer.class), overload("number", Double.class), "1"),
            Arguments.of(overload("number", Integer.class), overload("number", Long.class), "1"),
            Arguments.of(overload("number", Integer.class), overload("number", long.class), "1"),
            Arguments.of(overload("number", int.class), overload("number", Integer.class), "1"),
            Arguments.of(overload("number", Long.class), overload("number", double.class), "1"),
            Arguments.of(overload("choice", Choice.class), overload("choice", String.class), "ON"),
            Arguments.of(overload("choice", Choice.class), overload("choice", CharSequence.class), "ON"),
            Arguments.of(overload("number", Integer.class), overload("choice", String.class), "1"),
            Arguments.of(overload("number", Integer.class), overload("choice", CharSequence.class), "1"),
            Arguments.of(overload("number", Double.class), overload("letter", char.class), "1"),
            Arguments.of(overload("number", int.class), overload("letter", Character.class), "1"),
            Arguments.of(overload("number", Double.class), overload("flag", boolean.class), "1"),
            Arguments.of(overload("letter", char.class), overload("letter", Character.class), "a"),
            Arguments.of(overload("flag", boolean.class), overload("flag", Boolean.class), "true"),
            Arguments.of(overload("letter", Character.class), overload("choice", CharSequence.class), "a")
        );
    }

    private static Method overload(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        return Overloads.class.getMethod(name, parameterTypes);
    }

    @Test
    void resolvesNarrowerOverloadsInExpressions() {
        OverloadsFaker faker = new OverloadsFaker();
        assertThat(faker.expression("#{Overloads.number '1'}")).isEqualTo("int 1");
        assertThat(faker.expression("#{Overloads.choice 'ON'}")).isEqualTo("Choice ON");
    }

    @Test
    void matchesAVarargsOverloadWithoutVarargs() {
        assertThat(new JoinerFaker().expression("#{Joiner.join 'a'}")).isEqualTo("a+");
        assertThat(new OverloadsFaker().expression("#{Overloads.sum}")).isEqualTo("0");
    }

    @Test
    void prefersAFixedArityOverloadToAnEmptyVarargs() throws ReflectiveOperationException {
        Method none = overload("values");
        Method varargs = overload("values", String[].class);
        String[] noArgs = {};
        assertThat(fakeValuesService.selectAccessor(List.of(none, varargs), noArgs).method()).isEqualTo(none);
        assertThat(fakeValuesService.selectAccessor(List.of(varargs, none), noArgs).method()).isEqualTo(none);

        Method single = overload("pair", String.class);
        Method singleAndVarargs = overload("pair", String.class, String[].class);
        String[] oneArg = {"a"};
        assertThat(fakeValuesService.selectAccessor(List.of(single, singleAndVarargs), oneArg).method()).isEqualTo(single);
        assertThat(fakeValuesService.selectAccessor(List.of(singleAndVarargs, single), oneArg).method()).isEqualTo(single);

        assertThat(new OverloadsFaker().expression("#{Overloads.pair 'a'}")).isEqualTo("a");
        assertThat(new OverloadsFaker().expression("#{Overloads.pair 'a','b'}")).isEqualTo("a+b");
        assertThat(new OverloadsFaker().expression("#{Overloads.values 'a','b'}")).isEqualTo("a,b");
    }

    @Test
    void fallsBackToStringWhenTheArgumentIsNotAnEnumConstant() {
        assertThat(new OverloadsFaker().expression("#{Overloads.choice 'OTHER'}")).isEqualTo("String OTHER");
    }

    @Test
    void doesNotCoerceAnEmptyOrNullArgumentToAPrimitiveChar() throws ReflectiveOperationException {
        Method primitive = overload("letter", char.class);
        Method wrapper = overload("letter", Character.class);
        assertThat(fakeValuesService.selectAccessor(List.of(primitive), new String[]{""})).isNull();
        assertThat(fakeValuesService.selectAccessor(List.of(primitive), new String[]{null})).isNull();
        assertThat(fakeValuesService.selectAccessor(List.of(primitive, wrapper), new String[]{null}).method()).isEqualTo(wrapper);
        assertThat(fakeValuesService.selectAccessor(List.of(overload("initials", char[].class)), new String[]{"a", ""})).isNull();
    }

    @Test
    void coercesPrimitiveVarargs() {
        assertThat(new OverloadsFaker().expression("#{Overloads.sum '1','2','3'}")).isEqualTo("6");
        assertThat(new OverloadsFaker().expression("#{Overloads.initials 'a','b'}")).isEqualTo("ab");
    }

    public static class Overloads extends AbstractProvider<BaseProviders> {
        Overloads(BaseProviders faker) {
            super(faker);
        }

        public String number(int value) {
            return "int " + value;
        }

        public String number(long value) {
            return "long " + value;
        }

        public String number(double value) {
            return "double " + value;
        }

        public String number(Integer value) {
            return "Integer " + value;
        }

        public String number(Long value) {
            return "Long " + value;
        }

        public String number(Double value) {
            return "Double " + value;
        }

        public String choice(String value) {
            return "String " + value;
        }

        public String choice(CharSequence value) {
            return "CharSequence " + value;
        }

        public String choice(Choice value) {
            return "Choice " + value;
        }

        public String letter(char value) {
            return "char " + value;
        }

        public String letter(Character value) {
            return "Character " + value;
        }

        public String flag(boolean value) {
            return "boolean " + value;
        }

        public String flag(Boolean value) {
            return "Boolean " + value;
        }

        public String values() {
            return "none";
        }

        public String pair(String first) {
            return first;
        }

        // Returns CharSequence so that Method.toString() alone would rank it before pair(String)
        public CharSequence pair(String first, String... rest) {
            return first + "+" + String.join(",", rest);
        }

        // Returns CharSequence so that Method.toString() alone would rank it before values()
        public CharSequence values(String... values) {
            return String.join(",", values);
        }

        public int sum(int... values) {
            return java.util.Arrays.stream(values).sum();
        }

        public String initials(char... chars) {
            return new String(chars);
        }
    }

    public static class OverloadsFaker extends BaseFaker {
        public Overloads overloads() {
            return getProvider(Overloads.class, Overloads::new);
        }
    }

    @Test
    void testLocaleChainEnglish() {
        final List<SingletonLocale> chain = new FakerContext(Locale.ENGLISH, null).localeChain(Locale.ENGLISH);

        assertThat(chain).map(SingletonLocale::getLocale).contains(Locale.ENGLISH);
    }

    @Test
    void testLocaleChainLanguageOnly() {
        final List<SingletonLocale> chain = new FakerContext(Locale.CHINESE, null).localeChain(Locale.CHINESE);

        assertThat(chain).map(SingletonLocale::getLocale).contains(Locale.CHINESE, Locale.ENGLISH);
    }

    @Test
    void testLocalesChainGetter() {
        final List<SingletonLocale> chain = context.getLocaleChain();

        assertThat(chain).map(SingletonLocale::getLocale).contains(new Locale("test"), Locale.ENGLISH);
    }

    @Test
    void testLocalesChainGetterRu() {
        final FakerContext FVS = new FakerContext(new Locale("ru"), new RandomService());
        final List<SingletonLocale> processedChain = FVS.localeChain(new Locale("ru"));
        final List<SingletonLocale> chain = FVS.getLocaleChain();

        assertThat(chain).isEqualTo(processedChain);
    }

    @Test
    void testFakerContextSetLocale() {
        final FakerContext fakerContext = new FakerContext(new Locale("en"), new RandomService());
        fakerContext.setLocale(new Locale("uk"));
        assertThat(fakerContext.getLocale()).isEqualTo(new Locale("uk"));
    }

    @Test
    void testFakerContextSetRandomService() {
        final FakerContext fakerContext = new FakerContext(Locale.US, new RandomService(new Random(42)));
        fakerContext.setRandomService(new RandomService());
        assertThat(fakerContext.getRandomService()).usingRecursiveComparison().isEqualTo(new RandomService());
    }

    @ParameterizedTest
    @MethodSource("fakerContexts")
    void checkFakerContextEquality(FakerContext fc1, FakerContext fc2, boolean equals) {
        if (equals) {
            assertThat(fc1).usingRecursiveComparison().isEqualTo(fc2);
        } else {
            assertThat(fc1).usingRecursiveComparison().isNotEqualTo(fc2);
        }
    }

    static Stream<Arguments> fakerContexts() {
        return Stream.of(
            Arguments.of(new FakerContext(new Locale("en"), new RandomService()), new FakerContext(new Locale("uk"), new RandomService()), false),
            Arguments.of(new FakerContext(new Locale("en"), new RandomService()), null, false),
            Arguments.of(new FakerContext(Locale.US, new RandomService()), new FakerContext(Locale.US, new RandomService()), true)
        );
    }

    @Test
    void expressionWithInvalidFakerObject() {
        expressionShouldFailWithContaining("#{ObjectNotOnFaker.methodName}",
            "Unable to resolve #{ObjectNotOnFaker.methodName} directive");
    }

    @Test
    void expressionWithValidFakerObjectButInvalidMethod() {
        expressionShouldFailWithContaining("#{Name.nonExistentMethod}",
            "Unable to resolve #{Name.nonExistentMethod} directive");
    }

    @Test
    void expressionWithTooDeepPath() {
        expressionShouldFailWithContaining("#{name.first_name.foo}",
            "Unable to resolve #{name.first_name.foo} directive");
    }

    @Test
    void expressionWithNonProviderClass() {
        expressionShouldFailWithContaining("#{RandomService.nextInt}", "Unable to resolve #{RandomService.nextInt} directive");
    }

    @Test
    void expressionWithSectionName() {
        assertThatThrownBy(() -> fail("Returned " + faker.expression("#{address.postcode_by_state}")))
            .hasMessageContaining("Unable to resolve #{address.postcode_by_state} directive");
    }

    @Test
    void expressionWithProviderName() {
        expressionShouldFailWithContaining("#{name}", "Unable to resolve #{name} directive");
    }

    @Test
    void expressionWithForbiddenProvider() {
        Faker withoutName = new Faker(fakeValuesService, context, c -> c != Name.class);

        assertThatThrownBy(() -> withoutName.expression("#{name}"))
            .hasMessageContaining("Unable to resolve #{name} directive");
        // faker.resolve(key) passes the faker as the current object too
        assertThatThrownBy(() -> fakeValuesService.resolveExpression("#{name}", withoutName, withoutName, context))
            .hasMessageContaining("Unable to resolve #{name} directive");
    }

    @Test
    void expressionReturningProvider() {
        assertThat(faker.expression("#{compass.compassPoint 'CARDINAL'}")).startsWith("Compass(");
    }

    @ParameterizedTest
    @ValueSource(strings = {"#{displayName}", "#{display_name}"})
    void currentProviderMethodReturningProvider(String expression) {
        class Custom extends AbstractProvider<BaseProviders> {
            private Custom(BaseProviders faker) {
                super(faker);
            }

            public Name displayName() {
                return faker.name();
            }
        }

        assertThat(fakeValuesService.resolveExpression(expression, new Custom(faker), faker, context)).startsWith("Name(");
    }

    // equals, hashCode and toString are not listed: BaseFaker/AbstractProvider override them, so they stay resolvable
    @ParameterizedTest
    @ValueSource(strings = {
        "#{getClass.forName 'java.lang.Runtime'}",
        "#{getClass}", "#{Name.getClass}",
        "#{notify}", "#{Name.notify}",
        "#{notifyAll}", "#{Name.notifyAll}",
        "#{wait}", "#{Name.wait}",
        "#{wait '1'}", "#{Name.wait '1'}",
        "#{wait '1','1'}", "#{Name.wait '1','1'}"
    })
    void expressionWithObjectMethod(String expression) {
        expressionShouldFailWithContaining(expression, "Unable to resolve " + expression + " directive");
    }

    /**
     * Two things are important here:
     * 1) the message in the exception should be USEFUL
     * 2) a {@link RuntimeException} should be thrown.
     * <p>
     * if the message changes, it's ok to update the test provided
     * the two conditions above are still true.
     */
    @Test
    void expressionWithValidFakerObjectValidMethodInvalidArgs() {
        expressionShouldFailWithContaining("#{Number.number_between 'x','y'}",
            "Unable to resolve #{Number.number_between 'x','y'} directive");
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "5,8", "5,8,true", "'5'x,'8'", "'5' '8'", "'5',,'8'", ",'5'", "'5',"})
    void expressionWithMalformedArgs(String args) {
        String expression = "#{credentials.password " + args + "}";
        expressionShouldFailWithContaining(expression, "Arguments must be in single quotes and separated by a comma: " + expression);
    }

    @ParameterizedTest
    @ValueSource(strings = {"#{numerify '###' }", "#{ numerify '###'}"})
    void expressionWithSpaceInsideBraces(String expression) {
        assertThat(faker.expression(expression)).matches("[0-9]{3}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"#{}", "#{ }", "a#{}b"})
    void emptyExpression(String expression) {
        expressionShouldFailWithContaining(expression, "Unable to resolve #{} directive");
    }

    @Test
    void emptyExpressionWithDeletedYaml(@TempDir Path tempDir) throws IOException {
        Path values = Files.writeString(tempDir.resolve("custom.yml"), "fr: {faker: {}}");
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.FRENCH, values);
        Files.delete(values);

        assertThatThrownBy(() -> custom.doWith(() -> custom.expression("#{}"), Locale.FRENCH))
            .hasMessageContaining("Unable to resolve #{} directive");
    }

    @Test
    void expressionWithEmptyResult() {
        assertThat(faker.expression("#{numerify ''}")).isEmpty();
    }

    @Test
    void expressionWithMissingClosingQuote() {
        String expression = "#{letterify '???','true}";
        expressionShouldFailWithContaining(expression, "Arguments must be in single quotes and separated by a comma: " + expression);
    }

    @ParameterizedTest
    @ValueSource(strings = {"#{numerify '###'} #{numerify '###'", "#{numerify '###'} #{", "#{first_name", "#{letterify '???",
        "#{numerify '###'} #{letterify '???"})
    void expressionWithMissingClosingBrace(String expression) {
        assertThatThrownBy(() -> faker.expression(expression))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Missing closing brace: " + expression);
    }

    @Test
    void generatedValueWithMissingClosingBraceIsKept() {
        assertThat(faker.expression("#{options.option 'a#{b'}")).isEqualTo("a#{b");
    }

    @Test
    void expressionWithInvalidBooleanArg() {
        // The second parameter of letterify is a boolean, so 'yes' must be rejected instead of being read as false.
        String expression = "#{letterify '???','yes'}";
        expressionShouldFailWithContaining(expression, "Unable to resolve " + expression + " directive");
    }

    @Test
    void expressionWithTooLongCharArg() {
        // The second parameter of templatify is a char, so '?!' must be rejected instead of being cut to '?'.
        String expression = "#{templatify '????','?!','1','2'}";
        expressionShouldFailWithContaining(expression, "Unable to resolve " + expression + " directive");
    }

    @Test
    void jsonaEvaluatesEachArrayElement() {
        AtomicInteger counter = new AtomicInteger();

        assertThat(fakeValuesService.jsona(new String[]{"2", "name", "a"}, value -> value + counter.incrementAndGet()))
            .isEqualTo("{\"name1\": [\"a2\", \"a3\"]}");
    }

    @Test
    void jsonaWithNullSize() {
        assertThat(fakeValuesService.jsona(null, "name", "a")).isEqualTo("{\"name\": \"a\"}");
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
        "#{json 'name','#{options.option ''a#{b''}'}; {\"name\": \"a#{b\"}",
        "#{jsona '-1','name','#{options.option ''a#{b''}'}; {\"name\": \"a#{b\"}",
        "#{csv ',','\"','false','1','name','#{options.option ''a#{b''}','brace','}'}; \"a#{b\",\"}\""
    })
    void generatedValueIsNotEvaluatedAgain(String expression, String expected) {
        assertThat(faker.expression(expression)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
        "#{json 'name','#{firstName}'}; {\"name\": \"John\"}",
        "#{jsona '-1','name','#{firstName}'}; {\"name\": \"John\"}",
        "#{csv ',','\"','false','1','name','#{firstName}'}; \"John\""
    })
    void nestedExpressionUsesCurrentObject(String expression, String expected) {
        DummyService current = new DummyService();
        for (int i = 0; i < 2; i++) { // the second call uses the cached resolver
            assertThat(fakeValuesService.resolveExpression(expression, current, faker, context)).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '`', value = {
        "#{json 'name','#{property.simple}'}; {\"name\": \"hello\"}",
        "#{jsona '-1','name','#{property.simple}'}; {\"name\": \"hello\"}",
        "#{csv ',','\"','false','1','name','#{property.simple}'}; \"hello\""
    })
    void nestedExpressionUsesGivenContext(String expression, String expected) {
        // property.simple exists only in the locale of the given context, not in the locale of the faker
        assertThat(fakeValuesService.expression(expression, new BaseFaker(), context)).isEqualTo(expected);
    }

    @Test
    void csvWithoutFakerKeepsExpressions() {
        assertThat(fakeValuesService.csv(1, "name", "#{Name.first_name}"))
            .isEqualTo("\"name\"" + System.lineSeparator() + "\"#{Name.first_name}\"");
    }

    @RepeatedTest(10)
    void futureDateExpression() {
        Instant now = Instant.now();
        Instant nowPlus10Days = now.plus(10, DAYS);
        String expression = fakeValuesService.expression("#{timeAndDate.future '10','TimeUnit.DAYS'}", faker, context);
        Instant date = Instant.parse(expression);
        assertThat(date).isStrictlyBetween(now, nowPlus10Days);
    }

    @RepeatedTest(10)
    void pastDateExpression() {
        Instant now = Instant.now();
        Instant nowMinus5Hours = now.minus(5, HOURS);
        String expression = fakeValuesService.expression("#{timeAndDate.past '4','TimeUnit.HOURS'}", faker, context);
        Instant date = Instant.parse(expression);
        assertThat(date).isStrictlyBetween(nowMinus5Hours, now);
    }

    @Test
    void expressionWithSingleEnumArg() {
        // https://github.com/datafaker-net/datafaker/issues/1274
        String masterCard = fakeValuesService.expression("#{finance.creditCard 'CreditCardType.MASTERCARD'}", faker, context);
        assertThat(LuhnCheckDigit.LUHN_CHECK_DIGIT.isValid(masterCard.replace("-", ""))).isTrue();
    }

    @Test
    void expressionWithFourArguments() {
        assertThat(fakeValuesService.expression("#{credentials.password '5','8','true','true'}", faker, context))
            .matches("[\\w!%#$@_^&*]{5,8}");
    }

    @Test
    void expressionWithFiveArguments() {
        assertThat(fakeValuesService.expression("#{credentials.password '5','8','true','true','false'}", faker, context))
            .matches("[\\w!%#$@_^&*]{5,8}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"src/test/test.txt_null", "qwerty", "src"})
    void fileExpressionTestFailure(String filename) {
        assertThatThrownBy(() -> fakeValuesService.fileExpression(Paths.get(filename), faker, context))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void fileNoExpressionTest() throws IOException {
        Path tmpPath = Files.createTempFile("tmp", "file");
        assertThat(String.join("", Files.readAllLines(tmpPath)))
            .isEqualTo(fakeValuesService.fileExpression(tmpPath, faker, context));
    }

    @Test
    void fileExpressionTest() throws IOException {
        Path path = Paths.get("src/test/test.txt");
        assertThat(String.join(System.lineSeparator(), Files.readAllLines(path)))
            .isNotEqualTo(fakeValuesService.fileExpression(path, faker, context));
    }

    /**
     * Two things are important here:
     * 1) the message in the exception should be USEFUL
     * 2) a {@link RuntimeException} should be thrown.
     * <p>
     * if the message changes, it's ok to update the test provided
     * the two conditions above are still true.
     */
    @Test
    void expressionCompletelyUnresolvable() {
        expressionShouldFailWithContaining("#{x}", "Unable to resolve #{x} directive");
    }

    private void expressionShouldFailWithContaining(String expression, String errorMessagePattern) {
        assertThatThrownBy(() -> fakeValuesService.expression(expression, faker, context))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining(errorMessagePattern);
    }

    @Test
    void resolveUsingTheSameKeyTwice() {
        // #{hello} -> DummyService.hello

        // given
        final DummyService dummy = new DummyService("Hello", "Tere", "Labvakar");

        // when
        final String actual = fakeValuesService.resolve("property.sameResolution", dummy, faker, context);

        // then
        assertThat(actual).isEqualTo("Hello Tere");
    }

    private static class DummyService {
        private final AtomicInteger counter = new AtomicInteger(0);
        private final List<String> greetings;

        private DummyService(String... greetings) {
            this.greetings = List.of(greetings);
        }

        public String firstName() {
            return "John";
        }

        public String lastName() {
            return "Smith";
        }

        public String hello() {
            return greetings.get(counter.getAndIncrement());
        }
    }

    @Test
    void reportsTheExceptionThrownByAProviderMethodAsTheCause() {
        assertThatThrownBy(() -> new ThrowerFaker().expression("#{Thrower.boom}"))
            .rootCause()
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("boom");
        assertThatThrownBy(() -> new ThrowerFaker().expression("#{Thrower.boom}"))
            .hasCauseInstanceOf(IllegalStateException.class);
    }

    public static class Thrower extends AbstractProvider<BaseProviders> {
        Thrower(BaseProviders faker) {
            super(faker);
        }

        public String boom() {
            throw new IllegalStateException("boom");
        }
    }

    public static class ThrowerFaker extends BaseFaker {
        public Thrower thrower() {
            return getProvider(Thrower.class, Thrower::new);
        }
    }

    @Test
    void aliasSameAsResolving() {
        Faker direct = new Faker(new Random(42));
        Faker resolving = new NameFaker<>(new Random(42), PassThroughName.class, PassThroughName::new);
        for (int i = 0; i < 1000; i++) {
            assertThat(direct.name().firstName()).isEqualTo(resolving.name().firstName());
            assertThat(direct.expression("#{name.first_name}")).isEqualTo(resolving.expression("#{name.first_name}"));
        }
    }

    @Test
    void sharedServiceDoesNotKeepLastFaker() {
        FakeValuesService service = new FakeValuesService();
        WeakReference<Faker> faker = useFaker(service);

        collect(faker);
        // the caches now hold cleared references
        useFaker(service);
    }

    private static void collect(WeakReference<?> reference) {
        assumeFalse(ManagementFactory.getRuntimeMXBean().getInputArguments().contains("-XX:+DisableExplicitGC"),
            "System.gc() is disabled");
        for (int i = 0; i < 10 && !reference.refersTo(null); i++) {
            System.gc();
        }
        assertThat(reference.refersTo(null)).as("object is collected").isTrue();
    }

    private static WeakReference<Faker> useFaker(FakeValuesService service) {
        Faker faker = new Faker(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        // the provider call fills the alias check, the expressions fill the resolver cache with
        // a SafeFetchResolver, MethodAndCoercedArgsResolvers on root's Name and on root, and FormatResolvers
        assertThat(faker.name().firstName()).isNotEmpty();
        assertThat(faker.expression("#{name.first_name}")).isNotEmpty();
        assertThat(faker.expression("#{Name.firstName}")).isNotEmpty();
        assertThat(faker.expression("#{regexify '[a-z]'}")).matches("[a-z]");
        assertThat(faker.expression("#{json 'a','b'}")).isEqualTo("{\"a\": \"b\"}");
        assertThat(faker.expression("#{jsona '-1','a','b'}")).isEqualTo("{\"a\": \"b\"}");
        assertThat(faker.expression("#{csv '1','a','b'}")).isNotEmpty();
        return new WeakReference<>(faker);
    }

    @Test
    void sharedServiceRechecksAliasForAnotherFaker() {
        FakeValuesService service = new FakeValuesService();
        Faker first = new Faker(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        assertThat(first.expression("#{name.first_name}")).isNotEmpty();

        // reusing the check of the first faker would skip the methods of ConstantName
        Faker second = new NameFaker<>(service, ConstantName.class, ConstantName::new);
        assertThat(second.expression("#{name.first_name}")).isIn("Female", "Male");
        // otherwise the check could be redone because first was collected, not because second is another faker
        Reference.reachabilityFence(first);
    }

    @ParameterizedTest
    @ValueSource(strings = {"#{FreshProvider.value}", "#{FreshProvider.echo 'ok'}"})
    void rebuildsCachedResolverOfCollectedProvider(String expression) {
        FreshProviderFaker faker = new FreshProviderFaker();
        assertThat(faker.expression(expression)).isEqualTo("ok");
        int calls = faker.calls;

        collect(faker.last);
        assertThat(faker.expression(expression)).isEqualTo("ok");
        assertThat(faker.calls).isGreaterThan(calls);
    }

    public static class FreshProvider extends AbstractProvider<BaseProviders> {
        FreshProvider(BaseProviders faker) {
            super(faker);
        }

        public String value() {
            return "ok";
        }

        public String echo(String value) {
            return value;
        }
    }

    public static class FreshProviderFaker extends BaseFaker {
        private int calls;
        private WeakReference<FreshProvider> last;

        public FreshProvider freshProvider() {
            calls++;
            FreshProvider provider = new FreshProvider(this);
            last = new WeakReference<>(provider);
            return provider;
        }
    }

    @Test
    void doesNotCacheResolverOfTemporaryObject() {
        TempFaker faker = new TempFaker(new FakeValuesService());
        assertThat(faker.expression("#{temp.length}")).isEqualTo("1");
        // a cached resolver would return 1 until GC
        assertThat(faker.expression("#{temp.length}")).isEqualTo("2");
    }

    @Test
    void uncacheableResultKeepsEntryOfAnotherFaker() {
        FakeValuesService service = new FakeValuesService();
        TempProviderFaker first = new TempProviderFaker(service);
        TempFaker second = new TempFaker(service);
        assertThat(first.expression("#{temp.length}")).isEqualTo("5");
        int calls = first.calls;

        // the String from temp() is not cached
        assertThat(second.expression("#{temp.length}")).isEqualTo("1");
        assertThat(first.expression("#{temp.length}")).isEqualTo("5");
        // temp() is called again only when the entry is gone
        assertThat(first.calls).isEqualTo(calls);
    }

    @Test
    void resolverCacheIsBounded() {
        TempProviderFaker faker = new TempProviderFaker(new FakeValuesService());
        assertThat(faker.expression("#{temp.length}")).isEqualTo("5");
        int calls = faker.calls;

        for (int i = 0; i < 2_048; i++) {
            assertThat(faker.expression("#{numerify '" + i + "'}")).isEqualTo(String.valueOf(i));
        }
        assertThat(faker.expression("#{temp.length}")).isEqualTo("5");
        // temp() is called again only when the entry is gone
        assertThat(faker.calls).isGreaterThan(calls);

        // the new entry stays, only the oldest one is removed
        calls = faker.calls;
        assertThat(faker.expression("#{temp.length}")).isEqualTo("5");
        assertThat(faker.calls).isEqualTo(calls);
    }

    public static class TempProvider extends AbstractProvider<BaseProviders> {
        TempProvider(BaseProviders faker) {
            super(faker);
        }

        public String length() {
            return "5";
        }
    }

    public static class TempProviderFaker extends BaseFaker {
        private final TempProvider provider = new TempProvider(this);
        private int calls;
        private int lookups;

        TempProviderFaker(FakeValuesService service) {
            super(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        }

        public TempProvider temp() {
            calls++;
            return provider;
        }

        @Override
        public <PR extends ProviderRegistration, AP extends AbstractProvider<PR>> AP getProvider(String simpleClassName) {
            lookups++;
            return super.getProvider(simpleClassName);
        }
    }

    public static class TempFaker extends BaseFaker {
        private int calls;

        TempFaker(FakeValuesService service) {
            super(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        }

        public String temp() {
            return "a".repeat(++calls);
        }
    }

    @Test
    void cachesResolverOfRandom() {
        TempProviderFaker faker = new TempProviderFaker(new FakeValuesService());
        faker.expression("#{random.nextInt}");
        int lookups = faker.lookups;

        faker.expression("#{random.nextInt}");
        // the provider is looked up again only when there is no entry
        assertThat(faker.lookups).isEqualTo(lookups);
    }

    @Test
    void aliasCallsTransformingMethods(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                address:
                  number_alias: ["#{building_number}"]
                  building_number: ["###"]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, addition);

        assertThat(custom.expression("#{address.number_alias}")).matches("\\d{3}");
    }

    @Test
    void aliasSkipsPlainLookup() {
        Faker skipping = new NameFaker<>(new Random(42), SkippedName.class, SkippedName::new);
        for (int i = 0; i < 100; i++) {
            assertThat(skipping.name().firstName()).isNotEqualTo("Method");
        }
    }

    @Test
    void aliasNotFlattened(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  template_alias: ["#{female_first_name} Jr"]
                  mixed_alias: ["#{female_first_name}", "Plain"]
                  nested:
                    alias: ["#{female_first_name}"]
                address:
                  other_provider_alias: ["#{Name.femaleFirstName}"]
                  female_first_name: ["Wrong"]
            """);
        Faker skipping = new NameFaker<>(new Random(42), SkippedName.class, SkippedName::new);
        skipping.addPath(Locale.ENGLISH, addition);

        assertThat(skipping.expression("#{name.template_alias}")).isEqualTo("Method Jr");
        assertThat(skipping.expression("#{name.mixed_alias}")).isIn("Method", "Plain");
        assertThat(skipping.expression("#{name.nested.alias}")).isEqualTo("Method");
        assertThat(skipping.expression("#{address.other_provider_alias}")).isEqualTo("Method");
    }

    @Test
    void aliasUsesKeyOfMethod(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  femaleFirstName: [Custom]
                  maleFirstName: [Custom]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, addition);
        for (int i = 0; i < 100; i++) {
            assertThat(custom.name().firstName()).isNotEqualTo("Custom");
        }
    }

    @Test
    void aliasUsesOverriddenSafeFetch() {
        FakeValuesService service = new FakeValuesService() {
            @Override
            public @Nullable String safeFetch(String key, FakerContext context, @Nullable String defaultIfNull) {
                return "name.first_name".equals(key) ? "Service" : super.safeFetch(key, context, defaultIfNull);
            }
        };
        Faker custom = new Faker(service, new FakerContext(Locale.ENGLISH, new RandomService()));
        assertThat(custom.name().firstName()).isEqualTo("Service");
    }

    @Test
    void aliasUsesOverriddenResolve() {
        Faker resolving = new NameFaker<>(new Random(42), ResolvingName.class, ResolvingName::new);
        assertThat(resolving.name().firstName()).isEqualTo("Resolved");
    }

    @Test
    void aliasUsesServiceOfRoot(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  female_first_name: [Root]
                  male_first_name: [Root]
            """);
        Faker root = new Faker(Locale.ENGLISH);
        root.addPath(Locale.ENGLISH, addition);
        Faker other = new Faker(Locale.ENGLISH);

        assertThat(other.fakeValuesService().resolve("name.first_name", null, root, () -> "", other.getContext()))
            .isEqualTo("Root");
    }

    @Test
    void aliasNeedsExactPrefix(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  lower_alias: ["#{name.femaleFirstName}", "#{name.maleFirstName}"]
                  femaleFirstName: [Lower]
                  maleFirstName: [Lower]
            """);
        Faker custom = new Faker(Locale.ENGLISH);
        custom.addPath(Locale.ENGLISH, addition);
        assertThat(custom.expression("#{name.lower_alias}")).isEqualTo("Lower");
    }

    @Test
    void aliasUsesFakerOfProvider(@TempDir Path tempDir) throws IOException {
        Path addition = Files.writeString(tempDir.resolve("custom.yml"), """
            en:
              faker:
                name:
                  female_first_name: [Delegated]
                  male_first_name: [Delegated]
            """);
        Faker delegate = new Faker(Locale.ENGLISH);
        delegate.addPath(Locale.ENGLISH, addition);
        Faker outer = new DelegatingNameFaker(delegate);

        assertThat(outer.expression("#{name.first_name}")).isEqualTo("Delegated");
    }

    @Test
    void aliasRechecksSwitchedProvider() {
        SwitchingNameFaker switching = new SwitchingNameFaker();
        switching.name().firstName();
        switching.constant = true;
        assertThat(switching.name().firstName()).isIn("Female", "Male");
    }

    @Test
    void aliasKeepsOriginalItems() {
        Faker en = new Faker(Locale.ENGLISH);
        en.name().firstName();
        List<String> items = en.fakeValuesService().fetchObject("name.first_name", en.getContext());
        assertThat(items).containsExactly("#{Name.femaleFirstName}", "#{Name.maleFirstName}");
        assertThat(en.fakeValuesService().safeFetch("name.first_name", en.getContext(), null))
            .isIn("#{Name.femaleFirstName}", "#{Name.maleFirstName}");
    }

    public static class PassThroughName extends Name {
        PassThroughName(BaseProviders faker) {
            super(faker);
        }

        @Override
        public String femaleFirstName() {
            return super.femaleFirstName();
        }

        @Override
        public String maleFirstName() {
            return super.maleFirstName();
        }
    }

    public static class ConstantName extends Name {
        ConstantName(BaseProviders faker) {
            super(faker);
        }

        @Override
        public String femaleFirstName() {
            return "Female";
        }

        @Override
        public String maleFirstName() {
            return "Male";
        }
    }

    public static class SkippedName extends Name {
        SkippedName(BaseProviders faker) {
            super(faker);
        }

        @Override
        @PlainLookup
        public String femaleFirstName() {
            return "Method";
        }

        @Override
        @PlainLookup
        public String maleFirstName() {
            return "Method";
        }
    }

    public static class ResolvingName extends Name {
        ResolvingName(BaseProviders faker) {
            super(faker);
        }

        @Override
        protected String resolve(String key) {
            boolean firstName = key.equals("name.female_first_name") || key.equals("name.male_first_name");
            return firstName ? "Resolved" : super.resolve(key);
        }
    }

    public static class NameFaker<N extends Name> extends Faker {
        private final Class<N> type;
        private final Function<BaseProviders, N> constructor;

        NameFaker(Random random, Class<N> type, Function<BaseProviders, N> constructor) {
            super(random);
            this.type = type;
            this.constructor = constructor;
        }

        NameFaker(FakeValuesService service, Class<N> type, Function<BaseProviders, N> constructor) {
            super(service, new FakerContext(Locale.ENGLISH, new RandomService()));
            this.type = type;
            this.constructor = constructor;
        }

        @Override
        public Name name() {
            return getProvider(type, constructor);
        }
    }

    public static class DelegatingNameFaker extends Faker {
        private final Faker delegate;

        DelegatingNameFaker(Faker delegate) {
            super(Locale.ENGLISH);
            this.delegate = delegate;
        }

        @Override
        public Name name() {
            return delegate.name();
        }
    }

    public static class SwitchingNameFaker extends Faker {
        private boolean constant;

        SwitchingNameFaker() {
            super(Locale.ENGLISH);
        }

        @Override
        public Name name() {
            return constant ? getProvider(ConstantName.class, ConstantName::new) : super.name();
        }
    }
}
