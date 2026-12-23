package net.datafaker.transformations;


import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public class Schema<IN, OUT> {
    private final Field<IN, OUT>[] fields;

    protected Schema(Field<IN, OUT>[] fields) {
        this.fields = fields;
    }

    public Field<IN, OUT>[] getFields() {
        return fields;
    }

    @SafeVarargs
    public static <IN, OUT> Schema<IN, OUT> of(Field<IN, OUT>... fields) {
        return new Schema<>(fields);
    }

    /**
     * Returns the nested schema if the element of a collection is a field that has one, or else the element itself.
     */
    @Nullable
    static Object unwrapElement(@Nullable Object element) {
        if (element instanceof Field<?, ?> field) {
            Schema<?, ?> nested = field.asSchema();
            return nested != null ? nested : element;
        }
        return element;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Schema<?, ?> schema)) return false;

        return Arrays.equals(fields, schema.fields);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(fields);
    }
}
