package net.datafaker.internal.helper;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public class WordUtils {

    /**
     * @deprecated Use {@link #capitalizeWord(String)} instead -
     *      it doesn't accept nulls, and doesn't return nulls.
     */
    @Deprecated(since = "3.0.0", forRemoval = true)
    @Nullable
    @SuppressWarnings("DeprecatedIsStillUsed")
    public static String capitalize(@Nullable String input) {
        if (input == null) return null;
        return capitalizeWord(input);
    }

    @Deprecated(since = "3.0.0", forRemoval = true)
    public static String capitalizeWords(String input) {
        return capitalizeWord(input);
    }

    /**
     * Replace the first letter by capital letter
     * @param input e.g. "hello, world"
     * @return e.g. "Hello, world"
     */
    public static String capitalizeWord(String input) {
        if (input.isEmpty()) return input;
        final char ch0 = input.charAt(0);
        if (Character.isUpperCase(ch0)) return input;
        return Character.toUpperCase(ch0) + input.substring(1);
    }

    /** Arrays are printed like lists: [a, b]. */
    public static String asText(@Nullable Object value) {
        if (value == null || !value.getClass().isArray()) {
            return String.valueOf(value);
        }
        String wrapped = Arrays.deepToString(new Object[]{value}); // handles primitive and nested arrays
        return wrapped.substring(1, wrapped.length() - 1);
    }
}
