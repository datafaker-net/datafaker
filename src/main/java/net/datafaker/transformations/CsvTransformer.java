package net.datafaker.transformations;

import net.datafaker.sequence.FakeSequence;
import org.jspecify.annotations.Nullable;

public class CsvTransformer<IN> implements Transformer<IN, CharSequence> {
    public static final String DEFAULT_SEPARATOR = ";";
    public static final char DEFAULT_QUOTE = '"';

    private final String separator;
    private final char quote;
    private final boolean withHeader;

    private CsvTransformer(String separator, char quote, boolean withHeader) {
        this.separator = separator;
        this.quote = quote;
        this.withHeader = withHeader;
    }

    public static <IN> CsvTransformerBuilder<IN> builder() {
        return new CsvTransformerBuilder<>();
    }

    @Override
    public CharSequence apply(IN input, Schema<IN, ?> schema) {
        StringBuilder sb = new StringBuilder();
        appendRow(sb, input, schema);
        return sb.toString();
    }

    private void appendRow(StringBuilder sb, @Nullable IN input, Schema<IN, ?> schema) {
        Field<IN, ?>[] fields = schema.getFields();
        for (int i = 0; i < fields.length; i++) {
            //noinspection unchecked
            SimpleField<Object, ?> f = (SimpleField<Object, ?>) fields[i];
            addLine(sb, f.transform(input));
            if (i < fields.length - 1) {
                sb.append(separator);
            }
        }
    }

    @Override
    public String generate(Iterable<IN> input, Schema<IN, ?> schema) {
        if (input instanceof FakeSequence<?> fakeSequence && fakeSequence.isInfinite()) {
            throw new IllegalArgumentException("The sequence should be finite of size: " + fakeSequence);
        }

        StringBuilder sb = new StringBuilder();
        generateHeader(schema, sb, true);

        var iterator = input.iterator();
        boolean hasNext = iterator.hasNext();
        while (hasNext) {
            IN in = iterator.next();
            appendRow(sb, in, schema);
            hasNext = iterator.hasNext();
            if (hasNext) {
                sb.append(LINE_SEPARATOR);
            }
        }

        return sb.toString();
    }

    private void addLine(StringBuilder sb, @Nullable Object transform) {
        if (transform instanceof CharSequence charSequence) {
            addCharSequence(sb, charSequence);
        } else {
            String value = String.valueOf(transform);
            if (needsQuotes(value)) {
                addCharSequence(sb, value);
            } else {
                sb.append(value);
            }
        }
    }

    private boolean needsQuotes(String value) {
        return value.contains(separator)
            || value.indexOf(quote) >= 0
            || value.indexOf('\n') >= 0
            || value.indexOf('\r') >= 0;
    }

    private void addCharSequence(StringBuilder sb, CharSequence charSequence) {
        sb.append(quote);
        int i = 0;
        final int length = charSequence.length();
        for (int j = 0; j < length; j++) {
            final char c = charSequence.charAt(j);
            if (c == quote) {
                sb.append(charSequence, i, j + 1).append(quote);
                i = j + 1;
            }
        }
        sb.append(charSequence, i, length);
        sb.append(quote);
    }

    private void generateHeader(Schema<?, ?> schema, StringBuilder sb, boolean insertSeparator) {
        if (withHeader) {
            for (int i = 0; i < schema.getFields().length; i++) {
                addLine(sb, schema.getFields()[i].getName());
                if (i < schema.getFields().length - 1) {
                    sb.append(separator);
                }
            }
            if (insertSeparator) {
                sb.append(LINE_SEPARATOR);
            }
        }
    }

    @Override
    public String generate(Schema<IN, ?> schema, int limit) {
        StringBuilder sb = new StringBuilder();
        generateHeader(schema, sb, true);
        for (int i = 0; i < limit; i++) {
            appendRow(sb, null, schema);
            if (i < limit - 1) {
                sb.append(LINE_SEPARATOR);
            }
        }
        return sb.toString();
    }

    @Override
    public String getStartStream(Schema<IN, ?> schema) {
        StringBuilder sb = new StringBuilder();
        generateHeader(schema, sb, false);
        return sb.toString();
    }

    @Override
    public String getEndStream() {
        return "";
    }

    public static class CsvTransformerBuilder<IN> {
        private String separator = DEFAULT_SEPARATOR;
        private char quote = DEFAULT_QUOTE;
        private boolean withHeader = true;

        public CsvTransformerBuilder<IN> quote(char quote) {
            this.quote = quote;
            return this;
        }

        public CsvTransformerBuilder<IN> separator(String separator) {
            this.separator = separator;
            return this;
        }

        public CsvTransformerBuilder<IN> header(boolean header) {
            this.withHeader = header;
            return this;
        }

        public CsvTransformer<IN> build() {
            return new CsvTransformer<>(separator, quote, withHeader);
        }
    }
}
