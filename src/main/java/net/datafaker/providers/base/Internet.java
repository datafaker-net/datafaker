package net.datafaker.providers.base;

import net.datafaker.internal.helper.FakerIDN;
import net.datafaker.internal.helper.HostnameHelper;
import net.datafaker.service.RandomService;
import org.jspecify.annotations.Nullable;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * @since 0.8.0
 */
public class Internet extends AbstractProvider<BaseProviders> {
    private static final Pattern COLON = Pattern.compile(":");
    private static final List<String> HTTP_SCHEMES = List.of("http://", "https://");
    private static final int MIN_PORT_NUMBER = 0;
    private static final int MAX_PORT_NUMBER = 65535;
    /**
     * Maximum total length of the local-part.
     */
    private static final int MAX_LOCAL_PART_LENGTH = 64;

    protected Internet(BaseProviders faker) {
        super(faker);
    }

    public String emailAddress() {
        return emailAddress(faker.credentials().username());
    }

    /**
     * Returns an email address based on the provided name and a random domain (from "internet.free_email").
     * <p>
     * Example usage:
     * </p>
     * <pre>
     * {@code
     * faker.internet().emailAddress("Hal")); // hal@gmail.com
     * faker.internet().emailAddress("John McClane")); // john.mcclane@yahoo.com
     * faker.internet().emailAddress("Stephen Vincent Strange")); // stephen.strange@hotmail.com
     * faker.internet().emailAddress("Dr. Henry Indiana Jones Jr.")); // henry.jones@gmail.com
     * faker.internet().emailAddress("Jeanne d'Arc")); // jeanne.darc@yahoo.com
     * }
     * </pre>
     * If no ASCII letters can be derived from the name (e.g. CJK, Arabic, or Cyrillic scripts),
     * an 8-digit value derived from the name is used as the local part.
     * In a mixed-script name (e.g. "Иван Smith"), the first or last name without ASCII letters
     * is replaced by an 8-digit value derived from it (e.g. "12345678.smith").
     *
     * @param name The name to be used for generating the local part of the email address.
     * @return A String representing an email address.
     * @see Name#name()
     * @see Name#nameWithMiddle()
     */
    public String emailAddress(String name) {
        return emailAddress(toLocalPart(name), FakerIDN.toASCII(faker.resolve("internet.free_email")));
    }

    public String safeEmailAddress() {
        return safeEmailAddress(faker.credentials().username());
    }

    /**
     * Returns an email address based on the provided name and a safe domain (from "internet.safe_email").
     * <pre>
     * {@code
     * faker.internet().safeEmailAddress("John McClane")); // john.mcclane@example.com
     * }
     * </pre>
     * If no ASCII letters can be derived from the name (e.g. CJK, Arabic, or Cyrillic scripts),
     * an 8-digit value derived from the name is used as the local part.
     * In a mixed-script name (e.g. "Иван Smith"), the first or last name without ASCII letters
     * is replaced by an 8-digit value derived from it (e.g. "12345678.smith").
     *
     * @param name The name to be used for generating the local part of the email address.
     * @return A String representing an email address.
     * @see Name#name()
     * @see Name#nameWithMiddle()
     * @see #emailAddress(String)
     */
    public String safeEmailAddress(String name) {
        return emailAddress(toLocalPart(name), FakerIDN.toASCII(faker.resolve("internet.safe_email")));
    }

    private String emailAddress(String localPart, String domain) {
        return localPart + "@" + domain;
    }

    public String emailSubject() {
        return resolve("internet.email_subject");
    }

    public static final Pattern DIACRITICS_AND_FRIENDS
        = Pattern.compile("[\\p{InCombiningDiacriticalMarks}\\p{IsLm}\\p{IsSk}]+");

