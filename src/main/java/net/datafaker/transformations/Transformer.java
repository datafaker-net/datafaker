package net.datafaker.transformations;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

public interface Transformer<IN, OUT> {
    String LINE_SEPARATOR = System.lineSeparator();

    OUT apply(@Nullable IN input, Schema<IN, ?> schema);

    default OUT apply(@Nullable IN input, Schema<IN, ?> schema, long rowId) {
        // ignore rowId by default
        return apply(input, schema);
    }

    OUT generate(Iterable<IN> input, final Schema<IN, ?> schema);

    OUT generate(final Schema<IN, ?> schema, int limit);


    /**
     * Returns the text that {@link #generateStream} writes before the first element, such as a header.
     * An empty string means none: the stream then starts with the first element, without a line
     * separator in front of it. It must not be {@code null}.
     */
    String getStartStream(final Schema<IN, ?> schema);

    /**
     * Returns the text that {@link #generateStream} writes after the last element. An empty string
     * means none: the stream then ends with the last element, without a line separator after it.
     * It must not be {@code null}.
     */
    String getEndStream();

    default String getLineSeparator() {
        return LINE_SEPARATOR;
    }

    default String getElementSeparator() {
        return "";
    }

    default Stream<OUT> generateStream(final Schema<IN, ?> schema, long limit) {
        Item item = new Item(0);
        return Stream.generate(() -> {
            StringBuilder res = new StringBuilder();
            if (item.current == 0) {
                String startStream = getStartStream(schema);
                if (!startStream.isEmpty()) {
                    res.append(startStream).append(getLineSeparator());
                }
            }
            res.append(apply(null, schema, item.current));

            if (item.current == limit - 1) {
                String endStream = getEndStream();
                if (!endStream.isEmpty()) {
                    res.append(getLineSeparator()).append(endStream);
                }
            } else {
                if (!getElementSeparator().isEmpty()) {
                    res.append(getElementSeparator());
                }
            }
            item.current++;
            return (OUT) res.toString();
        }).limit(limit);
    }

    default void writeToOutputStream(OutputStream outputStream, final Schema<IN, ?> schema, long limit) {
        generateStream(schema, limit).forEach(item -> {
            byte[] bytes = (item + System.lineSeparator()).getBytes(StandardCharsets.UTF_8);
            try {
                outputStream.write(bytes);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }

    class Item {
        private long current;

        public Item(long current) {
            this.current = current;
        }
    }

}
