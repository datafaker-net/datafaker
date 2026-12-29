package net.datafaker.transformations;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.StringJoiner;

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

public class XmlTransformer<IN> implements Transformer<IN, CharSequence> {

    private static final Map<Character, String> ESCAPING_MAP = createEscapeMap();
    private static final int INDENTATION_STEP = 4;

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

        if (pretty && depth > 0) {
            sb.append(System.lineSeparator()).append(offset(depth));
        }

        final String tag = name.trim();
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
        if (xmlNodeValue instanceof Collection<?> children) {
            if (children.isEmpty()) {
                applyValue(sb, tag, null);
            } else {
                sb.append(">");
                for (Object xmlNodeElem : children) {
                    if (!(xmlNodeElem instanceof Field<?, ?> child)) {
                        throw new IllegalArgumentException("XML tag <" + tag + "> must contain only fields, but got: "
                            + (xmlNodeElem == null ? "null" : xmlNodeElem.getClass().getName()));
                    }
                    apply(input, sb, (Field<IN, ?>) child, depth + 1);
                }
                if (pretty) {
                    sb.append(System.lineSeparator()).append(offset(depth));
                }
                sb.append("</").append(tag).append(">");
            }

        } else {
            applyValue(sb, tag, xmlNodeValue == null ? null : xmlNodeValue.toString());
        }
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
        for (Field<IN, ?> attr : attrs) {
            String name = attr.getName();
            if (isAttribute(name)) {
                Object value = valueOrNull(input, attr);
                if (value != null) {
                    sb.append(" ").append(name).append("=\"").append(escape(value.toString())).append("\"");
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

    private String offset(int length) {
        return " ".repeat(Math.max(0, length * INDENTATION_STEP));
    }

    private String escape(String str) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            final char c = str.charAt(i);
            if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') {
                throw new IllegalArgumentException("XML must not contain control character U+%04X".formatted((int) c));
            }
            sb.append(ESCAPING_MAP.getOrDefault(c, String.valueOf(c)));
        }
        return sb.toString();
    }

    private static Map<Character, String> createEscapeMap() {
        return Map.of('<', "&lt;", '>', "&gt;", '&', "&amp;", '\'', "&apos;", '"', "&quot;");
    }
}