    /**
     * Latin letters that NFD does not decompose into a base letter plus combining marks,
     * mapped to their usual ASCII transliteration.
     */
    private static final Map<Character, String> NON_DECOMPOSABLE_LETTERS = Map.ofEntries(
        Map.entry('Đ', "D"), Map.entry('đ', "d"),
        Map.entry('Ð', "D"), Map.entry('ð', "d"),
        Map.entry('Ł', "L"), Map.entry('ł', "l"),
        Map.entry('Ŀ', "L"), Map.entry('ŀ', "l"),
        Map.entry('Ø', "O"), Map.entry('ø', "o"),
        Map.entry('Ħ', "H"), Map.entry('ħ', "h"),
        Map.entry('Ŧ', "T"), Map.entry('ŧ', "t"),
        Map.entry('ı', "i"),
        Map.entry('ß', "ss"), Map.entry('ẞ', "SS"),
        Map.entry('Æ', "AE"), Map.entry('æ', "ae"),
        Map.entry('Œ', "OE"), Map.entry('œ', "oe"),
        Map.entry('Þ', "TH"), Map.entry('þ', "th"),
        Map.entry('Ĳ', "IJ"), Map.entry('ĳ', "ij")
    );

    private String stripAccents(String input) {
        String str = Normalizer.normalize(input, Normalizer.Form.NFD);
        str = DIACRITICS_AND_FRIENDS.matcher(str).replaceAll("");
        return replaceNonDecomposableLetters(str);
    }

