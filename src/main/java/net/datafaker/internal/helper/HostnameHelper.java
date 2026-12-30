package net.datafaker.internal.helper;

import java.net.IDN;
import java.util.Locale;

/**
 * Helper for creating valid hostnames according to RFC 1123 (Letter-Digit-Hyphen rules).
 * <p>
 * This class provides methods to sanitize strings into valid DNS hostnames that conform to:
 * - RFC 1035: Original DNS specification
 * - RFC 1123: Relaxed hostname rules (allows digits at start of label)
 * <p>
 * Hostname rules per RFC 1123:
 * - Each label (segment between dots) is 1-63 characters
 * - Total hostname including dots must be ≤253 characters
 * - Labels contain only letters, digits, and hyphens (LDH)
 * - Labels cannot start or end with hyphens
 * - Labels cannot be purely numeric
 *
 * @since 3.0.0
 */
public class HostnameHelper {
    private static final int MAX_HOSTNAME_LENGTH = 253;

    /**
     * Converts a string to a valid ASCII hostname label, sanitizing per RFC 1123 LDH rules.
     * <p>
     * Process:
     * 1. Convert to lowercase
     * 2. Keep only letters, digits, combining marks and hyphens (of any script)
     * 3. Collapse consecutive hyphens (except in an already encoded "xn--" label) and strip leading/trailing ones
     * 4. Apply IDN.toASCII() (converts to Punycode if needed), dropping characters from the end
     *    until the label can be encoded in at most 63 characters
     * 5. Fall back to "example" if nothing is left
     * <p>
     * The input is sanitized before the conversion: a Punycode label that loses a character
     * or is joined with another one cannot be decoded.
     * <p>
     * The fallback value "example" is an IETF-reserved special-use domain name (RFC 6761)
     * intended for documentation and examples.
     *
     * @param input the string to sanitize
     * @param locale the locale for lowercase conversion (e.g., Locale.ROOT)
     * @return a valid ASCII hostname label (never null or empty)
     */
    public static String toAsciiHostnameLabel(String input, Locale locale) {
        if (input == null || input.isEmpty()) {
            return "example";
        }

        String text = input.toLowerCase(locale);
        boolean encoded = text.startsWith("xn--");
        StringBuilder label = new StringBuilder(text.length());
        for (int i = 0, c; i < text.length(); i += Character.charCount(c)) {
            c = text.codePointAt(i);
            boolean redundantHyphen = c == '-' && !encoded && (label.isEmpty() || endsWithHyphen(label));
            if (isAllowedInLabel(c) && !redundantHyphen) {
                label.appendCodePoint(c);
            }
        }
        removeTrailingHyphens(label);

        while (!label.isEmpty()) {
            try {
                return IDN.toASCII(label.toString()).toLowerCase(Locale.ROOT);
            } catch (IllegalArgumentException ignore) {
                // Too long, or not a valid IDN label (e.g. it mixes text directions): retry without the last character
                label.setLength(label.offsetByCodePoints(label.length(), -1));
                removeTrailingHyphens(label);
            }
        }
        return "example";
    }

    private static boolean endsWithHyphen(StringBuilder label) {
        return !label.isEmpty() && label.charAt(label.length() - 1) == '-';
    }

    private static void removeTrailingHyphens(StringBuilder label) {
        while (endsWithHyphen(label)) {
            label.setLength(label.length() - 1);
        }
    }

    private static boolean isAllowedInLabel(int codePoint) {
        return switch (Character.getType(codePoint)) {
            case Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK -> true;
            default -> codePoint == '-' || Character.isLetterOrDigit(codePoint);
        };
    }

    /**
     * Sanitizes each label of a hostname independently and recombines.
     * <p>
     * If input contains dots, each segment is sanitized separately, then recombined.
     * This is useful for domain names where each label has independent rules.
     * <p>
     * Fallback behavior:
     * - Null or empty input returns "example.com"
     * - Result that becomes empty after sanitization returns "example.com"
     * <p>
     * The fallback values are IETF-reserved special-use domain names (RFC 6761)
     * intended for documentation and examples.
     *
     * @param input the hostname/domain to sanitize (may contain dots)
     * @param locale the locale for lowercase conversion
     * @return a valid ASCII hostname (never null or empty)
     */
    public static String toAsciiHostname(String input, Locale locale) {
        if (input == null || input.isEmpty()) {
            return "example.com";
        }

        String[] labels = input.split("\\.", -1);
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < labels.length; i++) {
            if (i > 0) {
                result.append(".");
            }
            result.append(toAsciiHostnameLabel(labels[i], locale));
        }

        String hostname = result.toString();

        // Enforce total length by dropping leftmost labels, preserving the TLD.
        // Cutting the string at 253 chars would cut the TLD itself.
        int start = 0;
        while (hostname.length() - start > MAX_HOSTNAME_LENGTH) {
            int firstDot = hostname.indexOf('.', start);
            if (firstDot < 0) {
                break;
            }
            start = firstDot + 1;
        }
        if (start > 0) {
            hostname = hostname.substring(start);
        }

        if (hostname.isEmpty()) {
            return "example.com";
        }
        return hostname;
    }
}
