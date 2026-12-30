package net.datafaker.internal.helper;

import org.jspecify.annotations.Nullable;

import java.util.function.UnaryOperator;

/**
 * The value of a nested {@code #{json ...}} expression that the JSON transformer writes as is, because it is
 * already JSON. Only {@code #{json}} and {@code #{jsona}} create it, so ordinary string
 * values are always written as JSON strings.
 */
public record NestedJsonExpression(String json) {
    private static final String NESTED_JSON_PREFIX = "#{json";

    /**
     * @return the evaluated expression, wrapped if it is a nested JSON expression
     */
    public static @Nullable Object of(@Nullable String expression, UnaryOperator<String> evaluator) {
        if (expression == null) {
            return null;
        }
        String value = evaluator.apply(expression);
        return expression.startsWith(NESTED_JSON_PREFIX) ? new NestedJsonExpression(value) : value;
    }

    @Override
    public String toString() {
        return json;
    }
}
