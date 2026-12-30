package net.datafaker.formats;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.Name;
import net.datafaker.sequence.FakeSequence;
import net.datafaker.sequence.FakeStream;
import net.datafaker.transformations.Field;
import net.datafaker.transformations.Schema;
import net.datafaker.transformations.SimpleField;
import net.datafaker.transformations.XmlTransformer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static net.datafaker.TestStrings.lines;
import static net.datafaker.transformations.Field.compositeField;
import static net.datafaker.transformations.Field.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.of;

class XmlTest {

    @ParameterizedTest
    @MethodSource("generateTestXmlSchema")
    void xmlSchemaTest(Schema<String, String> schema, String expected) {
        XmlTransformer<String> xmlTransformer = XmlTransformer.<String>builder().build();
        assertThat(xmlTransformer.generate(schema, 1)).isEqualTo(expected);
    }

    private static Stream<Arguments> generateTestXmlSchema() {
        return Stream.of(
            of(Schema.of(field("root", Collections::emptyList)), "<root/>"),
            of(Schema.of((field("root", () -> "value"))), "<root>value</root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2")})),
                "<root attribute1=\"value1\" attribute2=\"value2\"/>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2"), field(null, () -> "value"),})),
                "<root attribute1=\"value1\" attribute2=\"value2\">value</root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2"),
                            field(null, () -> List.of(field("child", () -> "value")))})),
                "<root attribute1=\"value1\" attribute2=\"value2\"><child>value</child></root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("type", () -> "value1"), field("Type", () -> "value2")})),
                "<root type=\"value1\" Type=\"value2\"/>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("name", () -> "Ann"),
                            compositeField("phone", new Field[]{field("type", () -> "home")}),
                            compositeField("phone", new Field[]{field("type", () -> "work")})})),
                "<root name=\"Ann\"><phone type=\"home\"/><phone type=\"work\"/></root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{compositeField("phone", new Field[]{field("type", () -> "home")}),
                            field(null, () -> Map.of("city", "Berlin")),
                            compositeField("phone", new Field[]{field("type", () -> "work")})})),
                "<root><phone type=\"home\"/><city>Berlin</city><phone type=\"work\"/></root>"),
            of(Schema.of(field("root", () -> "<> value\"")), "<root>&lt;&gt; value&quot;</root>")
        );
    }

    @ParameterizedTest
    @MethodSource("generateTestXmlPrettySchema")
    void xmlPrettySchemaTest(Schema<String, String> schema, String expected) {
        XmlTransformer<String> xmlTransformer = XmlTransformer.<String>builder().pretty(true).build();
        assertThat(xmlTransformer.generate(schema, 1)).isEqualTo(expected);
    }

    private static Stream<Arguments> generateTestXmlPrettySchema() {
        return Stream.of(
            of(Schema.of(field("root", Collections::emptyList)), "<root/>"),
            of(Schema.of((field("root", () -> "value"))), "<root>value</root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2")})),
                "<root attribute1=\"value1\" attribute2=\"value2\"/>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2"), field(null, () -> "value"),})),
                "<root attribute1=\"value1\" attribute2=\"value2\">value</root>"),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{field("attribute1", () -> "value1"), field("attribute2", () -> "value2"),
                            field(null, () -> List.of(field("child", () -> "value")))})),
                lines("""
                    <root attribute1="value1" attribute2="value2">
                        <child>value</child>
                    </root>""")),
            of(Schema.of(
                    compositeField("phone",
                        new Field[]{field("lang", () -> "en"), field(null, () -> List.of("home", "work"))})),
                "<phone lang=\"en\">home</phone><phone lang=\"en\">work</phone>"),
            of(Schema.of(field("person", () -> Map.of("phone", List.of("home", "work")))),
                lines("""
                    <person>
                        <phone>home</phone>
                        <phone>work</phone>
                    </person>""")),
            of(Schema.of(
                    compositeField("root",
                        new Field[]{compositeField("phone", new Field[]{field("type", () -> "home")})})),
                lines("""
                    <root>
                        <phone type="home"/>
                    </root>""")),
            of(Schema.of(field("root", () -> "<> value\"")), "<root>&lt;&gt; value&quot;</root>")
        );
    }

    @Test
    void generateFromFakeSequence() {
        final BaseFaker faker = new BaseFaker();

        Schema<Name, List<SimpleField<Name, String>>> schema = Schema.of(
            field("root",
                () -> List.of(
                    field("firstName", Name::firstName),
                    field("lastName", Name::lastName))));

        XmlTransformer<Name> transformer = XmlTransformer.<Name>builder().pretty(true).build();
        String xml = transformer.generate(
            faker.<Name>collection().suppliers(faker::name).maxLen(1).build(),
            schema);

        int numberOfLines = getNumberOfLines(xml);
        assertThat(numberOfLines).isEqualTo(4);
    }

    @Test
    void generateXMLWithThreeNestedLevels() {
        final BaseFaker faker = new BaseFaker();

        FakeStream<?> address = (FakeStream<SimpleField<String, List<Object>>>)
            faker.<SimpleField<String, List<Object>>>stream()
                .suppliers(() ->
                    field("address",
                        () -> List.of(
                            field("country", () -> faker.address().country()),
                            field("city", () -> faker.address().city()),
                            field("streetAddress", () -> faker.address().streetAddress()))))
                .maxLen(3).build();

        FakeStream<?> persons = (FakeStream<SimpleField<Object, List<Object>>>)
            faker.<SimpleField<Object, List<Object>>>stream()
                .suppliers(() ->
                    field("person",
                        () -> List.of(
                            field("firstname", () -> faker.name().firstName()),
                            field("lastname", () -> faker.name().lastName()),
                            field("addresses", () -> address.get().toList()))))
                .maxLen(3).build();


        XmlTransformer<Object> xmlTransformer = XmlTransformer.builder().pretty(true).build();
        String xml = xmlTransformer.generate(Schema.of(field("persons", () -> persons.get().toList())), 1).toString();
        assertThat(xml).isNotEmpty();
        int numberOfLines = getNumberOfLines(xml);
        assertThat(numberOfLines).isEqualTo(65);
    }

    @Test
    void generateXMLWithThreeNestedLevelsAndAttributes() {
        final BaseFaker faker = new BaseFaker();
        FakeStream<Object> address =
            (FakeStream<Object>) faker.stream()
                .suppliers(() ->
                    compositeField("address",
                        new Field[]{
                            field("country", () -> faker.address().country()),
                            field("city", () -> faker.address().city()),
                            field("streetAddress", () -> faker.address().streetAddress())}))
                .maxLen(3).build();

        FakeStream<Object> persons =
            (FakeStream<Object>) faker.stream()
                .suppliers(() ->
                    compositeField("person",
                        new Field[]{
                            field("firstname", () -> faker.name().firstName()),
                            field("lastname", () -> faker.name().lastName()),
                            field(null, () -> List.of(field("addresses", () -> address.get().toList())))}))
                .maxLen(3).build();

        XmlTransformer<Object> xmlTransformer = XmlTransformer.builder().pretty(true).build();
        String xml = xmlTransformer.generate(Schema.of(field("persons", () -> persons.get().toList())), 1).toString();
        assertThat(xml).isNotEmpty();
        int numberOfLines = getNumberOfLines(xml);
        assertThat(numberOfLines).isEqualTo(23);
    }

    @Test
    void writesNonStringValuesAsText() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(
            compositeField("person", new Field[]{
                field("id", () -> 7),
                field("active", () -> true),
                field("photo", () -> Path.of("ann.jpg")),
                field(null, () -> 42)}));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString("<person id=\"7\" active=\"true\" photo=\"ann.jpg\">42</person>");
    }

    @Test
    void skipsNullAttributes() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(
            compositeField("person", new Field[]{
                field("nickname", () -> null),
                field(null, () -> "Ann")}));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString("<person>Ann</person>");
    }

    @Test
    void rejectsTextNextToNestedCompositeField() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(compositeField("person", new Field[]{
            compositeField("address", new Field[]{field("city", () -> "Berlin")}),
            field(null, () -> "Ann")}));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML tag <person> with nested fields must contain only fields or a map");
    }

    @Test
    void indentationRecoversAfterAFieldThrows() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().pretty(true).build();
        Schema<Object, Object> failing = Schema.of(field("root", () -> List.of(
            field("child", () -> {
                throw new IllegalStateException("boom");
            }))));
        Schema<Object, Object> nested = Schema.of(field("root", () -> List.of(field("child", () -> "value"))));
        String expected = xmlTransformer.generate(nested, 1).toString();

        assertThatThrownBy(() -> xmlTransformer.generate(failing, 1)).isInstanceOf(IllegalStateException.class);

        assertThat(xmlTransformer.generate(nested, 1)).hasToString(expected);
    }

    @Test
    void sharedTransformerProducesTheSameXmlOnEveryThread() throws Exception {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().pretty(true).build();
        Schema<Object, Object> nested = Schema.of(nestedField("n", 6, 3));
        String expected = xmlTransformer.generate(nested, 1).toString();

        int threads = 8;
        CyclicBarrier start = new CyclicBarrier(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<List<String>>> results = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                results.add(executor.submit(() -> {
                    start.await(30, TimeUnit.SECONDS);
                    List<String> xmls = new ArrayList<>();
                    for (int i = 0; i < 50; i++) {
                        xmls.add(xmlTransformer.generate(nested, 1).toString());
                    }
                    return xmls;
                }));
            }
            for (Future<List<String>> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS)).allMatch(expected::equals);
            }
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
        assertThat(executor.isTerminated()).isTrue();
    }

    @Test
    void rejectsNullTagName() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field(null, () -> "value"));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML tag name must not be null");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0000", "0008", "000B", "000C", "000E", "001F",
        "D800", "D83D", "DBFF", "DC00", "DE00", "DFFF", "FFFE", "FFFF"})
    void rejectsCharactersNotAllowedInXml(String codePoint) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        String value = "a" + (char) Integer.parseInt(codePoint, 16) + "b";
        String expectedMessage = "XML must not contain character U+" + codePoint;
        Schema<Object, Object> text = Schema.of(field("root", () -> value));
        Schema<Object, Object> attribute = Schema.of(compositeField("root", new Field[]{field("name", () -> value)}));

        assertThatThrownBy(() -> xmlTransformer.generate(text, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(expectedMessage);
        assertThatThrownBy(() -> xmlTransformer.generate(attribute, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(expectedMessage);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "first name", "1st", "-a", "a<b", "a=b"})
    void rejectsInvalidNames(String name) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> tag = Schema.of(field(name, () -> "x"));
        Schema<Object, Object> attribute = Schema.of(compositeField("root", new Field[]{field(name, () -> "x")}));
        Schema<Object, Object> mapKey = Schema.of(field("root", () -> Map.of(name, "x")));
        Schema<Object, Object> mapKeyInList = Schema.of(field("root", () -> List.of(Map.of(name, "x"))));

        assertThat(List.of(tag, attribute, mapKey, mapKeyInList)).allSatisfy(schema ->
            assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid XML name: '" + name + "'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "_a", "ns:tag", "a-b.c_1", "\u0438\u043c\u044f"})
    void acceptsValidNames(String name) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(compositeField(name, new Field[]{field(name, () -> "x")}));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString("<" + name + " " + name + "=\"x\"/>");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "home")
    void rejectsDuplicateAttributeNames(String firstValue) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(compositeField("phone", new Field[]{
            field("type", () -> firstValue),
            field("type", () -> "work")}));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Duplicate XML attribute: 'type'");
    }

    @Test
    void rejectsSurrogatesInWrongOrder() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("root", () -> "\uDE00\uD83D"));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML must not contain character U+DE00");
    }

    @ParameterizedTest
    @ValueSource(ints = {'\t', '\n', '\r', ' ', 0x7F, 0x85, 0xD7FF, 0xE000, 0xFFFD, 0x10000, 0x1F600, 0x10FFFF})
    void acceptsCharactersAllowedInXml(int codePoint) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        String value = "a" + Character.toString(codePoint) + "b";
        Schema<Object, Object> schema = Schema.of(field("root", () -> value));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString("<root>" + value + "</root>");
    }

    @Test
    void writesMapEntriesAsChildTags() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("street", "Main & 1st");
        address.put("zip", 10115);
        address.put("geo", Map.of("lat", 52.5));
        Schema<Object, Object> schema = Schema.of(field("address", () -> address));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString(
            "<address><street>Main &amp; 1st</street><zip>10115</zip><geo><lat>52.5</lat></geo></address>");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 1)
    @ValueSource(booleans = true)
    void rejectsNonStringMapKeys(Object key) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("root", () -> Collections.singletonMap(key, "x")));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML map key must be a string, but got: " + key);
    }

    @Test
    void repeatsTagForEachMapInList() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("person", () -> Map.of(
            "phone", List.of(Map.of("type", "home"), Map.of("type", "work")))));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString(
            "<person><phone><type>home</type></phone><phone><type>work</type></phone></person>");
    }

    @Test
    void repeatsAttributesForEachMapInList() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().pretty(true).build();
        Schema<Object, Object> schema = Schema.of(compositeField("phone", new Field[]{
            field("lang", () -> "en"),
            field(null, () -> List.of(Map.of("type", "home"), Map.of("type", "work")))}));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString(lines("""
            <phone lang="en">
                <type>home</type>
            </phone><phone lang="en">
                <type>work</type>
            </phone>"""));
    }

    @ParameterizedTest
    @MethodSource("mixedOrUnsupportedLists")
    void rejectsMixedOrUnsupportedLists(List<Object> values) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("phone", () -> values));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML tag <phone> must contain only fields, only maps or only plain values");
    }

    private static Stream<List<Object>> mixedOrUnsupportedLists() {
        Map<String, String> map = Map.of("type", "home");
        Field<Object, String> field = field("type", () -> "work");
        return Stream.of(
            List.of(map, "x"),
            List.of("x", map),
            List.of(map, field),
            List.of("x", field),
            List.of(field, "x"),
            Arrays.asList(map, null),
            Arrays.asList("x", null),
            Collections.singletonList(null),
            List.of(List.of("a", "b")),
            List.of(new int[]{1, 2}),
            List.of(Stream.of("a", "b")),
            List.of(IntStream.of(1, 2)),
            List.of(Schema.of(field)));
    }

    @Test
    void repeatsTagForEachPlainValueInList() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("person", () -> Map.of("tag", List.of("x", 1, true))));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString(
            "<person><tag>x</tag><tag>1</tag><tag>true</tag></person>");
    }

    @ParameterizedTest
    @MethodSource("arraysStreamsAndCollections")
    void repeatsTagForEachValueInArrayStreamOrCollection(Supplier<Object> values) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(field("phone", values));

        assertThat(xmlTransformer.generate(schema, 1)).hasToString("<phone>1</phone><phone>2</phone>");
    }

    @ParameterizedTest
    @MethodSource({"arraysStreamsAndCollections", "nestedValues"})
    void rejectsNestedValueInAttribute(Supplier<Object> value) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        Schema<Object, Object> schema = Schema.of(compositeField("person", new Field[]{field("phone", value)}));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML attribute 'phone' must be a plain value");
    }

    private static Stream<Supplier<Object>> nestedValues() {
        return Stream.of(
            () -> List.of("1", "2"),
            () -> Map.of("type", "home"),
            () -> field("type", () -> "home"),
            () -> Schema.of(field("type", () -> "home")));
    }

    private static Stream<Supplier<Object>> arraysStreamsAndCollections() {
        return Stream.of(
            () -> new String[]{"1", "2"},
            () -> new int[]{1, 2},
            () -> Stream.of(1, 2),
            () -> IntStream.of(1, 2),
            () -> new BaseFaker().collection(new AtomicInteger()::incrementAndGet).len(2).build());
    }

    @Test
    void rejectsInfiniteFakeStreamWithoutGeneratingValues() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        AtomicInteger generated = new AtomicInteger();
        FakeSequence<Integer> infinite = new BaseFaker().stream(generated::incrementAndGet).build();
        Schema<Object, Object> schema = Schema.of(field("phone", () -> infinite));

        assertThatThrownBy(() -> xmlTransformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("The sequence should be finite of size: " + infinite);
        assertThat(generated).hasValue(0);
    }

    @Test
    void acceptsStreamOfMaximumSizeAndClosesIt() {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        AtomicBoolean closed = new AtomicBoolean();
        IntStream values = IntStream.range(0, 100_000).onClose(() -> closed.set(true));

        String xml = xmlTransformer.generate(Schema.of(field("n", () -> values)), 1).toString();

        assertThat(xml).startsWith("<n>0</n>").endsWith("<n>99999</n>");
        assertThat(closed).isTrue();
    }

    @ParameterizedTest
    @ValueSource(longs = {100_001, Long.MAX_VALUE})
    @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void rejectsTooLongStreamAndClosesIt(long size) {
        XmlTransformer<Object> xmlTransformer = new XmlTransformer.XmlTransformerBuilder<>().build();
        AtomicBoolean closed = new AtomicBoolean();
        LongStream values = LongStream.range(0, size).onClose(() -> closed.set(true));

        assertThatThrownBy(() -> xmlTransformer.generate(Schema.of(field("n", () -> values)), 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("XML stream exceeds 100000 elements");
        assertThat(closed).isTrue();
    }

    private static Field<Object, Object> nestedField(String name, int depth, int width) {
        if (depth == 0) {
            return field(name, () -> "value");
        }
        List<Object> children = new ArrayList<>();
        for (int i = 0; i < width; i++) {
            children.add(nestedField(name + i, depth - 1, width));
        }
        return field(name, () -> children);
    }

    private static int getNumberOfLines(String xml) {
        int numberOfLines = 1;
        for (int i = 0; i < xml.length(); i++) {
            if (xml.regionMatches(i, System.lineSeparator(), 0, System.lineSeparator().length())) {
                numberOfLines++;
            }
        }
        return numberOfLines;
    }
}