    private static String replaceNonDecomposableLetters(String input) {
        StringBuilder result = null;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            String replacement = c < 0x80 ? null : NON_DECOMPOSABLE_LETTERS.get(c);
            if (replacement != null && result == null) {
                result = new StringBuilder(input.length() + 4).append(input, 0, i);
            }
            if (result != null) {
                if (replacement != null) {
                    result.append(replacement);
                } else {
                    result.append(c);
                }
            }
        }
        return result == null ? input : result.toString();
    }

    private static final Pattern LOCALPART = Pattern.compile("[^a-z0-9\\.]");
    private static final Pattern REPEATED_DOTS = Pattern.compile("\\.{2,}");
    // cloned per call, so that a UUID does not need MessageDigest.getInstance
    private static final MessageDigest MD5 = newMd5();

    /**
     * Converts a name to a local part (the part before the '@') of an email
     * address.
     *
     * Will use the first and last names of the provided name, ignoring middle
     * names, and will remove any prefixes or suffixes that are defined in the
     * faker's configuration.
     *
     * @param name The name ({@link Name}) to be converted to a local part.
     * @return A String representing the local part of an email address.
     * @since 2.5.0
     */
    private String toLocalPart(String name) {
        String asciiName = stripAccents(name);
        String[] parts = asciiName.strip().split(" +");

        Object prefixObj = faker.fakeValuesService().fetchObject("name.prefix", faker.getContext());
        final List<String> prefixList = (prefixObj instanceof List<?> list
                && list.stream().allMatch(String.class::isInstance))
                        ? list.stream().map(String.class::cast).toList()
                        : List.of();
        if (parts.length > 0 && prefixList.contains(parts[0])) {
            parts = Arrays.copyOfRange(parts, 1, parts.length);
        }

        Object suffixObj = faker.fakeValuesService().fetchObject("name.suffix", faker.getContext());
        final List<String> suffixList = (suffixObj instanceof List<?> list
                && list.stream().allMatch(String.class::isInstance))
                        ? list.stream().map(String.class::cast).toList()
                        : List.of();
        if (parts.length > 0 && suffixList.contains(parts[parts.length - 1])) {
            parts = Arrays.copyOfRange(parts, 0, parts.length - 1);
        }

        String localPart;
        if (parts.length == 0) {
            localPart = toAsciiLowerCase(asciiName);
        } else if (parts.length == 1) {
            localPart = toAsciiLowerCase(parts[0]);
        } else {
            // Trim dots so that a dotted non-ASCII part (e.g. "И.") counts as empty
            String first = trimDots(toAsciiLowerCase(parts[0]));
            String last = trimDots(toAsciiLowerCase(parts[parts.length - 1]));
            // In a mixed-script name (e.g. "Иван Smith"), replace the part without ASCII letters by digits
            // instead of silently dropping it. If neither part has ASCII letters, the whole-name fallback below applies.
            if (first.isEmpty() != last.isEmpty()) {
                first = first.isEmpty() ? digitsFallback(parts[0]) : first;
                last = last.isEmpty() ? digitsFallback(parts[parts.length - 1]) : last;
            }
            localPart = first + "." + last;
        }
        localPart = trimDots(REPEATED_DOTS.matcher(localPart).replaceAll("."));
        // Truncating may leave a trailing dot
        if (localPart.length() > MAX_LOCAL_PART_LENGTH) {
            localPart = trimDots(localPart.substring(0, MAX_LOCAL_PART_LENGTH));
        }
        // Return a non-empty local part, falling back to digits for non-ASCII scripts (e.g. CJK, Arabic, Cyrillic)
        if (localPart.isEmpty()) {
            localPart = hashDigits(name);
        }
        return localPart;
    }

    /**
     * Returns 8 digits derived from the given name part if it contains letters or digits (e.g. a CJK, Arabic or
     * Cyrillic word), or an empty string if it is just punctuation, which is safe to drop.
     */
    private static String digitsFallback(String part) {
        if (part.codePoints().noneMatch(Character::isLetterOrDigit)) {
            return "";
        }
        return hashDigits(part);
    }

    /**
     * Returns 8 digits derived from the hash of the given text: deterministic, and consumes no random values.
     */
    private static String hashDigits(String text) {
        return String.format(Locale.ROOT, "%08d", Integer.toUnsignedLong(text.hashCode()) % 100_000_000L);
    }

    /**
     * Lower-cases with {@link Locale#ROOT}: the input is already transliterated to ASCII, and a locale such as
     * Turkish would turn {@code I} into the non-ASCII dotless {@code ı}, which {@link #LOCALPART} then drops.
     */
    private static String toAsciiLowerCase(String word) {
        return LOCALPART.matcher(word.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    private static String trimDots(String localPart) {
        int start = 0;
        int end = localPart.length();
        while (start < end && localPart.charAt(start) == '.') start++;
        while (end > start && localPart.charAt(end - 1) == '.') end--;
        return localPart.substring(start, end);
    }

    /**
     * Returns a domain name with a word and a suffix.
     * <p>
     * The domain word is created by sanitizing a name according to RFC 1123
     * (Letter-Digit-Hyphen rules). The result is always a valid ASCII hostname.
     *
     * @return a valid ASCII domain name
     * @since 0.8.0
     */
    public String domainName() {
        return domainWord() + "." + domainSuffix();
    }

    /**
     * Returns a domain word (label without suffix).
     * <p>
     * The word is created by sanitizing a last name according to RFC 1123
     * (Letter-Digit-Hyphen rules). The result is always a valid ASCII hostname label.
     *
     * @return a valid ASCII domain label
     * @since 0.8.0
     */
    public String domainWord() {
        String lastName = faker.name().lastName().toLowerCase(faker.getContext().getLocale()).replace("'", "");
        return HostnameHelper.toAsciiHostnameLabel(lastName, faker.getContext().getLocale());
    }

    /**
     * Returns a domain suffix (TLD).
     * <p>
     * The suffix is sanitized according to RFC 1123 to ensure it is ASCII-compatible.
     * For non-ASCII locales, the suffix is converted to ASCII via the hostname sanitizer.
     *
     * @return a domain suffix (ASCII)
     * @since 0.8.0
     */
    public String domainSuffix() {
        String suffix = resolve("internet.domain_suffix");
        return HostnameHelper.toAsciiHostname(suffix, faker.getContext().getLocale());
    }

    /**
     * Returns a string representing a web URL, randomly including: http/https scheme, port, path
     * elements (2 or none), file element (1 or none), params (2 or none), anchor (1 or none).
     *
     * @return a web URL
     * @since 2.0.0
     */
    public String url() {
        final byte[] bts = faker.random().nextRandomBytes(6);
        return url(bts[0] % 2 == 0, bts[1] % 2 == 0,
            bts[2] % 2 == 0, bts[3] % 2 == 0,
            bts[4] % 2 == 0, bts[5] % 2 == 0);
    }

    /**
     * Returns a string representing a web URL, with various elements controlled by the caller.
     *
     * @param schemeChoice if true will be random http or https, if false will be https
     * @param portChoice   if true a random port will be included, if false no port will be included
     * @param pathChoice   if true two random path elements will be included, if false no path elements will be included
     * @param fileChoice   if true the path will end with a random word element instead of a slash, if false it will end with a slash
     * @param paramsChoice if true two random name value pairs will be included, if false no params will be included
     * @param anchorChoice if true a random anchor will be included, if false no anchor will be included
     * @return a web URL
     * @since 2.0.0
     */
    public String url(boolean schemeChoice, boolean portChoice, boolean pathChoice, boolean fileChoice, boolean paramsChoice, boolean anchorChoice) {
        String scheme = schemeChoice ? faker.selection().oneOf(HTTP_SCHEMES) : "https://";
        String port = portChoice ? (":" + port()) : "";
        String path = pathChoice ? ("/" + slug(faker.lorem().words(2), "/")) : "/";
        String file = fileChoice ? faker.lorem().words(1).get(0) : "";
        String params = paramsChoice ? ("?" + slug(faker.lorem().words(2), "=") + "&" + slug(faker.lorem().words(2), "=")) : "";
        String anchor = anchorChoice ? ("#" + faker.lorem().words(1).get(0)) : "";
        return scheme + webdomain() + port + path + file + params + anchor;
    }

    /**
     * Returns a web domain.
     * <p>
     * The domain is created by combining a first name and domain word, both sanitized
     * according to RFC 1123 (Letter-Digit-Hyphen rules). The result is always a valid
     * ASCII hostname.
     *
     * @return a web domain in the form "www.example.com"
     * @since 2.0.0
     */
    public String webdomain() {
        String firstName = faker.name().firstName().toLowerCase(
            faker.getContext().getLocale()).replace("'", "");
        String firstNameLabel = HostnameHelper.toAsciiHostnameLabel(firstName, faker.getContext().getLocale());
        String combinedLabel = firstNameLabel + "-" + domainWord();
        // Sanitize the combined label to handle cases where concatenation might create issues
        String sanitized = HostnameHelper.toAsciiHostnameLabel(combinedLabel, faker.getContext().getLocale());

        return String.join("",
            "www", ".",
            sanitized,
            ".",
            domainSuffix()
        );
    }

    public String image() {
        String[] dimension = resolve("internet.image_dimension").split("x");
        if (dimension.length == 0) {
            return "";
        } else {
            return image(Integer.parseInt(dimension[0].trim()), Integer.parseInt(dimension[1].trim()));
        }
    }

    public String image(int width, int height) {
        return "https://picsum.photos/%s/%s".formatted(width, height);
    }

    public String image(int width, int height, String seed) {
        return "https://picsum.photos/seed/%s/%s/%s".formatted(seed, width, height);
    }

    public String httpMethod() {
        return resolve("internet.http_method");
    }

    /**
     * Returns a port number between 0 and 65535
     *
     * @return a port number
     */
    public int port() {
        return port(MIN_PORT_NUMBER, MAX_PORT_NUMBER);
    }

    /**
     * Returns a port number within given range
     *
     * @param range either Well-Known Ports (0-1023), Registered Ports (1024-49151) or Dynamic/Private Ports (49152-65535)
     * @return a port number
     */
    public int port(PortRange range) {
        return port(range.from, range.to);
    }

    /**
     * Returns a port number between {@code from} and {@code to} (inclusive)
     *
     * @param from minimum port number (must not be less than 0)
     * @param to maximum port number (must not be greater than 65535)
     * @return a port number within given range
     */
    public int port(int from, int to) {
        if (from < MIN_PORT_NUMBER)
            throw new IllegalArgumentException("Port number %s cannot be less than %s".formatted(from, MIN_PORT_NUMBER));
        if (to > MAX_PORT_NUMBER)
            throw new IllegalArgumentException("Port number %s cannot be greater than %s".formatted(to, MAX_PORT_NUMBER));
        return faker.random().nextInt(from, to);
    }

    /**
     * <p>Returns a MAC address in the following format: 6-bytes in MM:MM:MM:SS:SS:SS format.</p>
     *
     * @param prefix a prefix to put on the front of the address
     * @return a correctly formatted MAC address
     */
    public String macAddress(@Nullable String prefix) {
        final String tmp = (prefix == null) ? "" : prefix;
        final int prefixLength = tmp.trim().isEmpty()
            ? 0
            : COLON.split(tmp).length;

        final StringBuilder out = new StringBuilder(tmp);
        for (int i = 0; i < 6 - prefixLength; i++) {
            if (!out.isEmpty()) {
                out.append(':');
            }
            out.append(Integer.toHexString(faker.random().nextInt(16)));
            out.append(Integer.toHexString(faker.random().nextInt(16)));
        }
        return out.toString();
    }

    /**
     * @see Internet#macAddress(String)
     */
    public String macAddress() {
        return macAddress("");
    }

    /**
     * returns an IPv4 address in dot separated octets.
     *
     * @return a correctly formatted IPv4 address.
     */
    public String ipV4Address() {
        return getIpV4Address().getHostAddress();
    }

    /**
     * returns an IPv4 address.
     *
     * @return an IPv4 address.
     */
    public InetAddress getIpV4Address() {
        return inet4Address(
            (byte) (faker.random().nextInt(254) + 2),
            (byte) (faker.random().nextInt(254) + 2),
            (byte) (faker.random().nextInt(254) + 2),
            (byte) (faker.random().nextInt(254) + 2)
        );
    }

    /**
     * @return a valid private IPV4 address in dot notation
     */
    public String privateIpV4Address() {
        return getPrivateIpV4Address().getHostAddress();
    }

    /**
     * @return a private IPV4 address (RFC 1918: 10/8, 172.16/12 or 192.168/16)
     */
    public InetAddress getPrivateIpV4Address() {
        final Byte[] PRIVATE_FIRST_OCTET = {10, (byte) 192, (byte) 172};
        final Byte[] PRIVATE_SECOND_OCTET_172 = {16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31};

        final RandomService r = faker.random();
        byte first = random(PRIVATE_FIRST_OCTET),
            second = (byte) r.nextInt(256),
            third = (byte) r.nextInt(256),
            fourth = (byte) r.nextInt(256);

        switch (first) {
            case (byte) 172 -> second = random(PRIVATE_SECOND_OCTET_172);
            case (byte) 192 -> second = (byte) 168;
        }
        return inet4Address(first, second, third, fourth);
    }

    /**
     * @return a valid public IPV4 address in dot notation
     */
    public String publicIpV4Address() {
        return getPublicIpV4Address().getHostAddress();
    }

    /**
     * @return a valid public IPV4 address
     */
    public InetAddress getPublicIpV4Address() {
        final RandomService r = faker.random();

        InetAddress address;
        do {
            address = inet4Address((byte) r.nextInt(256), (byte) r.nextInt(256), (byte) r.nextInt(256), (byte) r.nextInt(256));
        } while (isLocalOrReservedIpV4(address));
        return address;
    }

    /**
     * True for IPv4 addresses that are not globally routable:
     * private (10/8, 172.16/12, 192.168/16), loopback (127/8), link-local (169.254/16),
     * "this network" (0/8), shared address space (100.64/10), IETF protocol assignments (192.0.0/24),
     * documentation (192.0.2/24, 198.51.100/24, 203.0.113/24), benchmarking (198.18/15),
     * multicast (224/4), reserved (240/4) and broadcast (255.255.255.255).
     */
    static boolean isLocalOrReservedIpV4(InetAddress address) {
        if (address.isSiteLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        int first = bytes[0] & 0xFF;
        int second = bytes[1] & 0xFF;
        int third = bytes[2] & 0xFF;
        return first == 0
            || first >= 224
            || (first == 100 && (second & 0xC0) == 64)
            || (first == 192 && second == 0 && (third == 0 || third == 2))
            || (first == 198 && (second == 18 || second == 19))
            || (first == 198 && second == 51 && third == 100)
            || (first == 203 && second == 0 && third == 113);
    }

    /**
     * @return a valid IPV4 CIDR
     */
    public String ipV4Cidr() {
        return ipV4Address() +
            '/' +
            (faker.random().nextInt(31) + 1);
    }

    /**
     * <p>Returns an IPv6 address in hh:hh:hh:hh:hh:hh:hh:hh format.</p>
     *
     * @return a correctly formatted IPv6 address.
     */
    public String ipV6Address() {
        return getIpV6Address().getHostAddress();
    }

    /**
     * <p>Returns an IPv6 address in hh:hh:hh:hh:hh:hh:hh:hh format.</p>
     *
     * @return a IPV6 address.
     */
    public InetAddress getIpV6Address() {
        final RandomService random = faker.random();
        final char[] res = new char[4 * 8 + 7];
        for (int i = 0; i < 8; i++) {
            int offset = 4 * i;
            if (i > 0) {
                res[i - 1 + offset] = ':';
            }
            char[] hex = random.hex(4, false).toCharArray();
            System.arraycopy(hex, 0, res, i + offset, hex.length);
        }
        return inet6Address(String.valueOf(res));
    }

    /**
     * @return a valid IPV6 CIDR
     */
    public String ipV6Cidr() {
        return ipV6Address() +
            '/' +
            (faker.random().nextInt(127) + 1);
    }

    /**
     * @return a slug using '_' as the word separator and two {@link Lorem} words as the values
     */
    public String slug() {
        return slug(faker.lorem().words(2), "_");
    }

    /**
     * @param wordsOrNull if null, then 2 {@link Lorem} words
     * @param glueOrNull  if null, "_"
     * @return a slug string combining wordsOrNull with glueOrNull (ex. x_y)
     */
    public String slug(@Nullable List<String> wordsOrNull, @Nullable String glueOrNull) {
        final String glue = glueOrNull == null
            ? "_"
            : glueOrNull;
        final List<String> words = wordsOrNull == null
            ? faker.lorem().words(2)
            : wordsOrNull;

        final StringBuilder slug = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                slug.append(glue);
            }
            slug.append(words.get(i));
        }
        return slug.toString();
    }

    /**
     * Returns a UUID (type 3) as String.
     * Use this method (instead of {@link #uuid() uuid}) if you are
     * using a constant random seed and require the same output for different faker instances.     *
     *
     * @return a uuid as string.
     */
    public String uuidv3() {
        return nameUuid(3);
    }

    public String uuidv4() {
        return uuid();
    }

    public String uuidv7() {
        // a random timestamp rather than the current time, so that the same seed gives the same UUID
        long timestamp = faker.random().nextLong();

        // Generate random bits
        long randomBits1 = faker.random().nextLong();
        long randomBits2 = faker.random().nextLong();

        return toUuid(timestamp, randomBits1 ^ randomBits2, 7);
    }

    /**
     * Returns a UUID (type 4) as String.
     * <p>
     * This returns a repeatable version of a version 4 UUID, which is a bit against the idea of a version 4 UUID,
     * but this is a faker library, not a UUID library.
     *
     * @return a v4 uuid as string.
     */
    public String uuid() {
        return nameUuid(4);
    }

    // UUID.nameUUIDFromBytes(faker.random().nextRandomBytes(16)) with the given version
    private String nameUuid(long version) {
        ByteBuffer md5 = ByteBuffer.wrap(md5().digest(faker.random().nextRandomBytes(16)));
        return toUuid(md5.getLong(0), md5.getLong(8), version);
    }

    // the UUID string of msb and lsb with the given version and the IETF variant
    private static String toUuid(long msb, long lsb, long version) {
        return new UUID((msb & ~0xF000L) | (version << 12), (lsb & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L).toString();
    }

    private static MessageDigest md5() {
        try {
            return (MessageDigest) MD5.clone();
        } catch (CloneNotSupportedException e) {
            return newMd5();
        }
    }

    private static MessageDigest newMd5() {
        try {
            return MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new InternalError("MD5 not supported", e);
        }
    }

    private <T> T random(T[] src) {
        return src[faker.random().nextInt(src.length)];
    }

    public String userAgent(@Nullable UserAgent userAgent) {
        UserAgent agent = userAgent;

        if (agent == null) {
            agent = UserAgent.any(faker);
        }

        String userAgentKey = "internet.user_agent." + agent.toString();
        return resolve(userAgentKey);
    }

    public String userAgent() {
        return userAgent(null);
    }

    public enum UserAgent {
        AOL("aol"),
        CHROME("chrome"),
        FIREFOX("firefox"),
        INTERNET_EXPLORER("internet_explorer"),
        NETSCAPE("netscape"),
        OPERA("opera"),
        SAFARI("safari");

        //Browser's name in corresponding yaml (internet.yml) file.
        private final String browserName;

        UserAgent(String browserName) {
            this.browserName = browserName;
        }

        private static UserAgent any(BaseProviders faker) {
            UserAgent[] agents = UserAgent.values();
            int randomIndex = (int) (faker.random().nextDouble() * agents.length);
            return agents[randomIndex];
        }

        @Override
        public String toString() {
            return browserName;
        }
    }

    public String botUserAgent(@Nullable BotUserAgent vendor) {
        BotUserAgent agent = vendor;

        if (agent == null) {
            agent = BotUserAgent.any(faker);
        }

        String userAgentKey = "internet.bot_user_agent." + agent.toString();
        return resolve(userAgentKey);
    }

    public String botUserAgentAny() {
        return botUserAgent(null);
    }

    public enum BotUserAgent {
        GOOGLEBOT("googlebot"),
        BINGBOT("bingbot"),
        DUCKDUCKBOT("duckduckbot"),
        BAIDUSPIDER("baiduspider"),
        YANDEXBOT("yandexbot");

        //Browser's name in corresponding yaml (internet.yml) file.
        private final String browserName;

        BotUserAgent(String browserName) {
            this.browserName = browserName;
        }

        private static BotUserAgent any(BaseProviders faker) {
            return faker.selection().oneOf(BotUserAgent.class);
        }

        @Override
        public String toString() {
            return browserName;
        }
    }

    private static InetAddress inet4Address(byte first, byte second, byte third, byte fourth) {
        try {
            return Inet4Address.getByAddress(new byte[]{first, second, third, fourth});
        } catch (UnknownHostException e) {
            throw new RuntimeException("Failed to create Inet4Address from %s %s %s %s".formatted(first, second, third, fourth), e);
        }
    }

    private static InetAddress inet6Address(String host) {
        try {
            return Inet6Address.getByName(host);
        } catch (UnknownHostException e) {
            throw new RuntimeException("Failed to create Inet6Address from host '%s'".formatted(host), e);
        }
    }

    public enum PortRange {
        WellKnownPorts(0, 1023),
        RegisteredPorts(1024, 49151),
        DynamicPrivatePorts(49152, 65535);

        private final int from;
        private final int to;

        PortRange(int from, int to) {
            this.from = from;
            this.to = to;
        }
    }
}
