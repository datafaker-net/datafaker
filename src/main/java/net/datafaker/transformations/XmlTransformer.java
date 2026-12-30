package net.datafaker.transformations;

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

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

public class XmlTransformer<IN> implements Transformer<IN, CharSequence> {

    private static final Map<Integer, String> ESCAPING_MAP = createEscapeMap();
    private static final int INDENTATION_STEP = 4;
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
        if (nested != null) {
            Field<IN, ?>[] attrs = nested.getFields();
            applyAttributes(input, sb, attrs);

            xmlNode = Arrays.stream(attrs)
                .filter(inField -> !isAttribute(inField.getName())).findFirst()
                .orElse(null);
        }

        applyTag(input, sb, xmlNode, tag, depth);
    }

    private void applyTag(@Nullable IN input, StringBuilder sb, @Nullable Field<IN, ?> field, String tag, int depth) {
        if (field == null ) {
            applyValue(sb, tag, null);
            return;
        }

        Object xmlNodeValue = valueOrNull(input, field);
        if (xmlNodeValue instanceof Map<?, ?> map) {
            applyChildren(input, sb, toFields(map), tag, depth);
        } else if (xmlNodeValue instanceof Collection<?> values) {
            if (values.stream().allMatch(Field.class::isInstance)) {
                applyChildren(input, sb, values, tag, depth);
            } else {
                applyItems(input, sb, values, tag, depth);
            }
        } else {
            applyValue(sb, tag, xmlNodeValue == null ? null : xmlNodeValue.toString());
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
                newLine(sb, depth);
                sb.append(openTag);
            }
            first = false;
            if (item instanceof Map<?, ?> map) {
                applyChildren(input, sb, toFields(map), tag, depth);
            } else {
                applyValue(sb, tag, item.toString());
            }
        }
    }

    private static boolean isPlainValue(@Nullable Object value) {
        return value != null && !value.getClass().isArray()
            && !(value instanceof Map || value instanceof Iterable || value instanceof BaseStream
                || value instanceof Field || value instanceof Schema);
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

    /**
     * An attribute or a text value can't hold a nested schema, so a field that has one gives no value here.
     */
    @Nullable
    private Object valueOrNull(@Nullable IN input, Field<IN, ?> field) {
        return field.asSchema() == null ? field.transform(input) : null;
    }

    private boolean isAttribute(@Nullable String name) {
        return name != null;
    }

    private void applyAttributes(IN input, StringBuilder sb, Field<IN, ?>[] attrs) {
        Set<String> names = new HashSet<>();
        for (Field<IN, ?> attr : attrs) {
            String name = attr.getName();
            if (isAttribute(name)) {
                if (!names.add(name)) {
                    throw new IllegalArgumentException("Duplicate XML attribute: '" + name + "'");
                }
                Object value = valueOrNull(input, attr);
                if (value != null) {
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
