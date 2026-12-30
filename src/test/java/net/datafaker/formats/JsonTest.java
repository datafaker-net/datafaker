package net.datafaker.formats;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.Name;
import net.datafaker.sequence.FakeSequence;
import net.datafaker.transformations.Field;
import net.datafaker.transformations.JsonLinesTransformer;
import net.datafaker.transformations.JsonTransformer;
import net.datafaker.transformations.Schema;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.datafaker.TestStrings.lines;
import static net.datafaker.transformations.Field.compositeField;
import static net.datafaker.transformations.Field.field;
import static net.datafaker.transformations.Transformer.LINE_SEPARATOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.of;

class JsonTest {
    @Test
    void testJsonStream() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Object, ?> schema = Schema.of(
            field("Text", () -> faker.name().firstName()),
            field("Bool", () -> faker.bool().bool())
        );

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();
        Stream<CharSequence> json = transformer.generateStream(schema, 10);
        String output = json.collect(Collectors.joining(LINE_SEPARATOR));
        assertThat(output).isEqualTo(lines("""
            [
            {"Text": "Willis", "Bool": false},
            {"Text": "Carlena", "Bool": true},
            {"Text": "Stephnie", "Bool": true},
            {"Text": "Rutha", "Bool": true},
            {"Text": "Armand", "Bool": true},
            {"Text": "Margot", "Bool": false},
            {"Text": "Patrick", "Bool": false},
            {"Text": "Alphonse", "Bool": false},
            {"Text": "Louisa", "Bool": true},
            {"Text": "Caryn", "Bool": false}
            ]"""));
    }

    @Test
    void jsonLinesHaveOneObjectPerLine() {
        Schema<Integer, ?> schema = Schema.of(
            field("text", () -> "a\nb"),
            field("list", () -> List.of(1, 2)));
        JsonLinesTransformer<Integer> transformer = new JsonLinesTransformer<>();
        String line = "{\"text\": \"a\\nb\", \"list\": [1, 2]}";
        String twoLines = line + LINE_SEPARATOR + line;

        assertThat(transformer.generate(schema, 0)).isEmpty();
        assertThat(transformer.generate(schema, 1)).isEqualTo(line);
        assertThat(transformer.generate(schema, 2)).isEqualTo(twoLines);
        assertThat(transformer.generate(List.of(), schema)).isEmpty();
        assertThat(transformer.generateStream(schema, 2)).containsExactly(line, line);
    }

    @Test
    void jsonLinesUseInput() {
        Schema<Integer, ?> schema = Schema.of(field("number", (Integer input) -> input));

        assertThat(new JsonLinesTransformer<Integer>().generate(List.of(1, 2), schema))
            .isEqualTo("{\"number\": 1}" + LINE_SEPARATOR + "{\"number\": 2}");
    }

    @Test
    void testGenerateFromSchemaWithLimit() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Object, ?> schema = Schema.of(
            field("Text", () -> faker.name().firstName()),
            field("Bool", () -> faker.bool().bool())
        );

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();
        String json = transformer.generate(schema, 2);
        String expected = lines("""
            [
            {"Text": "Willis", "Bool": false},
            {"Text": "Carlena", "Bool": true}
            ]""");

        assertThat(json).isEqualTo(expected);
    }

    @Test
    void testGenerateFromFakeSequenceCollectionWithoutComma() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Integer, ?> schema = Schema.of(
            field("Number", integer -> integer),
            field("Password", integer -> faker.credentials().password(integer, integer))
        );

        JsonTransformer<Integer> transformer = JsonTransformer.<Integer>builder().withCommaBetweenObjects(false).build();
        FakeSequence<Integer> fakeSequence = faker.<Integer>collection()
            .suppliers(() -> faker.number().randomDigit())
            .len(5)
            .build();

        String json = transformer.generate(fakeSequence, schema);

        String expected = lines("""
            [
            {"Number": 3, "Password": "cu6"}
            {"Number": 6, "Password": "8p3woa"}
            {"Number": 7, "Password": "5wucd0g"}
            {"Number": 1, "Password": "6"}
            {"Number": 3, "Password": "i1k"}
            ]""");

        assertThat(json).isEqualTo(expected);
    }

    @Test
    void testGenerateFromFakeSequenceCollection() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Integer, ?> schema = Schema.of(
            field("Number", integer -> integer),
            field("Password", integer -> faker.credentials().password(integer, integer))
        );

        JsonTransformer<Integer> transformer = JsonTransformer.<Integer>builder().build();
        FakeSequence<Integer> fakeSequence = faker.<Integer>collection()
            .suppliers(() -> faker.number().randomDigit())
            .len(5)
            .build();

        String json = transformer.generate(fakeSequence, schema);

        String expected = lines("""
            [
            {"Number": 3, "Password": "cu6"},
            {"Number": 6, "Password": "8p3woa"},
            {"Number": 7, "Password": "5wucd0g"},
            {"Number": 1, "Password": "6"},
            {"Number": 3, "Password": "i1k"}
            ]""");

        assertThat(json).isEqualTo(expected);
    }

    @Test
    void testGenerateFromFakeSequenceStream() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Integer, ?> schema = Schema.of(
            field("Number", integer -> integer),
            field("Password", integer -> faker.credentials().password(integer, integer))
        );

        JsonTransformer<Integer> transformer = JsonTransformer.<Integer>builder().withCommaBetweenObjects(false).build();
        FakeSequence<Integer> fakeSequence = faker.<Integer>stream()
            .suppliers(() -> faker.number().randomDigit())
            .len(2)
            .build();

        String json = transformer.generate(fakeSequence, schema);

        String expected = lines("""
            [
            {"Number": 3, "Password": "u2n"}
            {"Number": 7, "Password": "gteddd9"}
            ]""");

        assertThat(json).isEqualTo(expected);
    }

    static Stream<JsonTransformer<Integer>> transformers() {
        return Stream.of(JsonTransformer.<Integer>builder().build(), new JsonLinesTransformer<>());
    }

    @ParameterizedTest
    @MethodSource("transformers")
    void testGenerateFromInfiniteFakeSequence(JsonTransformer<Integer> transformer) {
        BaseFaker faker = new BaseFaker(new Random(10L));
        Schema<Integer, ?> schema = Schema.of(
            field("Number", integer -> integer),
            field("Password", integer -> faker.credentials().password(integer, integer))
        );

        FakeSequence<Integer> fakeSequence = faker.<Integer>stream()
            .suppliers(() -> faker.number().randomDigit())
            .build();

        assertThatThrownBy(() -> transformer.generate(fakeSequence, schema))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("The sequence should be finite of size: FakeStream{minLength=-1, maxLength=-1, nullRate=0.0}");
    }

    @ParameterizedTest
    @MethodSource("generateTestSchema")
    void simpleJsonTestForJsonTransformer(Schema<String, String> schema, String expected) {
        JsonTransformer<String> transformer = JsonTransformer.<String>builder().build();
        assertThat(transformer.generate(schema, 1)).isEqualTo(expected);
    }

    @ParameterizedTest
    @MethodSource("generateTestSchema")
    void outputArrayJsonTestForJsonTransformer(
        Schema<String, String> schema, String expected) {
        JsonTransformer<String> transformer = JsonTransformer.<String>builder().build();

        assertThat(transformer.generate(schema, 2).replaceAll(System.lineSeparator(), ""))
            .isEqualTo("[" + expected + "," + expected + "]");
    }

    @ParameterizedTest
    @MethodSource("generateTestSchema")
    void outputWithoutCommaForJsonTransformer(
        Schema<String, String> schema, String expected) {
        JsonTransformer<String> transformer = JsonTransformer.<String>builder().withCommaBetweenObjects(false).build();

        assertThat(transformer.generate(schema, 2).replaceAll(System.lineSeparator(), ""))
            .isEqualTo("[" + expected + expected + "]");
    }

    private static Stream<Arguments> generateTestSchema() {
        return Stream.of(
            of(Schema.of(), "{}"),
            of(
                Schema.of(compositeField("key", new Field[]{field("key", () -> "value")})),
                "{\"key\": {\"key\": \"value\"}}"),
            of(Schema.of(field("key", () -> "value")), "{\"key\": \"value\"}"),
            of(Schema.of(field("number", () -> 123)), "{\"number\": 123}"),
            of(Schema.of(field("number", () -> 123.0)), "{\"number\": 123.0}"),
            of(Schema.of(field("number", () -> 123.123)), "{\"number\": 123.123}"),
            of(Schema.of(field("boolean", () -> true)), "{\"boolean\": true}"),
            of(Schema.of(field("nullValue", () -> null)), "{\"nullValue\": null}"),
            of(
                Schema.of(field("array", () -> new @Nullable String[]{null, "test", "123"})),
                "{\"array\": [null, \"test\", \"123\"]}"),
            of(
                Schema.of(field("array", () -> new Integer[]{123, 456, 789})),
                "{\"array\": [123, 456, 789]}"),
            of(
                Schema.of(field("array", () -> new Object[]{"test", 456, true})),
                "{\"array\": [\"test\", 456, true]}"),
            of(Schema.of(field("emptyarray", () -> new Long[]{})), "{\"emptyarray\": []}"),
            of(Schema.of(field("emptyarray", Collections::emptyList)), "{\"emptyarray\": []}"),
            of(
                Schema.of(field("es\"ca\"ped", () -> "va\"lu\"e")),
                "{\"es\\\"ca\\\"ped\": \"va\\\"lu\\\"e\"}"),
            of(
                Schema.of(
                    field("key", () -> "value"),
                    compositeField("nested", new Field[]{field("nestedkey", () -> "nestedvalue")})),
                "{\"key\": \"value\", \"nested\": {\"nestedkey\": \"nestedvalue\"}}"));
    }

    @Test
    void jsonWithDifferentFieldFormatsInOneObjectTest() {
        BaseFaker faker = new BaseFaker(new Random(10L));
        final int limit = 2;
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        String json = transformer.generate(
            faker.collection().minLen(limit).maxLen(limit)
                .suppliers(faker::name)
                .build(), Schema.<Object, Object>of(
                field("text", () -> faker.name().firstName()),
                field("array", () ->
                    faker
                        .collection()
                        .suppliers(() -> faker.phoneNumber().phoneNumber())
                        .maxLen(3)
                        .generate()
                )
            ));

        int numberOfLines = 0;
        for (int i = 0; i < json.length(); i++) {
            if (json.regionMatches(i, "},", 0, "},".length())) {
                numberOfLines++;
            }
        }
        assertThat(numberOfLines).isEqualTo(limit - 1);
    }

    @Test
    void jsonObjectCollectionTest() {
        JsonTransformer<Name> transformer = JsonTransformer.<Name>builder().build();

        String json = transformer.generate(
            Schema.of(
                field("text", () -> "Mrs. Brian Braun"),
                field("objectCollection", () -> List.of(
                        compositeField(null, new Field[]{
                                field("country", () -> "Denmark"),
                                field("city", () -> "Port Angel")
                            }
                        ),
                        compositeField(null, new Field[]{
                                field("two", () -> "Denmark"),
                                field("one", () -> "Port Angel")
                            }
                        )
                    )
                )
            ), 1);
        assertThat(json).isEqualTo("""
            {"text": "Mrs. Brian Braun", "objectCollection": [{"country": "Denmark", "city": "Port Angel"}, {"two": "Denmark", "one": "Port Angel"}]}""");
    }

    @Test
    void jsonCollectionOfCollectionsTest() {
        JsonTransformer<Name> transformer = JsonTransformer.<Name>builder().build();

        String json = transformer.generate(
            Schema.of(
                field("text", () -> "Mrs. Brian Braun"),
                field("objectCollection", () -> List.of(
                        List.of(
                            List.of(
                                compositeField(null, new Field[]{
                                        field("country", () -> "Denmark"),
                                        field("city", () -> "Port Angel")
                                    }
                                ),
                                compositeField(null, new Field[]{
                                        field("two", () -> "Denmark"),
                                        field("one", () -> "Port Angel")
                                    }
                                )
                            )
                        )
                    )
                )
            ), 1);
        assertThat(json).isEqualTo("""
            {"text": "Mrs. Brian Braun", "objectCollection": [[[{"country": "Denmark", "city": "Port Angel"}, {"two": "Denmark", "one": "Port Angel"}]]]}""");
    }

    private static Map.Entry<Supplier<String>, Supplier<Object>> entry(
        Supplier<String> key, Supplier<Object> value) {
        return new AbstractMap.SimpleEntry<>(key, value);
    }

    @SafeVarargs
    private static Map<Supplier<String>, Supplier<Object>> map(
        Map.Entry<Supplier<String>, Supplier<Object>>... entries) {
        Map<Supplier<String>, Supplier<Object>> map = new LinkedHashMap<>();
        for (var entry : entries) {
            map.put(entry.getKey(), entry.getValue());
        }
        return map;
    }
}
