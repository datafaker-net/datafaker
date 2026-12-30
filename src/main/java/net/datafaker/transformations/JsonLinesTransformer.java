package net.datafaker.transformations;

import net.datafaker.sequence.FakeSequence;

import java.util.StringJoiner;
import java.util.stream.Collectors;

/**
 * Generates <a href="https://jsonlines.org/">JSON Lines</a>: one JSON object per line, without an enclosing array.
 */
public class JsonLinesTransformer<IN> extends JsonTransformer<IN> {

    public JsonLinesTransformer() {
        super(false);
    }

    @Override
    public String generate(Iterable<IN> input, Schema<IN, ?> schema) {
        if (input instanceof FakeSequence<?> fakeSequence && fakeSequence.isInfinite()) {
            throw new IllegalArgumentException("The sequence should be finite of size: " + fakeSequence);
        }

        StringJoiner result = new StringJoiner(LINE_SEPARATOR);
        for (IN in : input) {
            result.add(apply(in, schema));
        }
        return result.toString();
    }

    @Override
    public String generate(Schema<IN, ?> schema, int limit) {
        return generateStream(schema, limit).collect(Collectors.joining(LINE_SEPARATOR));
    }

    @Override
    public String getStartStream(Schema<IN, ?> schema) {
        return "";
    }

    @Override
    public String getEndStream() {
        return "";
    }

    @Override
    public String getElementSeparator() {
        return "";
    }
}
