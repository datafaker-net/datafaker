package net.datafaker.internal.helper;

import org.jspecify.annotations.Nullable;

/**
 * A nested {@code #{json ...}} expression that the JSON transformer writes without quotes, because it will be
 * resolved to a JSON object afterwards. Only {@code #{json}} and {@code #{jsona}} create it, so ordinary string
 * values are always written as JSON strings.
 */
public record NestedJsonExpression(String expression) {
    private static final String NESTED_JSON_PREFIX = "#{json";

    /**
     * @return the expression wrapped if it is a nested JSON expression, otherwise the expression unchanged
     */
    public static @Nullable Object of(@Nullable String expression) {
        return expression != null && expression.startsWith(NESTED_JSON_PREFIX)
            ? new NestedJsonExpression(expression)
            : expression;
    }

    @Override
    public String toString() {
        return expression;
    }
}
