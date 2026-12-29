package net.datafaker.transformations;

import static net.datafaker.transformations.Field.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class JsonTransformerTest{

    private final Faker faker = new Faker();

    @Test
    void separatesObjectsWithoutCommasInTheSameWayInBothBatchEntryPoints() {
        JsonTransformer<Object> transformer = JsonTransformer.builder().withCommaBetweenObjects(false).build();
        Schema<Object, ?> schema = Schema.of(field("value", () -> "x"));
        String row = "{\"value\": \"x\"}";
        String expected = String.join(System.lineSeparator(), "[", row, row, "]");

        assertThat(transformer.generate(schema, 2)).isEqualTo(expected);
        assertThat(transformer.generate(List.of(1, 2), schema)).isEqualTo(expected);
    }

    @Test
    void preservesEscapingInBothBatchEntryPoints() {
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();
        Schema<Object, ?> schema = Schema.of(field("value", () -> List.of("\u001f東京/\n\"")));
        String row = "{\"value\": [\"\\u001F東京\\/\\n\\\"\"]}";
        String expected = String.join(System.lineSeparator(), "[", row + ",", row, "]");

        assertThat(transformer.generate(schema, 2)).isEqualTo(expected);
        assertThat(transformer.generate(List.of(1, 2), schema)).isEqualTo(expected);
    }

    @Test
    void primitiveArraysAreWrittenAsJsonArrays() {
        Schema<Object, ?> schema = Schema.of(
            field("ints", () -> new int[]{1, 2}),
            field("doubles", () -> new double[]{0.5}),
            field("booleans", () -> new boolean[]{true, false}),
            field("chars", () -> new char[]{'a'}),
            field("empty", () -> new long[0]));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo(
            "{\"ints\": [1, 2], \"doubles\": [0.5], \"booleans\": [true, false], \"chars\": [\"a\"], \"empty\": []}");
    }

    @Test
    void numericValuesAreRepresentedAsNumbersInJson() {
        Schema<Object, ?> schema = Schema.of(
            field("int", () -> 67),
            field("long", () -> 67000000000067L),
            field("short", () -> (short) 42),
            field("float", () -> 1.25f),
            field("double", () -> 0.67d),
            field("byte", () -> (byte) -12),
            field("bigDecimal", () -> new BigDecimal("-1000.99")),
            field("bigInteger", () -> new BigInteger("-2000000000")),
            field("boolean", () -> true),
            field("text", () -> "1.25"));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1))
            .isEqualToIgnoringNewLines("""
                {"int": 67, "long": 67000000000067,
                 "short": 42, "float": 1.25, "double": 0.67, "byte": -12,
                 "bigDecimal": -1000.99, "bigInteger": -2000000000,
                 "boolean": true,
                 "text": "1.25"}""");
    }

    @Test
    void numericValuesInCollectionsAreRepresentedAsNumbersInJson() {
        Schema<Object, ?> schema = Schema.of(
            field("values", () -> List.of(
                67, 67000000000067L, (short) 42, -1.25f, -0.67d, (byte) 12,
                new BigDecimal("-1000.99"), new BigInteger("-2000000000"),
                false,
                "1.25"
            )));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1))
            .isEqualTo("{\"values\": [67, 67000000000067, 42, -1.25, -0.67, 12, -1000.99, -2000000000, false, \"1.25\"]}");
    }

    @Test
    void nonFiniteFloatsRemainStrings() {
        Schema<Object, ?> schema = Schema.of(
            field("values", () -> List.of(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1))
            .isEqualTo("{\"values\": [\"NaN\", \"Infinity\", \"-Infinity\"]}");
    }

    @Test
    void nonFiniteDoublesRemainStrings() {
        Schema<Object, ?> schema = Schema.of(
            field("values", () -> List.of(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1))
            .isEqualTo("{\"values\": [\"NaN\", \"Infinity\", \"-Infinity\"]}");
    }

    @Test
    void issue1556Double() {
        // Given
        double aDouble = faker.number().randomDouble(3, 1, 2);
        Schema<Object, ?> schema = Schema.of(
                field("Dbl", () -> aDouble));
        // When
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();
        String json = transformer.generate(schema, 1);
        // Then - Number not quoted
        assertThat(json).isEqualTo("{\"Dbl\": %s}".formatted(aDouble));
    }

    @Test
    void issue1556BigDecimal() {
        // Given
        BigDecimal aBigDec = BigDecimal.valueOf(faker.number().randomDouble(7, 1, 2));
        Schema<Object, ?> schema = Schema.of(
                field("BigDecimal", () -> aBigDec));
        // When
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();
        String json = transformer.generate(schema, 1);
        // Then - Number not quoted
        assertThat(json).isEqualTo("{\"BigDecimal\": %s}".formatted(aBigDec));
    }

    @Test
    void stringsThatLookLikeNestedJsonExpressionsAreStillQuoted() {
        Schema<Object, ?> schema = Schema.of(field("value", () -> "#{json\"broken"));

        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo("{\"value\": \"#{json\\\"broken\"}");
    }

    @Test
    void rejectsNullFieldName() {
        Schema<Object, ?> schema = Schema.of(field(null, () -> 1));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThatThrownBy(() -> transformer.generate(schema, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void writesMapsAsJsonObjects() {
        Map<Object, Object> map = new LinkedHashMap<>();
        map.put("text", "a\"b");
        map.put("none", null);
        map.put("list", List.of(1, Map.of("x", true)));
        map.put("nested", Map.of("y", 2.5));
        map.put("empty", Map.of());
        Schema<Object, ?> schema = Schema.of(field("value", () -> map));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo(
            "{\"value\": {\"text\": \"a\\\"b\", \"none\": null, \"list\": [1, {\"x\": true}], \"nested\": {\"y\": 2.5}, \"empty\": {}}}");
    }

    @Test
    void writesSchemaValueAsJsonObject() {
        Schema<Object, ?> address = Schema.of(field("city", () -> "Paris"));
        Schema<Object, ?> schema = Schema.of(field("address", () -> address));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo("{\"address\": {\"city\": \"Paris\"}}");
    }

    @Test
    void writesStreamsAsJsonArrays() {
        Schema<Object, ?> schema = Schema.of(
            field("values", () -> Stream.of(1, "a", Map.of("x", true))),
            field("empty", () -> Stream.empty()));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo("{\"values\": [1, \"a\", {\"x\": true}], \"empty\": []}");
    }

    @Test
    void closesStreamsAfterWritingTheirElements() {
        List<String> events = new ArrayList<>();
        Schema<Object, ?> schema = Schema.of(field("values", () -> Stream.of(1, 2).map(i -> {
            events.add("open " + i);
            return Stream.of(i).onClose(() -> events.add("close " + i));
        }).onClose(() -> events.add("close outer"))));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1)).isEqualTo("{\"values\": [[1], [2]]}");
        assertThat(events).containsExactly("open 1", "close 1", "open 2", "close 2", "close outer");
    }

    @Test
    void acceptsStreamsUpToTheLimit() {
        Schema<Object, ?> schema = Schema.of(field("values", () -> Stream.generate(() -> 1).limit(100_000)));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThat(transformer.generate(schema, 1))
            .isEqualTo("{\"values\": [" + String.join(", ", Collections.nCopies(100_000, "1")) + "]}");
    }

    @Test
    void rejectsEndlessStreams() {
        AtomicBoolean closed = new AtomicBoolean();
        Schema<Object, ?> schema = Schema.of(field("values",
            () -> Stream.generate(() -> 1).onClose(() -> closed.set(true))));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThatThrownBy(() -> transformer.generate(schema, 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("JSON stream exceeds 100000 elements");
        assertThat(closed).isTrue();
    }

    @Test
    void stopsReadingFlatMappedStreamsAtTheLimit() {
        AtomicInteger read = new AtomicInteger();
        Schema<Object, ?> schema = Schema.of(field("values",
            () -> Stream.of(0).flatMap(x -> Stream.generate(read::incrementAndGet).limit(200_000))));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThatThrownBy(() -> transformer.generate(schema, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(read).hasValueLessThan(200_000);
    }

    @ParameterizedTest
    @MethodSource("invalidMapKeys")
    void rejectsInvalidMapKeys(List<?> keys) {
        Map<Object, Object> map = new LinkedHashMap<>();
        keys.forEach(key -> map.put(key, "x"));
        Schema<Object, ?> schema = Schema.of(field("value", () -> map));
        JsonTransformer<Object> transformer = JsonTransformer.builder().build();

        assertThatThrownBy(() -> transformer.generate(schema, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Stream<List<?>> invalidMapKeys() {
        return Stream.of(
            Collections.singletonList(null),
            Arrays.asList(null, "null"),
            Arrays.asList("null", null),
            List.of(1, "1"),
            List.of(1),
            List.of(1.5),
            List.of(true));
    }
}
