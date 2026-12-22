package net.datafaker.transformations;

import net.datafaker.providers.base.Name;
import org.junit.jupiter.api.Test;

import static net.datafaker.transformations.Field.compositeField;
import static net.datafaker.transformations.Field.field;
import static org.assertj.core.api.Assertions.assertThat;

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
}
