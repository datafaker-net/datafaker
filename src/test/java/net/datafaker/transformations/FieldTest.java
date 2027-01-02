package net.datafaker.transformations;

import net.datafaker.providers.base.Name;
import net.datafaker.transformations.sql.SqlDialect;
import net.datafaker.transformations.sql.SqlTransformer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.datafaker.TestStrings.lines;
import static net.datafaker.transformations.Field.compositeField;
import static net.datafaker.transformations.Field.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FieldTest {
    @Test
    void simpleFieldIsNotASchema() {
        Field<Name, String> field = field("name", () -> "Jane");

        assertThat(field.asSchema()).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void compositeFieldIsItsOwnSchema() {
        CompositeField<Name, Object> field = compositeField("address", new Field[]{field("zip", () -> 123)});

        assertThat(field.asSchema()).isSameAs(field);
    }

    @Test
    void yamlNestsSchemaOfCustomField() {
        assertThat(new YamlTransformer<String>().apply("Jane", SCHEMA)).isEqualTo(lines("""
            person:
              name: Jane
            """));
    }

    @Test
    void yamlNestsSchemaOfCustomFieldInList() {
        assertThat(new YamlTransformer<String>().apply("Jane", LIST_SCHEMA)).isEqualTo(
            new YamlTransformer<String>().apply("Jane", PLAIN_LIST_SCHEMA));
    }

    @Test
    void tomlNestsSchemaOfCustomField() {
        assertThat(new TomlTransformer<String>().apply("Jane", SCHEMA).toString()).isEqualToIgnoringNewLines("""
            [person]
            name = "Jane"
            """);
    }

    @Test
    void tomlNestsSchemaOfCustomFieldInList() {
        TomlTransformer<String> transformer = new TomlTransformer<String>();

        assertThat(transformer.apply("Jane", LIST_SCHEMA)).hasToString(
            transformer.apply("Jane", PLAIN_LIST_SCHEMA).toString());
    }

    @Test
    void jsonNestsSchemaOfCustomField() {
        JsonTransformer<String> transformer = JsonTransformer.<String>builder().build();

        assertThat(transformer.apply("Jane", SCHEMA)).isEqualTo("{\"person\": {\"name\": \"Jane\"}}");
        assertThat(transformer.apply("Jane", LIST_SCHEMA)).isEqualTo("{\"people\": [{\"name\": \"Jane\"}]}");
        assertThat(transformer.apply("Jane", PLAIN_LIST_SCHEMA)).isEqualTo("{\"people\": [{\"name\": \"Jane\"}]}");
    }

    @Test
    void xmlNestsSchemaOfCustomField() {
        XmlTransformer<String> transformer = XmlTransformer.<String>builder().build();

        assertThat(transformer.apply("Jane", SCHEMA)).hasToString("<person name=\"Jane\"/>");
    }

    @Test
    void xmlNestsSchemaOfCustomFieldInList() {
        XmlTransformer<String> transformer = XmlTransformer.<String>builder().build();

        assertThat(transformer.apply("Jane", LIST_SCHEMA)).hasToString("<people><person name=\"Jane\"/></people>");
    }

    @Test
    void xmlNestsSchemaOfCustomFieldInCustomField() {
        XmlTransformer<String> transformer = XmlTransformer.<String>builder().build();
        Schema<String, ?> schema = Schema.of(new SchemaField("outer", SCHEMA));

        assertThat(transformer.apply("Jane", schema)).hasToString("<outer><person name=\"Jane\"/></outer>");
    }

    @Test
    void sqlNestsSchemaOfCustomField() {
        SqlTransformer<String> transformer = SqlTransformer.<String>builder().dialect(SqlDialect.POSTGRES).build();

        assertThat(transformer.apply("Jane", SCHEMA)).asString().endsWith("VALUES (ROW('Jane'))");
    }

    @Test
    void sqlRequiresDialectForSchemaOfCustomField() {
        SqlTransformer<String> transformer = SqlTransformer.<String>builder().build();

        assertThatThrownBy(() -> transformer.apply("Jane", SCHEMA))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("SQL dialect is unknown, cannot use composite prefix in SQL");
    }

    private static final Schema<String, Object> PERSON = Schema.of(field("name", (String input) -> input));
    private static final Schema<String, Object> SCHEMA = Schema.of(new SchemaField("person", PERSON));
    private static final Schema<String, Object> LIST_SCHEMA =
        Schema.of(field("people", () -> List.of(new SchemaField("person", PERSON))));
    private static final Schema<String, Object> PLAIN_LIST_SCHEMA = Schema.of(field("people", () -> List.of(PERSON)));

    /**
     * A field that has a schema but does not extend {@link CompositeField}.
     */
    private record SchemaField(String name, Schema<String, ?> schema) implements Field<String, Object> {
        @Override
        public String getName() {
            return name;
        }

        @Override
        public Object transform(@Nullable String input) {
            return "transform() must not be used";
        }

        @Override
        public Schema<String, ?> asSchema() {
            return schema;
        }
    }
}
