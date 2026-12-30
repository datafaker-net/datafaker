package net.datafaker.transformations;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import java.util.stream.BaseStream;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

public class XmlTransformer<IN> implements Transformer<IN, CharSequence> {

    private static final Map<Integer, String> ESCAPING_MAP = createEscapeMap();
    private static final int INDENTATION_STEP = 4;
    private static final int MAX_STREAM_ELEMENTS = 100_000;
    // see https://www.w3.org/TR/xml/#NT-Name
    private static final String ALLOWED_FIRST_CHARS = ":A-Z_a-z\\xC0-\\xD6\\xD8-\\xF6\\xF8-\\x{2FF}\\x{370}-\\x{37D}\\x{37F}-\\x{1FFF}"
        + "\\x{200C}\\x{200D}\\x{2070}-\\x{218F}\\x{2C00}-\\x{2FEF}\\x{3001}-\\x{D7FF}\\x{F900}-\\x{FDCF}\\x{FDF0}-\\x{FFFD}"
        + "\\x{10000}-\\x{EFFFF}";
    private static final Pattern VALID_XML_NAME = Pattern.compile(
        "[" + ALLOWED_FIRST_CHARS + "][" + ALLOWED_FIRST_CHARS + "\\-.0-9\\xB7\\x{300}-\\x{36F}\\x{203F}\\x{2040}]*");

    private final boolean pretty;

    private XmlTransformer(boolean pretty) {
        this.pretty = pretty;
    }

    public static <IN> XmlTransformer.XmlTransformerBuilder<IN> builder() {
        return new XmlTransformer.XmlTransformerBuilder<>();
    }

    @Override
    public CharSequence apply(@Nullable IN input, Schema<IN, ?> schema) {
        StringBuilder sb = new StringBuilder();
        Arrays.stream(schema.getFields()).forEach(it -> apply(input, sb, it, 0));
        return sb.toString();
    }

    @Override
    public String generate(Iterable<IN> input, Schema<IN, ?> schema) {
        if (input instanceof FakeSequence<?> fakeSequence && fakeSequence.isInfinite()) {
            throw new IllegalArgumentException("The sequence should be finite of size: " + fakeSequence);
        }

        StringJoiner data = new StringJoiner(LINE_SEPARATOR);
        for (var in : input) {
            data.add(apply(in, schema));
        }

        return data.toString();
    }

