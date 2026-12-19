package net.datafaker.service;

import net.datafaker.Faker;
import net.datafaker.internal.helper.SingletonLocale;
import net.datafaker.providers.base.AbstractProvider;
import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.BaseProviders;
import org.apache.commons.validator.routines.checkdigit.LuhnCheckDigit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.HOURS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
}
