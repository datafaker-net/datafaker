package net.datafaker.transformations;

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class JavaObjectTransformer implements Transformer<Object, Object> {
    private static final ClassValue<ConstructionPlan> PLANS = new ClassValue<>() {
        @Override
        protected ConstructionPlan computeValue(Class<?> type) {
            if (type.isRecord()) {
                RecordComponent[] components = type.getRecordComponents();
                Class<?>[] componentTypes = Arrays.stream(components)
                    .map(RecordComponent::getType)
                    .toArray(Class<?>[]::new);
                try {
                    return new ConstructionPlan(type.getDeclaredConstructor(componentTypes), null, components);
                } catch (NoSuchMethodException e) {
                    throw new RuntimeException("Failed to initialize class " + type.getName(), e);
                }
            }

            Constructor<?>[] constructors = type.getConstructors();
            for (Constructor<?> constructor : constructors) {
                if (constructor.getParameterCount() == 0) {
                    return new ConstructionPlan(constructor, declaredFields(type), null);
                }
            }
            if (constructors.length == 0) {
                throw new RuntimeException("Failed to initialize class " + type.getName() + ", no appropriate public constructor found");
            }
            return new ConstructionPlan(constructors[0], null, null);
        }
    };

    private Optional<Object> sourceClazz = Optional.empty();

    @Override
    public Object apply(Object input, Schema<Object, ?> schema) {
        Class<?> clazz = input instanceof Class<?> inputClass ? inputClass : input.getClass();
        Object target = input == clazz ? newInstance(clazz) : input;
        return fill(clazz, target, target, schema);
    }

    // null if the object can only be filled by its constructor
    @Nullable
    private static Object newInstance(Class<?> clazz) {
        ConstructionPlan plan = PLANS.get(clazz);
        if (plan.declaredFields() == null) {
            return null;
        }
        try {
            return plan.constructor().newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException(e);
        }
    }

    private Object fill(Class<?> clazz, @Nullable Object target, @Nullable Object input, Schema<Object, ?> schema) {
        ConstructionPlan plan = PLANS.get(clazz);
        Map<String, Field> declaredFields = plan.declaredFields();
        if (declaredFields == null) {
            return getObject(schema, input, plan);
        }
        setFields(target, input, declaredFields, schema);
        return target;
    }

    @Nullable
    private Object valueOf(net.datafaker.transformations.Field<Object, ?> field, @Nullable Object input, Class<?> type) {
        Schema<Object, ?> nested = field.asSchema();
        return nested == null ? field.transform(input) : fill(type, newInstance(type), input, nested);
    }

    private static Map<String, Field> declaredFields(Class<?> type) {
        return Stream.of(type.getDeclaredFields()).collect(Collectors.toMap(Field::getName, Function.identity()));
    }

    private void setFields(Object target, @Nullable Object input, Map<String, Field> declaredFields, Schema<Object, ?> schema) {
        for (net.datafaker.transformations.Field<Object, ?> field : schema.getFields()) {
            Field declaredField = declaredFields.get(field.getName());
            if (declaredField == null) {
                throw new IllegalArgumentException(
                    "Field '%s' not found in class %s".formatted(field.getName(), target.getClass().getName()));
            }
            declaredField.setAccessible(true);
        }
        for (net.datafaker.transformations.Field<Object, ?> field : schema.getFields()) {
            try {
                Field declaredField = declaredFields.get(field.getName());
                declaredField.set(target, valueOf(field, input, declaredField.getType()));
            } catch (IllegalAccessException e) {
                throw new RuntimeException("Failed to transform field " + field, e);
            }
        }
    }

    @Override
    public Collection<Object> generate(Iterable<Object> input, Schema<Object, ?> schema) {
        if (input instanceof FakeSequence<?> fakeSequence && fakeSequence.isInfinite()) {
            throw new IllegalArgumentException("Should be finite size: " + fakeSequence);
        }

        Collection<Object> result = new ArrayList<>();
        for (Object element : input) {
            result.add(apply(element, schema));
        }
        return result;
    }

    public JavaObjectTransformer from(Class<?> input) {
        sourceClazz = Optional.of(input);
        return this;
    }

    /**
     * The output is tied to provided Class source.
     * An empty source will output an empty stream.
     *
     * Configure available input with {@link #from(Class source)}.
     */
    @Override
    public Stream<Object> generateStream(final Schema<Object, ?> schema, long limit) {
        if(sourceClazz.isEmpty())
            return Stream.empty();
        else
            return Stream
                .generate(() -> apply(sourceClazz.get(), schema))
                .limit(limit);
    }

    @Override
    public void writeToOutputStream(OutputStream outputStream, Schema<Object, ?> schema, long limit) {
        // Before implementing please provide a valid use case
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public Collection<Object> generate(Schema<Object, ?> schema, int limit) {
        return this.generateStream(schema, limit).toList();
    }

    @Override
    public String getStartStream(Schema<Object, ?> schema) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String getEndStream() {
        throw new UnsupportedOperationException();
    }

    private Object getObject(Schema<Object, ?> schema, Object result, ConstructionPlan plan) {
        final Constructor<?> recordConstructor = plan.constructor();
        final net.datafaker.transformations.Field<Object, ?>[] fields = schema.getFields();
        final Class<?>[] types = recordConstructor.getParameterTypes();
        if (fields.length != types.length) {
            throw new IllegalArgumentException("%s expects %s fields, but schema has %s"
                .formatted(recordConstructor.getDeclaringClass().getName(), types.length, fields.length));
        }
        final @Nullable Object[] values = new Object[fields.length];
        for (int i = 0; i < fields.length; i++) {
            // only records keep the names of their constructor parameters
            var field = plan.components() == null
                ? fields[i]
                : findField(fields, plan.components()[i].getName(), recordConstructor.getDeclaringClass());
            values[i] = valueOf(field, result, types[i]);
        }

        try {
            return recordConstructor.newInstance(values);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException("Failed to instantiate " + recordConstructor.getDeclaringClass().getName(), e);
        }
    }

    private static net.datafaker.transformations.Field<Object, ?> findField(
        net.datafaker.transformations.Field<Object, ?>[] fields, String name, Class<?> type) {
        for (net.datafaker.transformations.Field<Object, ?> field : fields) {
            if (name.equals(field.getName())) {
                return field;
            }
        }
        throw new IllegalArgumentException("Schema has no field '%s' of %s".formatted(name, type.getName()));
    }

    private record ConstructionPlan(Constructor<?> constructor,
                                    @Nullable Map<String, Field> declaredFields,
                                    RecordComponent @Nullable [] components) {
    }
}
