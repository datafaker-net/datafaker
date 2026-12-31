package net.datafaker.formats;

import net.datafaker.providers.base.BaseFaker;
import net.datafaker.providers.base.Name;
import net.datafaker.transformations.Field;
import net.datafaker.transformations.Schema;
import net.datafaker.transformations.YamlTransformer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static net.datafaker.TestStrings.lines;
import static net.datafaker.transformations.Field.compositeField;
import static net.datafaker.transformations.Field.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.of;

class YamlTest {

    @ParameterizedTest
    @MethodSource("generateTestSchema")
    void simpleYamlTest(Schema<String, String> schema, String expected) {
        YamlTransformer<String> yamlTransformer = new YamlTransformer<>();
        assertThat(yamlTransformer.generate(schema, 1)).isEqualTo(expected);
    }

    private static Stream<Arguments> generateTestSchema() {
        return Stream.of(
            of(Schema.of(), ""),
            of(Schema.of(field("key", () -> "value")), lines("""
                key: value
                """)),
            of(Schema.of(field("number", () -> 123)), lines("""
                number: 123
                """)),
            of(Schema.of(field("number", () -> BigDecimal.valueOf(123.0))), lines("""
                number: 123.0
                """)),
            of(Schema.of(field("number", () -> BigDecimal.valueOf(123.123))), lines("""
                number: 123.123
                """)),
            of(Schema.of(field("boolean", () -> true)), lines("""
                boolean: true
                """)),
            of(Schema.of(field("nullValue", () -> null)), lines("""
                nullValue: null
                """)),
            of(Schema.of(field("array", () -> new @Nullable String[]{null, "test", "123"})), lines("""
                array:
                  - null
                  - test
                  - "123"
                """)),
            of(Schema.of(field("array", () -> new Integer[]{123, 456, 789})), lines("""
                array:
                  - 123
                  - 456
                  - 789
                """)),
            of(Schema.of(field("array", () -> new Object[]{"test", 456, true})), lines("""
                array:
                  - test
                  - 456
                  - true
                """)),
            of(Schema.of(field("array", () -> new int[]{123, 456, 789})), lines("""
                array:
                  - 123
                  - 456
                  - 789
                """)),
            of(Schema.of(field("array", () -> new double[]{1.5, 2.0})), lines("""
                array:
                  - 1.5
                  - 2.0
                """)),
            of(Schema.of(field("array", () -> new boolean[]{true, false})), lines("""
                array:
                  - true
                  - false
                """)),
            of(Schema.of(field("emptyarray", () -> new Long[]{})), lines("""
                emptyarray:
                """)),
            of(Schema.of(field("emptyarray", () -> new long[]{})), lines("""
                emptyarray:
                """)),
            of(Schema.of(field("emptyarray", Collections::emptyList)), lines("""
                emptyarray:
                """)),
            of(Schema.of(field("matrix", () -> new int[][]{{1, 2}, {3}})), lines("""
                matrix:
                  -
                    - 1
                    - 2
                  -
                    - 3
                """)),
            of(Schema.of(field("matrix", () -> List.of(new int[]{1, 2}, List.of("a", "b")))), lines("""
                matrix:
                  -
                    - 1
                    - 2
                  -
                    - a
                    - b
                """)),
            of(Schema.of(field("key", () -> "value"),
                    field("nested", () -> Schema.of(field("nestedkey", () -> "nestedvalue")))),
                lines("""
                    key: value
                    nested:
                      nestedkey: nestedvalue
                    """)),
            of(Schema.of(field("key", () -> "value"),
                    field("nested",
                        () -> Schema.of(field("nestedkey", () -> "nestedvalue"),
                            field("nested2", () -> Schema.of(field("nestedkey2", () -> "nestedvalue2")))))),
                lines("""
                    key: value
                    nested:
                      nestedkey: nestedvalue
                      nested2:
                        nestedkey2: nestedvalue2
                    """)),
            of(Schema.of(field("key", () -> "value"),
                    compositeField("nested", new Field[]{
                        field("nestedkey", () -> "nestedvalue"),
                        compositeField("nested2", new Field[]{field("nestedkey2", () -> "nestedvalue2")})})),
                lines("""
                    key: value
                    nested:
                      nestedkey: nestedvalue
                      nested2:
                        nestedkey2: nestedvalue2
                    """))
        );
    }

