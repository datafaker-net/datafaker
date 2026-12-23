package net.datafaker.transformations;

import net.datafaker.providers.base.AbstractProvider;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Supplier;

public interface Field<IN, OUT> {
    @Nullable
    String getName();

    @Nullable
    OUT transform(@Nullable IN input);

    /**
     * Returns the schema to nest as the value of this field, as for a {@link CompositeField},
     * or {@code null} if the value comes from {@link #transform}.
     * <p>
     * If the result is not {@code null}, {@link #transform} is not used for the value.
     * The JSON, SQL, TOML, XML and YAML transformers follow this. CSV rows and Java objects have no nested
     * schemas, so {@link CsvTransformer} and {@link JavaObjectTransformer} do not call this method.
     */
    @Nullable
    default Schema<IN, ?> asSchema() {
        return null;
    }

    static <MyObject, MyType> SimpleField<MyObject, MyType> field(
        String name, Function<MyObject, MyType> transform) {
        return new SimpleField<>(name, transform);
    }

    static <MyObject, MyType> SimpleField<MyObject, MyType> field(
        @Nullable String name, Supplier<@Nullable MyType> supplier) {
        return new SimpleField<>(name, supplier);
    }

    static <MyObject extends AbstractProvider<?>, MyType>
    CompositeField<MyObject, MyType> compositeField(
        @Nullable String name, Field<MyObject, MyType>[] fields) {
        return new CompositeField<>(name, fields);
    }

}