    @Override
    public CharSequence generate(Schema<IN, ?> schema, int limit) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            sb.append(apply(null, schema));
            if (i < limit - 1) {
                sb.append(LINE_SEPARATOR);
            }
        }
        return sb.toString();
    }

    @Override
    public String getStartStream(Schema<IN, ?> schema) {
        return "";
    }

    @Override
    public String getEndStream() {
        return "";
    }

    public static class XmlTransformerBuilder<IN> {

        private boolean pretty = false;

        public XmlTransformer.XmlTransformerBuilder<IN> pretty(boolean pretty) {
            this.pretty = pretty;
            return this;
        }

        public XmlTransformer<IN> build() {
            return new XmlTransformer<>(pretty);
        }
    }

    private void apply(@Nullable IN input, StringBuilder sb, Field<IN, ?> xmlNode, int depth) {
        String name = xmlNode.getName();
        if (name == null) {
            throw new IllegalArgumentException("XML tag name must not be null");
        }

        if (depth > 0) {
            newLine(sb, depth);
        }

        final String tag = checkedName(name.trim());
        sb.append("<").append(tag);
        Schema<IN, ?> nested = xmlNode.asSchema();
        Object value;
        if (nested == null) {
            value = xmlNode.transform(input);
        } else {
            applyAttributes(input, sb, nested.getFields());
            value = content(input, nested.getFields(), tag);
        }
        applyTag(input, sb, value, tag, depth);
    }

    /**
     * Returns the value of the field without a name, together with the nested fields that become child tags,
     * in the order of the given fields.
     */
    @Nullable
    private Object content(@Nullable IN input, Field<IN, ?>[] fields, String tag) {
        Field<IN, ?> unnamed = Arrays.stream(fields)
            .filter(field -> field.getName() == null).findFirst()
            .orElse(null);
        Object value = unnamed == null || unnamed.asSchema() != null ? null : unnamed.transform(input);
        if (Arrays.stream(fields).noneMatch(XmlTransformer::isChildTag)) {
            return value;
        }
        Collection<?> values = value == null ? List.of() : toCollection(value);
        if (values == null || !values.stream().allMatch(Field.class::isInstance)) {
            throw new IllegalArgumentException("XML tag <" + tag + "> with nested fields must contain only fields or a map");
        }
        List<Object> children = new ArrayList<>();
        for (Field<IN, ?> field : fields) {
            if (field == unnamed) {
                children.addAll(values);
            } else if (isChildTag(field)) {
                children.add(field);
            }
        }
        return children;
    }

    private static boolean isChildTag(Field<?, ?> field) {
        return field.getName() != null && field.asSchema() != null;
    }

    private void applyTag(@Nullable IN input, StringBuilder sb, @Nullable Object value, String tag, int depth) {
        Collection<?> values = toCollection(value);
        if (values == null) {
            applyValue(sb, tag, value == null ? null : value.toString());
        } else if (values.stream().allMatch(Field.class::isInstance)) {
            applyChildren(input, sb, values, tag, depth);
        } else {
            applyItems(input, sb, values, tag, depth);
        }
    }

    private void applyChildren(@Nullable IN input, StringBuilder sb, Collection<?> children, String tag, int depth) {
        if (children.isEmpty()) {
            applyValue(sb, tag, null);
            return;
        }
        sb.append(">");
        for (Object xmlNodeElem : children) {
            apply(input, sb, (Field<IN, ?>) xmlNodeElem, depth + 1);
        }
        newLine(sb, depth);
        sb.append("</").append(tag).append(">");
    }

    /**
     * Repeats the tag, with its attributes, for each map or plain value.
     */
    private void applyItems(@Nullable IN input, StringBuilder sb, Collection<?> items, String tag, int depth) {
        if (!items.stream().allMatch(Map.class::isInstance) && !items.stream().allMatch(XmlTransformer::isPlainValue)) {
            throw new IllegalArgumentException("XML tag <" + tag + "> must contain only fields, only maps or only plain values");
        }
        String openTag = sb.substring(sb.lastIndexOf("<"));
        boolean first = true;
        for (Object item : items) {
            if (!first) {
                if (depth > 0) {
                    newLine(sb, depth);
                }
                sb.append(openTag);
            }
            first = false;
            applyTag(input, sb, item, tag, depth);
        }
    }

    private static boolean isPlainValue(@Nullable Object value) {
        return value != null && !value.getClass().isArray()
            && !(value instanceof Map || value instanceof Collection || value instanceof FakeSequence
                || value instanceof BaseStream || value instanceof Field || value instanceof Schema);
    }

    /**
     * Returns the elements of a collection, array, stream or {@link FakeSequence}, the entries of a map as fields,
     * or null for any other value.
     */
    @Nullable
    private static Collection<?> toCollection(@Nullable Object value) {
        if (value instanceof Collection<?> collection) {
            return collection;
        }
        if (value instanceof Map<?, ?> map) {
            return toFields(map);
        }
        if (value instanceof FakeSequence<?> sequence) {
            if (sequence.isInfinite()) {
                throw new IllegalArgumentException("The sequence should be finite of size: " + sequence);
            }
            return toCollection(sequence.get());
        }
        if (value instanceof BaseStream<?, ?> stream) {
            return toList(stream);
        }
        if (value != null && value.getClass().isArray()) {
            return IntStream.range(0, Array.getLength(value)).mapToObj(i -> Array.get(value, i)).toList();
        }
        return null;
    }

    private static List<?> toList(BaseStream<?, ?> values) {
        try (Stream<?> stream = boxed(values)) {
            List<?> list = stream.limit(MAX_STREAM_ELEMENTS + 1).toList();
            if (list.size() > MAX_STREAM_ELEMENTS) {
                throw new IllegalArgumentException("XML stream exceeds " + MAX_STREAM_ELEMENTS + " elements");
            }
            return list;
        }
    }

    private static Stream<?> boxed(BaseStream<?, ?> stream) {
        if (stream instanceof IntStream ints) {
            return ints.boxed();
        }
        if (stream instanceof LongStream longs) {
            return longs.boxed();
        }
        if (stream instanceof DoubleStream doubles) {
            return doubles.boxed();
        }
        return (Stream<?>) stream;
    }

    private static List<Field<?, ?>> toFields(Map<?, ?> map) {
        List<Field<?, ?>> fields = new ArrayList<>(map.size());
        map.forEach((key, value) -> {
            if (!(key instanceof String name)) {
                throw new IllegalArgumentException("XML map key must be a string, but got: " + key);
            }
            fields.add(Field.field(name, () -> value));
        });
        return fields;
    }

    private void applyAttributes(IN input, StringBuilder sb, Field<IN, ?>[] attrs) {
        Set<String> names = new HashSet<>();
        for (Field<IN, ?> attr : attrs) {
            String name = attr.getName();
            if (name != null && attr.asSchema() == null) {
                if (!names.add(name)) {
                    throw new IllegalArgumentException("Duplicate XML attribute: '" + name + "'");
                }
                Object value = attr.transform(input);
                if (value != null) {
                    if (!isPlainValue(value)) {
                        throw new IllegalArgumentException("XML attribute '" + name + "' must be a plain value");
                    }
                    sb.append(" ").append(checkedName(name)).append("=\"").append(escape(value.toString())).append("\"");
                }
            }
        }
    }

    private void applyValue(StringBuilder sb, String tag, @Nullable String xmlNodeValue) {
        if (xmlNodeValue != null) {
            sb.append(">");
            sb.append(escape(xmlNodeValue));
            sb.append("</").append(tag).append(">");
        } else {
            sb.append("/>");
        }
    }

    private static String checkedName(String name) {
        if (!VALID_XML_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid XML name: '" + name + "'");
        }
        return name;
    }

    private void newLine(StringBuilder sb, int depth) {
        if (pretty) {
            sb.append(System.lineSeparator()).append(" ".repeat(depth * INDENTATION_STEP));
        }
    }

    private String escape(String str) {
        StringBuilder sb = new StringBuilder();
        int codePoint;
        for (int i = 0; i < str.length(); i += Character.charCount(codePoint)) {
            codePoint = str.codePointAt(i);
            if (!isAllowed(codePoint)) {
                throw new IllegalArgumentException("XML must not contain character U+%04X".formatted(codePoint));
            }
            String escaped = ESCAPING_MAP.get(codePoint);
            if (escaped == null) {
                sb.appendCodePoint(codePoint);
            } else {
                sb.append(escaped);
            }
        }
        return sb.toString();
    }

    // see https://www.w3.org/TR/xml/#NT-Char
    private static boolean isAllowed(int codePoint) {
        if (codePoint < 0x20) {
            return codePoint == '\t' || codePoint == '\n' || codePoint == '\r';
        }
        boolean unpairedSurrogate = codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE;
        return !unpairedSurrogate && codePoint != 0xFFFE && codePoint != 0xFFFF;
    }

    private static Map<Integer, String> createEscapeMap() {
        return Map.of((int) '<', "&lt;", (int) '>', "&gt;", (int) '&', "&amp;", (int) '\'', "&apos;", (int) '"', "&quot;");
    }
}