    @Test
    void nestedFieldsAreTransformedFromTheInput() {
        Schema<String, Object> schema = Schema.of(
            field("name", (String input) -> input),
            compositeField("composite", new Field[]{field("upper", (String input) -> input.toUpperCase(Locale.ROOT))}),
            field("schema", () -> Schema.of(field("length", String::length))));

        assertThat(new YamlTransformer<String>().generate(List.of("abc"), schema)).isEqualTo(lines("""
            name: abc
            composite:
              upper: ABC
            schema:
              length: 3
            """));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 4, 8})
    void generateFromFakeSequence(int limit) {
        final BaseFaker faker = new BaseFaker();
        Schema<Name, String> schema = Schema.of(field("firstName", Name::firstName));

        YamlTransformer<Name> transformer = new YamlTransformer<>();
        String yaml =
            transformer.generate(
                faker.<Name>collection().suppliers(faker::name).maxLen(limit).build(),
                schema);

        int numberOfLines = 0;
        for (int i = 0; i < yaml.length(); i++) {
            if (yaml.regionMatches(i, System.lineSeparator(), 0, System.lineSeparator().length())) {
                numberOfLines++;
            }
        }

        assertThat(numberOfLines).isEqualTo((limit * (schema.getFields().length + 1)) - 1);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 4, 8})
    void generateFromFakeSequenceWithCollection(int limit) {
        final BaseFaker faker = new BaseFaker();
        Schema<Name, List<String>> schema = Schema.of(field("firstNames", name -> IntStream.rangeClosed(1, limit)
            .mapToObj(it -> name.firstName()).toList()));

        YamlTransformer<Name> transformer = new YamlTransformer<>();
        String yaml =
            transformer.generate(
                faker.<Name>collection().suppliers(faker::name).maxLen(1).build(),
                schema);

        int numberOfLines = 0;
        for (int i = 0; i < yaml.length(); i++) {
            if (yaml.regionMatches(i, System.lineSeparator(), 0, System.lineSeparator().length())) {
                numberOfLines++;
            }
        }

        assertThat(numberOfLines).isEqualTo(limit + 1);
    }

    @SafeVarargs
    private static Map<Supplier<String>, Supplier<Object>> map(Map.Entry<Supplier<String>, Supplier<Object>>... entries) {
        Map<Supplier<String>, Supplier<Object>> map = new LinkedHashMap<>();
        for (var entry : entries) {
            map.put(entry.getKey(), entry.getValue());
        }
        return map;
    }

    @ParameterizedTest
    @ValueSource(strings = {"01234", "2026-12-26", "no", "null", "", "#876F4F", "a #b", "Banjo-Kazooie: Nuts & Bolts",
        "ends with:", "- a", "%a", "\"quoted\"", "C:\\a: \"b\"", "two\nlines", "a\u2028b", "\u0007", " a ", "plain text", "http://localhost",
        "10:15", "10:15:30", "-1:30", "10:15:30.5", "08:30", "\uFFFE", "a\uFFFFb", "\"a\uFFFE\uFFFF\""})
    void stringsAreReadBackAsTheSameString(String value) {
        String yaml = new YamlTransformer<>().generate(Schema.of(field("key", () -> value), field("list", () -> List.of(value))), 1);

        Map<String, Object> result = new Yaml().load(yaml);

        assertThat(result).isEqualTo(Map.of("key", value, "list", List.of(value)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10:15", "10:15:30", "10:15:30.500", "08:30", "00:00"})
    void timesAreReadBackAsTheSameText(LocalTime value) {
        String yaml = new YamlTransformer<>().generate(Schema.of(field("key", () -> value), field("list", () -> List.of(value))), 1);

        Map<String, Object> result = new Yaml().load(yaml);

        assertThat(result).isEqualTo(Map.of("key", value.toString(), "list", List.of(value.toString())));
    }

    @Test
    void onlyNumbersAndBooleansAndDatesStayUnquoted() {
        YamlTransformer<Object> transformer = new YamlTransformer<>();
        Schema<Object, ?> schema = Schema.of(
            field("number", () -> 1234),
            field("text", () -> "01234"),
            field("boolean", () -> true),
            field("booleanText", () -> "true"),
            field("date", () -> LocalDate.of(2026, 12, 26)),
            field("dateText", () -> "2026-12-26"),
            // any other object is written like its toString()
            field("character", () -> '7'),
            field("uuid", () -> new UUID(0, 1)),
            field("mixed", () -> List.of(1234, "1234"))
        );

        assertThat(transformer.generate(schema, 1)).isEqualTo(lines("""
            number: 1234
            text: "01234"
            boolean: true
            booleanText: "true"
            date: 2026-12-26
            dateText: "2026-12-26"
            character: "7"
            uuid: 00000000-0000-0000-0000-000000000001
            mixed:
              - 1234
              - "1234"
            """));
    }
}
