package net.datafaker.transformations;

import net.datafaker.internal.helper.NestedJsonExpression;
import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class JsonTransformer<IN> implements Transformer<IN, CharSequence> {

    private static final String[] ESCAPES = createEscapes();
    private static final int MAX_STREAM_ELEMENTS = 100_000;
    private final boolean commaBetweenObjects;

    private JsonTransformer(boolean commaBetweenObjects) {
        this.commaBetweenObjects = commaBetweenObjects;
    }

    public static <IN> JsonTransformer.JsonTransformerBuilder<IN> builder() {
        return new JsonTransformer.JsonTransformerBuilder<>();
    }

    @Override
    public String apply(@Nullable IN input, Schema<IN, ?> schema) {
        StringBuilder sb = new StringBuilder();
        appendObject(sb, input, schema);
        return sb.toString();
    }

    private void appendObject(StringBuilder sb, @Nullable IN input, Schema<IN, ?> schema) {
        Field<IN, ?>[] fields = schema.getFields();
        sb.append('{');
        for (int i = 0; i < fields.length; i++) {
            String name = fields[i].getName();
            if (name == null) {
                throw new IllegalArgumentException("JSON field name must not be null");
            }
            value2String(name, sb);
            sb.append(": ");
            Schema<IN, ?> nested = fields[i].asSchema();
            if (nested != null) {
                appendObject(sb, input, nested);
            } else {
                applyValue(input, sb, fields[i].transform(input));
            }
            if (i < fields.length - 1) {
                sb.append(", ");
            }
        }
        sb.append('}');
    }

    @Override
    public String generate(Iterable<IN> input, Schema<IN, ?> schema) {
        if (input instanceof FakeSequence<?> fakeSequence && fakeSequence.isInfinite()) {
            throw new IllegalArgumentException("The sequence should be finite of size: " + fakeSequence);
        }

        var iterator = input.iterator();
        if (!iterator.hasNext()) {
            return "";
        }
        StringBuilder sb = new StringBuilder().append('[').append(LINE_SEPARATOR);
        appendObject(sb, iterator.next(), schema);
        while (iterator.hasNext()) {
            if (commaBetweenObjects) {
                sb.append(',');
            }
            sb.append(LINE_SEPARATOR);
            appendObject(sb, iterator.next(), schema);
        }
        return sb.append(LINE_SEPARATOR).append(']').toString();
    }

    @Override
    public String generate(Schema<IN, ?> schema, int limit) {
        StringBuilder sb = new StringBuilder();
        if (limit > 1) {
            sb.append('[').append(LINE_SEPARATOR);
        }
        for (int i = 0; i < limit; i++) {
            appendObject(sb, null, schema);
            if (i < limit - 1) {
                if (commaBetweenObjects) {
                    sb.append(',');
                }
                sb.append(LINE_SEPARATOR);
            }
        }

        if (limit > 1) {
            sb.append(LINE_SEPARATOR).append(']');
        }
        return sb.toString();
    }

    @Override
    public String getStartStream(Schema<IN, ?> schema) {
        return "[";
    }

    @Override
    public String getEndStream() {
        return "]";
    }

    @Override
    public String getElementSeparator() {
        return ",";
    }

    private void applyValue(@Nullable IN input, StringBuilder sb, @Nullable Object value) {
        if (Schema.unwrapElement(value) instanceof Schema<?, ?> nested) {
            appendObject(sb, input, (Schema<IN, ?>) nested);
        } else if (value instanceof Collection<?> collection) {
            appendArray(sb, input, collection);
        } else if (value instanceof Object[] array) {
            appendArray(sb, input, Arrays.asList(array));
        } else if (value != null && value.getClass().isArray()) {
            appendArray(sb, input, primitiveArrayToList(value));
        } else if (value instanceof Map<?, ?> map) {
            appendMap(sb, input, map);
        } else if (value instanceof Stream<?> stream) {
            try (stream) {
                // iterator() alone would read a whole flatMap stream at once
                appendArray(sb, input, stream.limit(MAX_STREAM_ELEMENTS + 1).iterator(), MAX_STREAM_ELEMENTS);
            }
        } else {
            value2String(value, sb);
        }
    }

    private static List<Object> primitiveArrayToList(Object array) {
        final int length = Array.getLength(array);
        final List<Object> list = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            list.add(Array.get(array, i));
        }
        return list;
    }

    private void appendArray(StringBuilder sb, @Nullable IN input, Collection<?> collection) {
        appendArray(sb, input, collection.iterator(), Integer.MAX_VALUE);
    }

    private void appendArray(StringBuilder sb, @Nullable IN input, Iterator<?> iterator, int limit) {
        sb.append('[');
        for (int i = 0; iterator.hasNext(); i++) {
            if (i >= limit) {
                throw new IllegalArgumentException("JSON stream exceeds " + limit + " elements");
            }
            if (i > 0) {
                sb.append(", ");
            }
            applyValue(input, sb, iterator.next());
        }
        sb.append(']');
    }

    private void appendMap(StringBuilder sb, @Nullable IN input, Map<?, ?> map) {
        sb.append('{');
        int i = 0;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new IllegalArgumentException("JSON map key must be a string, but got: " + entry.getKey());
            }
            if (i > 0) {
                sb.append(", ");
            }
            i++;
            value2String(key, sb);
            sb.append(": ");
            applyValue(input, sb, entry.getValue());
        }
        sb.append('}');
    }

    private static void value2String(@Nullable Object value, StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Integer
                || value instanceof Long
                || value instanceof Short
                || value instanceof Byte
                || value instanceof BigInteger
                || value instanceof Boolean
                || value instanceof Double doubleValue && Double.isFinite(doubleValue)
                || (value instanceof Float floatValue && Float.isFinite(floatValue))
                || value instanceof BigDecimal
                || value instanceof NestedJsonExpression) {
            sb.append(value);
        } else {
            String val = String.valueOf(value);
            sb.append("\"");
            int start = 0;
            final int length = val.length();
            for (int i = 0; i < length; i++) {
                final char c = val.charAt(i);
                final String escapedValue = c < ESCAPES.length ? ESCAPES[c] : null;
                if (escapedValue != null) {
                    sb.append(val, start, i).append(escapedValue);
                    start = i + 1;
                }
            }
            sb.append(val, start, length);
            sb.append("\"");
        }
    }

    private static String[] createEscapes() {
        String[] escapes = new String[128];
        String hex = "0123456789ABCDEF";
        for (int i = 0; i < 32; i++) {
            escapes[i] = "\\u00" + hex.charAt(i >>> 4) + hex.charAt(i & 15);
        }
        escapes['\\'] = "\\\\";
        escapes['"'] = "\\\"";
        escapes['\b'] = "\\b";
        escapes['\f'] = "\\f";
        escapes['\n'] = "\\n";
        escapes['\r'] = "\\r";
        escapes['\t'] = "\\t";
        escapes['/'] = "\\/";
        return escapes;
    }

    public static class JsonTransformerBuilder<IN> {

        private JsonTransformerBuilder() {
        }

        private boolean commaBetweenObjects = true;

        public JsonTransformerBuilder<IN> withCommaBetweenObjects(boolean commaBetweenObjects) {
            this.commaBetweenObjects = commaBetweenObjects;
            return this;
        }

        public JsonTransformer<IN> build() {
            return new JsonTransformer<>(commaBetweenObjects);
        }
    }
}
