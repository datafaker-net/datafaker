package net.datafaker.transformations;

import java.lang.reflect.Array;
import java.time.LocalTime;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Pattern;

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.nodes.NodeId;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.resolver.Resolver;

public class YamlTransformer<IN> implements Transformer<IN, CharSequence> {

    private static final String INDENTATION = "  ";
    private static final Resolver RESOLVER = new Resolver();
    /** Starts with a character that has no special meaning, or with - ? : before another character. Has no line breaks or characters that YAML forbids. */
    private static final Pattern PLAIN_STRING = Pattern.compile(
        "(?:[^\\s\\p{Cc}\\p{Zl}\\p{Zp}\\uFFFE\\uFFFF\\-?:,\\[\\]{}#&*!|>'\"%@`]|[-?:](?=\\S))"
            + "(?:[^\\p{Cc}\\p{Zl}\\p{Zp}\\uFFFE\\uFFFF]*[^\\s\\p{Cc}\\p{Zl}\\p{Zp}\\uFFFE\\uFFFF])?");

    @Override
    public CharSequence apply(@Nullable IN input, Schema<IN, ?> schema) {
        Field<IN, ?>[] fields = schema.getFields();

        if (fields.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        return apply(sb, input, fields, "");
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
    public String generate(Schema<IN, ?> schema, int limit) {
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

    private String apply(final StringBuilder sb, @Nullable IN input, final Field<IN, ?>[] fields, final String offset) {
        Set<String> keys = new HashSet<>();
        for (Field<IN, ?> field : fields) {
            String key = field.getName().trim();
            if (!keys.add(key)) continue;
            Schema<IN, ?> nested = field.asSchema();
            Object value = nested != null ? nested : field.transform(input);
            sb.append(offset).append(key).append(":");
            if (value instanceof Schema) {
                sb.append(System.lineSeparator());
                value2String(input, value, sb, offset + INDENTATION);
            } else {
                value2String(input, value, sb, offset);
            }


            if (sb.lastIndexOf(System.lineSeparator()) != sb.length() - System.lineSeparator().length()) {
                sb.append(System.lineSeparator());
            }

        }
        return sb.toString();
    }

    private void addCollection(@Nullable IN input, StringBuilder sb, Collection<Object> collection, String offset) {
        for (Object value : collection) {
            value2String(input, Schema.unwrapElement(value), sb, offset + "-");
            sb.append(System.lineSeparator());
        }
    }

    private static List<Object> arrayToList(Object array) {
        if (array instanceof Object[] objects) {
            return Arrays.asList(objects);
        }
        // a primitive array, such as int[], can't be cast to Object[]
        final int length = Array.getLength(array);
        final List<Object> list = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            list.add(Array.get(array, i));
        }
        return list;
    }

    private void addSequence(@Nullable IN input, StringBuilder sb, Collection<Object> collection, String offset) {
        if (offset.endsWith("-")) {
            // a sequence nested in a sequence: the dash stays on its own line, its items are indented below it
            sb.append(offset).append(System.lineSeparator());
            addCollection(input, sb, collection, offset.substring(0, offset.length() - 1) + INDENTATION);
            // the enclosing addCollection terminates this element with a line separator
            sb.setLength(sb.length() - System.lineSeparator().length());
        } else {
            sb.append(System.lineSeparator());
            addCollection(input, sb, collection, offset + INDENTATION);
        }
    }

    private void value2String(@Nullable IN input, @Nullable Object value, StringBuilder sb, String offset) {
        if (value instanceof Schema schemaValue) {
            Field<IN, ?>[] fields = schemaValue.getFields();
            apply(sb, input, fields, offset);
        } else if (value instanceof Collection<?> collection) {
            addSequence(input, sb, (Collection<Object>) collection, offset);
        } else if (value != null && value.getClass().isArray()) {
            addSequence(input, sb, arrayToList(value), offset);
        } else {
            if (sb.charAt(sb.length() - 1) != ':') {
                sb.append(offset);
            }
            sb.append(" ").append(scalar(value));
        }
    }

    private static String scalar(@Nullable Object value) {
        String text = String.valueOf(value);
        // YAML 1.1 has no type for a time, it reads 10:15 as the base 60 number 615
        final boolean isUnquotedTemporal = value instanceof TemporalAccessor && !(value instanceof LocalTime);
        if (value == null || value instanceof Number || value instanceof Boolean || isUnquotedTemporal || isPlainString(text)) {
            return text;
        }
        return quote(text);
    }

    /**
     * Whether YAML reads the text without quotes as the same string, and not as a number, a date, a comment and so on.
     */
    private static boolean isPlainString(String text) {
        return !text.endsWith(":") && !text.contains(": ") && !text.contains(" #")
            && PLAIN_STRING.matcher(text).matches()
            && RESOLVER.resolve(NodeId.scalar, text, true) == Tag.STR;
    }

    private static String quote(String text) {
        return '"' + escape(text) + '"';
    }

    /**
     * Returns the same string if there is nothing to escape.
     */
    private static String escape(String text) {
        final int length = text.length();
        StringBuilder sb = null;
        int start = 0;
        for (int i = 0; i < length; i++) {
            final String escaped = escape(text.charAt(i));
            if (escaped != null) {
                if (sb == null) {
                    sb = new StringBuilder(length + escaped.length());
                }
                sb.append(text, start, i).append(escaped);
                start = i + 1;
            }
        }
        return sb == null ? text : sb.append(text, start, length).toString();
    }

    /**
     * Returns null if the character can stay as it is.
     */
    private static @Nullable String escape(char c) {
        return switch (c) {
            case '"' -> "\\\"";
            case '\\' -> "\\\\";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\t' -> "\\t";
            default -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029 || c >= 0xFFFE
                ? "\\u" + HexFormat.of().toHexDigits(c)
                : null;
        };
    }
}
