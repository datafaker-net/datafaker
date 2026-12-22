package net.datafaker.transformations;

import net.datafaker.providers.base.AbstractProvider;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public class CompositeField<MyObject extends AbstractProvider<?>, MyType> extends Schema<MyObject, MyType> implements Field<MyObject, MyType> {
    @Nullable
    private final String name;

    public CompositeField(@Nullable String name, Field<MyObject, MyType>[] fields) {
        super(fields);
        this.name = name;
    }

    @Nullable
    @Override
    public String getName() {
        return name;
    }

    @Nullable
    @Override
    public MyType transform(@Nullable MyObject input) {
        return null;
    }

    @Override
    public Schema<MyObject, MyType> asSchema() {
        return this;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CompositeField<?, ?> that)) return false;
        if (!super.equals(o)) return false;

        return Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        int result = super.hashCode();
        result = 31 * result + (name != null ? name.hashCode() : 0);
        return result;
    }
}
