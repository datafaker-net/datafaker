package net.datafaker.providers.base;

import net.datafaker.Faker;
import net.datafaker.providers.base.Internet.PortRange;
import net.datafaker.service.FakeValuesService;
import org.apache.commons.validator.routines.EmailValidator;
import org.assertj.core.api.Condition;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.lang.Integer.parseInt;
import static net.datafaker.providers.base.Internet.PortRange.RegisteredPorts;
import static net.datafaker.providers.base.Internet.PortRange.WellKnownPorts;
import static org.assertj.core.api.Assertions.anyOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class InternetTest {

    public static final Pattern IPV6_HOST_ADDRESS = Pattern.compile("[0-9a-fA-F]{1,4}(:([0-9a-fA-F]{1,4})){1,7}");
    // RFC 1123 compliant hostname patterns (used in our new/modified domain tests)
    private static final Pattern RFC_1123_LABEL = Pattern.compile("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$");
    private static final Pattern RFC_1123_DOMAIN = Pattern.compile("^([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$");
    private final Faker faker = new Faker();

    @RepeatedTest(10)
    void emailSubject() {
        assertThat(faker.internet().emailSubject()).isNotBlank();
    }

    @Test
    void testEmailAddress() {
        String emailAddress = faker.internet().emailAddress();
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();
    }

    @Test
    void testEmailAddressWithNameParameter() {
        String username = faker.credentials().username();
        String emailAddress = faker.internet().emailAddress(username);
        assertThat(emailAddress).startsWith(username + "@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Hal");
        assertThat(emailAddress).startsWith("hal@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("T-800");
        assertThat(emailAddress).startsWith("t800@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("John McClane");
        assertThat(emailAddress).startsWith("john.mcclane@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Tom Marvolo Riddle");
        assertThat(emailAddress).startsWith("tom.riddle@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Dr. Emmett Brown");
        assertThat(emailAddress).startsWith("emmett.brown@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Dr. Henry Indiana Jones Jr.");
        assertThat(emailAddress).startsWith("henry.jones@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Jeanne d'Arc");
        assertThat(emailAddress).startsWith("jeanne.darc@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        emailAddress = faker.internet().emailAddress("Jeanne d’Arc");
        assertThat(emailAddress).startsWith("jeanne.darc@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();
    }

    @Test
    void testEmailAddressTypeSafety() {
        Faker spyedFaker = spy();
        FakeValuesService mockedFakeValuesService = mock();

        when(spyedFaker.fakeValuesService()).thenReturn(mockedFakeValuesService);
        when(mockedFakeValuesService.fetchObject("name.prefix", spyedFaker.getContext()))
            .thenReturn(Set.of());
        when(mockedFakeValuesService.fetchObject("name.suffix", spyedFaker.getContext()))
            .thenReturn(Set.of());

        String emailAddress = spyedFaker.internet().emailAddress("John McClane");
        assertThat(emailAddress).startsWith("john.mcclane@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();

        List<Integer> wrongListType = new ArrayList<>();
        wrongListType.add(1);

        when(mockedFakeValuesService.fetchObject("name.prefix", spyedFaker.getContext()))
            .thenReturn(wrongListType);
        when(mockedFakeValuesService.fetchObject("name.suffix", spyedFaker.getContext()))
            .thenReturn(wrongListType);

        emailAddress = spyedFaker.internet().emailAddress("John McClane");
        assertThat(emailAddress).startsWith("john.mcclane@");
        assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();
    }

    @Test
    void testSafeEmailAddress() {
        List<String> emails = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            String emailAddress = faker.internet().safeEmailAddress();
            assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();
            emails.add(emailAddress);
        }
        final String safeDomain = faker.internet().resolve("internet.safe_email");

        assertThat(emails.stream().filter(t -> t.endsWith("@" + safeDomain)).collect(Collectors.toList()))
            .isNotEmpty();
    }

    @Test
    void testSafeEmailAddressWithNameParameter() {
        List<String> emails = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            String emailAddress = faker.internet().safeEmailAddress("John McClane");
            assertThat(emailAddress).startsWith("john.mcclane@");
            assertThat(EmailValidator.getInstance().isValid(emailAddress)).isTrue();
            emails.add(emailAddress);
        }
        final String safeDomain = faker.internet().resolve("internet.safe_email");

        assertThat(emails.stream().filter(t -> t.endsWith("@" + safeDomain)).collect(Collectors.toList()))
            .isNotEmpty();
    }

    @Test
    void testEmailAddressDoesNotIncludeAccentsInTheLocalPart() {
        String emailAddress = faker.internet().emailAddress("áéíóú");
        assertThat(emailAddress).startsWith("aeiou@");
    }

    @Test
    void testSafeEmailAddressDoesNotIncludeAccentsInTheLocalPart() {
        String emailAddress = faker.internet().safeEmailAddress("áéíóú");
        assertThat(emailAddress).startsWith("aeiou@");
    }

    @Test
    void testEmailAddressKeepsDStrokeAsDInTheLocalPart() {
        assertThat(faker.internet().safeEmailAddress("Đinh Dung")).startsWith("dinh.dung@");
        assertThat(faker.internet().emailAddress("Nguyễn Văn Đức")).startsWith("nguyen.duc@");
    }

    @ParameterizedTest
    @CsvSource({
        "Paweł Łukasiewicz, pawel.lukasiewicz",
        "Søren Kierkegaard, soren.kierkegaard",
        "Jürgen Großmann, jurgen.grossmann",
        "Æsa Bjørnæs, aesa.bjornaes",
        "Œdipe Cœur, oedipe.coeur",
        "Þóra Ðórsdóttir, thora.dorsdottir",
        "Ħamrun Ŧest, hamrun.test",
        "Işık Ilgaz, isik.ilgaz",
        "Marceŀla Coŀlell, marcella.collell",
        "Ĳsbrand Ĳzerman, ijsbrand.ijzerman",
    })
    void testEmailAddressTransliteratesLettersNotDecomposedByNfd(String name, String expectedLocalPart) {
        assertThat(faker.internet().safeEmailAddress(name)).startsWith(expectedLocalPart + "@");
    }

    @Test
    void testEmailAddressLowercasesIndependentlyOfTurkishLocale() {
        Faker trFaker = new Faker(new Locale("tr"));
        assertThat(trFaker.internet().safeEmailAddress("Işık Ilgaz")).startsWith("isik.ilgaz@");
        assertThat(trFaker.internet().safeEmailAddress("İsmail İbrahim")).startsWith("ismail.ibrahim@");
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 晓东 范",
        "ja-JP, 山田 太郎",
        "ko-KR, 김민수",
        "ar, محمد علي",
        "ru, Иван Иванов",
    })
    void testEmailAddressFallsBackToDigitsWhenNameHasNoAsciiLetters(String localeTag, String name) {
        Faker localized = new Faker(Locale.forLanguageTag(localeTag));
        Pattern nonEmptyLocalPart = Pattern.compile("^[a-z0-9]+(?:\\.[a-z0-9]+)*@.+$");
        for (int i = 0; i < 10; i++) {
            assertThat(localized.internet().emailAddress()).matches(nonEmptyLocalPart);
            assertThat(localized.internet().safeEmailAddress()).matches(nonEmptyLocalPart);
        }
        // Deterministic: the same name always yields the same 8-digit local part, regardless of the domain
        String localPart = localized.internet().emailAddress(name).split("@")[0];
        assertThat(localPart).matches("\\d{8}");
        assertThat(localized.internet().safeEmailAddress(name)).startsWith(localPart + "@");
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, qq.com",
        "zh-TW, hinet.net"
    })
    void chineseEmailAddress(String localeTag, String localDomain) {
        Faker localized = new Faker(Locale.forLanguageTag(localeTag));
        List<String> freeEmail = localized.fakeValuesService().fetchObject("internet.free_email", localized.getContext());

        assertThat(freeEmail).contains(localDomain).allMatch(domain -> domain.matches("[a-z0-9-]+(\\.[a-z0-9-]+)+"));
        for (int i = 0; i < 50; i++) {
            String emailAddress = localized.internet().emailAddress();
            assertThat(emailAddress.substring(emailAddress.indexOf('@') + 1)).isIn(freeEmail);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 想玩个游戏吗？",
        "zh-TW, 想玩個遊戲嗎？"
    })
    void chineseEmailSubject(String localeTag, String expectedSubject) {
        Faker localized = new Faker(Locale.forLanguageTag(localeTag));
        List<String> subjects = localized.fakeValuesService().fetchObject("internet.email_subject", localized.getContext());

        assertThat(subjects).contains(expectedSubject);
        for (String subject : subjects) {
            assertChineseEmailSubject(localized, subject);
        }
        assertChineseEmailSubject(localized, localized.internet().emailSubject());
    }

    private static void assertChineseEmailSubject(Faker localized, String subject) {
        assertThat(localized.expression(subject))
            .doesNotContain("#{")
            .containsPattern("\\p{IsHan}");
    }

    @ParameterizedTest
    @CsvSource({
        "Иван Smith, Иван Jones",
        "И. Smith, И. Jones",
        "Фёдор Smith, Фёдор Jones",
        "김민수 Smith, 김민수 Jones",
        "Dr. محمد Smith Jr., محمد Jones",
    })
    void testEmailAddressReplacesNonAsciiFirstNameByDigits(String name, String sameFirstName) {
        String localPart = faker.internet().emailAddress(name).split("@")[0];
        assertThat(localPart).matches("\\d{8}\\.smith");
        String digits = localPart.substring(0, 8);
        assertThat(faker.internet().safeEmailAddress(name)).startsWith(localPart + "@");
        // The digits are derived from the non-ASCII part alone
        assertThat(faker.internet().emailAddress(sameFirstName)).startsWith(digits + ".jones@");
    }

    @ParameterizedTest
    @ValueSource(strings = {"John 李", "John 李.", "Jane Mary 李"})
    void testEmailAddressReplacesNonAsciiLastNameByDigits(String name) {
        assertThat(faker.internet().emailAddress(name)).matches("^j(ohn|ane)\\.\\d{8}@.+$");
        assertThat(faker.internet().safeEmailAddress(name)).matches("^j(ohn|ane)\\.\\d{8}@.+$");
    }

    @ParameterizedTest
    @CsvSource({
        "' John Smith', john.smith",
        "'John  Smith ', john.smith",
        "'  Hal', hal",
    })
    void testEmailAddressIgnoresExtraSpaces(String name, String expectedLocalPart) {
        assertThat(faker.internet().emailAddress(name)).startsWith(expectedLocalPart + "@");
    }

    @Test
    void testEmailAddressKeepsNonAsciiFirstNameAfterLeadingSpace() {
        String expected = faker.internet().emailAddress("Иван Smith").split("@")[0];
        assertThat(expected).matches("\\d{8}\\.smith");
        assertThat(faker.internet().emailAddress(" Иван Smith")).startsWith(expected + "@");
    }

    @Test
    void testEmailAddressKeepsInnerDotsOfInitials() {
        assertThat(faker.internet().emailAddress("J.R. Ewing")).startsWith("j.r.ewing@");
    }

    @Test
    void testEmailAddressDropsPunctuationOnlyNamePart() {
        assertThat(faker.internet().emailAddress("John -")).startsWith("john@");
        assertThat(faker.internet().emailAddress("- Smith")).startsWith("smith@");
        assertThat(faker.internet().emailAddress("John .")).startsWith("john@");
    }

    @Test
    void testEmailAddressTruncatesLocalPartTo64Characters() {
        // 40 + 1 + 40 = 81 chars, truncated to 64
        String longName = "a".repeat(40) + " " + "b".repeat(40);
        String expectedLocalPart = "a".repeat(40) + "." + "b".repeat(23);
        assertThat(faker.internet().emailAddress(longName)).startsWith(expectedLocalPart + "@");
        assertThat(faker.internet().safeEmailAddress(longName)).startsWith(expectedLocalPart + "@");
    }

    @Test
    void testEmailAddressTruncationDropsTrailingDot() {
        // 63 + 1 + 1 = 65 chars; truncating to 64 leaves a trailing dot, which must be trimmed
        String longName = "a".repeat(63) + " b";
        assertThat(faker.internet().emailAddress(longName)).startsWith("a".repeat(63) + "@");
    }

    @ParameterizedTest
    @CsvSource({
        "Mr., mr",
        "Mr. Jr., mr.jr",
    })
    void testEmailAddressFromNameThatIsOnlyPrefixOrSuffix(String name, String expectedLocalPart) {
        assertThat(faker.internet().safeEmailAddress(name)).startsWith(expectedLocalPart + "@");
    }

    @Test
    void testWebdomain() {
        // RFC 1123 compliant: www.<label>.<suffix>
        // Each label (including suffix labels) is [a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?
        String webdomain = faker.internet().webdomain();
        assertThat(webdomain).matches("^www\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$");
        // Also verify it can be used in a URL
        assertDoesNotThrow(() -> new URL("https://" + webdomain + "/"));
    }

    @RepeatedTest(10)
    void testUrl() {
        // This test assumes that java.net.URL has better validation than we can come up with in
        // regex.
        String url = faker.internet().url();
        assertDoesNotThrow(() -> new URL(url));
    }

    @Test
    void testImage() {
        String imageUrl = faker.internet().image();
        assertThat(imageUrl).matches("^https://picsum\\.photos/\\d{1,4}/\\d{1,4}$");
    }

    @Test
    void testDomainName() {
        // RFC 1123 compliant: each label is [a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?
        assertThat(faker.internet().domainName()).matches(RFC_1123_DOMAIN);
    }

    @Test
    void testDomainWord() {
        // RFC 1123 compliant label: [a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?
        assertThat(faker.internet().domainWord()).matches(RFC_1123_LABEL);
    }

    @Test
    void testDomainSuffix() {
        assertThat(faker.internet().domainSuffix()).matches("\\w{2,4}");
    }

    @Test
    void turkishDomainSuffixIstanbul() {
        final BaseFaker f = new BaseFaker(Locale.forLanguageTag("tr-TR"));
        assertThat(Stream.generate(() -> f.internet().domainSuffix()).limit(500))
            .contains("istanbul")
            .doesNotContain("example.istanbul");
    }

    @Test
    void testImageWithExplicitParams() {
        String imageUrl = faker.internet().image(800, 600, "lorem");
        assertThat(imageUrl).matches("^https://picsum\\.photos/seed/lorem/800/600$");
    }

    @Test
    void testHttpMethod() {
        assertThat(faker.internet().httpMethod()).isNotEmpty();
    }

    @RepeatedTest(10)
    void testPort() {
        assertThat(faker.internet().port()).isBetween(0, 65535);
    }

    @RepeatedTest(10)
    void portWithinGivenBounds() {
        assertThat(faker.internet().port(0, 1)).isBetween(0, 1);
        assertThat(faker.internet().port(100, 200)).isBetween(100, 200);
        assertThat(faker.internet().port(1000, 1000)).isEqualTo(1000);
        assertThat(faker.internet().port(65535, 65535)).isEqualTo(65535);
    }

    @RepeatedTest(10)
    void portWithinGivenRange() {
        assertThat(faker.internet().port(WellKnownPorts)).isBetween(0, 1023);
        assertThat(faker.internet().port(RegisteredPorts)).isBetween(1024, 49151);
        assertThat(faker.internet().port(PortRange.DynamicPrivatePorts)).isBetween(49152, 65535);
    }

    @Test
    void portWithinGivenRange_validation() {
        assertThatThrownBy(() -> faker.internet().port(-1, 100))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Port number -1 cannot be less than 0");

        assertThatThrownBy(() -> faker.internet().port(100, 99))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Min (100) > Max (99)");

        assertThatThrownBy(() -> faker.internet().port(65535, 65536))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Port number 65536 cannot be greater than 65535");
    }

    private Condition<String> getCharacterCondition(char c, int expectedCnt) {
        return new Condition<>(s -> {
            int cnt = 0;
            if (s.length() < expectedCnt) {
                return false;
            }
            for (int i = 0; i < s.length(); i++) {
                if (s.charAt(i) == c) {
                    cnt++;
                }
                if (cnt > expectedCnt) {
                    return false;
                }
            }
            return cnt == expectedCnt;
        }, "Expect " + expectedCnt + " colons");
    }

    @Test
    void testMacAddress() {
        Condition<String> colon = getCharacterCondition(':', 5);
        assertThat(faker.internet().macAddress()).is(colon);
        assertThat(faker.internet().macAddress("")).is(colon);

        assertThat(faker.internet().macAddress("fa:fa:fa"))
            .startsWith("fa:fa:fa")
            .is(colon);

        assertThat(faker.internet().macAddress("01:02"))
            .startsWith("01:02")
            .is(colon);

        // loop through 1000 times just to 'run it through the wringer'
        for (int i = 0; i < 1000; i++) {
            assertThat(faker.internet().macAddress()).matches("[0-9a-fA-F]{2}(:([0-9a-fA-F]{1,4})){5}");
        }
    }

    @Test
    void testIpV4Address() {
        Condition<String> colon = getCharacterCondition('.', 3);
        assertThat(faker.internet().ipV4Address()).is(colon);
        for (int i = 0; i < 100; i++) {
            final String[] octets = faker.internet().getIpV4Address().getHostAddress().split("\\.");
            assertThat(parseInt(octets[0])).isBetween(0, 255);
            assertThat(parseInt(octets[1])).isBetween(0, 255);
            assertThat(parseInt(octets[2])).isBetween(0, 255);
            assertThat(parseInt(octets[3])).isBetween(0, 255);
        }
    }

    @Test
    void testIpV4Cidr() {
        assertThat(faker.internet().ipV4Cidr())
            .is(getCharacterCondition('.', 3))
            .is(getCharacterCondition('/', 1));

        for (int i = 0; i < 1000; i++) {
            assertThat(parseInt(faker.internet().ipV4Cidr().split("/")[1]))
                .isBetween(1, 32);
        }
    }

    @Test
    void testPrivateIpV4Address() {
        String tenDot = "^10\\..+";
        String oneNineTwo = "^192\\.168\\..+";
        String oneSevenTwo = "^172\\.(16|17|18|19|20|21|22|23|24|25|26|27|28|29|30|31)\\..+";

        for (int i = 0; i < 1000; i++) {
            InetAddress address = faker.internet().getPrivateIpV4Address();
            assertThat(address.isSiteLocalAddress()).as(address.toString()).isTrue();
            assertThat(address.getHostAddress()).is(anyOf(
                new Condition<>(s -> s.matches(tenDot), "tenDot"),
                new Condition<>(s -> s.matches(oneNineTwo), "oneNineTwo"),
                new Condition<>(s -> s.matches(oneSevenTwo), "oneSevenTwo")
            ));
        }
    }

    @Test
    void testPublicIpV4Address() {
        // doesNotMatch() needs the whole address to match, so every pattern ends with .*
        String tenDot = "^10\\..*";
        String oneTwoSeven = "^127\\..*";
        String oneSixNine = "^169\\.254\\..*";
        String oneNineTwo = "^192\\.168\\..*";
        String oneSevenTwo = "^172\\.(16|17|18|19|20|21|22|23|24|25|26|27|28|29|30|31)\\..*";

        for (int i = 0; i < 1000; i++) {
            String addr = faker.internet().getPublicIpV4Address().getHostAddress();
            assertThat(addr).doesNotMatch(tenDot)
                .doesNotMatch(oneTwoSeven)
                .doesNotMatch(oneSixNine)
                .doesNotMatch(oneNineTwo)
                .doesNotMatch(oneSevenTwo);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "10.0.0.1, true",
        "127.0.0.1, true",
        "169.254.1.1, true",
        "169.253.1.1, false",
        "172.15.0.1, false",
        "172.16.0.1, true",
        "172.31.255.255, true",
        "172.32.0.1, false",
        "192.168.1.1, true",
        "192.167.1.1, false",
        "0.0.0.0, true",
        "0.1.2.3, true",
        "1.0.0.1, false",
        "100.63.255.255, false",
        "100.64.0.1, true",
        "100.127.255.255, true",
        "100.128.0.1, false",
        "192.0.0.1, true",
        "192.0.1.1, false",
        "192.0.2.1, true",
        "192.0.3.1, false",
        "198.17.255.255, false",
        "198.18.0.1, true",
        "198.19.255.255, true",
        "198.20.0.1, false",
        "198.51.100.1, true",
        "198.51.101.1, false",
        "203.0.113.1, true",
        "203.0.114.1, false",
        "223.255.255.255, false",
        "224.0.0.1, true",
        "239.255.255.255, true",
        "240.0.0.1, true",
        "255.255.255.255, true",
        "8.8.8.8, false"
    })
    void testIsLocalOrReservedIpV4(String ip, boolean expected) throws Exception {
        assertThat(Internet.isLocalOrReservedIpV4(InetAddress.getByName(ip))).isEqualTo(expected);
    }

    @Test
    void testIpV6() {
        assertThat(faker.internet().ipV6Address()).is(getCharacterCondition(':', 7));

        for (int i = 0; i < 1000; i++) {
            assertThat(faker.internet().getIpV6Address().getHostAddress()).matches(IPV6_HOST_ADDRESS);
        }
    }

    @Test
    void testIpV6Cidr() {
        assertThat(faker.internet().ipV6Cidr())
            .is(getCharacterCondition(':', 7))
            .is(getCharacterCondition('/', 1));

        for (int i = 0; i < 1000; i++) {
            assertThat(parseInt(faker.internet().ipV6Cidr().split("/")[1]))
                .isBetween(1, 128);
        }
    }

    @RepeatedTest(10)
    void testSlugWithParams() {
        assertThat(faker.internet().slug(List.of("a", "b"), "-")).matches("[a-zA-Z]+-[a-zA-Z]+");
    }

    @RepeatedTest(10)
    void testSlug() {
        assertThat(faker.internet().slug()).matches("[a-zA-Z]+_[a-zA-Z]+");
    }

    @Test
    void testUuidv3ConstantRandomSeed() {
        final int randomSeed = 42;
        // Two fakers, same random seed.
        final BaseFaker faker1 = new BaseFaker(new Random(randomSeed));
        final BaseFaker faker2 = new BaseFaker(new Random((randomSeed)));
        // Keep it simple and without loops, three examples should suffice to act as the general case.
        final String faker1Uuidv3First = faker1.internet().uuidv3();
        final String faker1Uuidv3Second = faker1.internet().uuidv3();
        final String faker1Uuidv3Third = faker1.internet().uuidv3();
        final String faker2Uuidv3First = faker2.internet().uuidv3();
        final String faker2Uuidv3Second = faker2.internet().uuidv3();
        final String faker2Uuidv3Third = faker2.internet().uuidv3();
        // Two different fakers with the same random seed should produce the same uuids.
        assertThat(faker1Uuidv3First).isEqualTo(faker2Uuidv3First);
        assertThat(faker1Uuidv3Second).isEqualTo(faker2Uuidv3Second);
        assertThat(faker1Uuidv3Third).isEqualTo(faker2Uuidv3Third);
    }

    @Test
    void uuidMatchesJdk() {
        assertUuidsMatchJdk(42, 100);
    }

    // concurrent calls must not mix their inputs in a shared MD5 digest
    @Test
    void uuidMatchesJdkConcurrently() throws Exception {
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (int seed = 0; seed < threads; seed++) {
                long threadSeed = seed;
                results.add(executor.submit(() -> {
                    start.await();
                    assertUuidsMatchJdk(threadSeed, 10_000);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static void assertUuidsMatchJdk(long seed, int count) {
        BaseFaker faker = new BaseFaker(new Random(seed));
        Random random = new Random(seed);
        byte[] name = new byte[16];
        for (int i = 0; i < count; i++) {
            random.nextBytes(name);
            String v3 = UUID.nameUUIDFromBytes(name).toString();
            assertThat(faker.internet().uuidv3()).isEqualTo(v3);

            random.nextBytes(name);
            v3 = UUID.nameUUIDFromBytes(name).toString();
            assertThat(faker.internet().uuid()).isEqualTo(v3.substring(0, 14) + '4' + v3.substring(15));
        }
    }

    @RepeatedTest(10)
    void testUuidv3() {
        assertThat(faker.internet().uuidv3()).matches("^[0-9a-f]{8}-[0-9a-f]{4}-3[0-9a-f]{3}-[0-9a-f]{4}-[0-9a-f]{12}$");
    }

    @RepeatedTest(10)
    void testUuid() {
        assertThat(faker.internet().uuid()).matches("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");
    }

    @RepeatedTest(10)
    void testUuidv4() {
        assertThat(faker.internet().uuidv4()).matches("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[0-9a-f]{4}-[0-9a-f]{12}$");
    }

    @Test
    void uuidv7ForFixedSeed() {
        BaseFaker faker = new BaseFaker(new Random(42));
        assertThat(faker.internet().uuidv7()).isEqualTo("ba419d35-0dfe-7af7-a1ef-8702fd6e7b63");
        assertThat(faker.internet().uuidv7()).isEqualTo("46ee9d82-b52c-756d-8d22-0d0364e49b46");
        assertThat(faker.internet().uuidv7()).isEqualTo("5e688e99-61b3-7c88-b025-6ce773a7e974");
    }

    @RepeatedTest(10)
    void testUuidv7() {
        assertThat(faker.internet().uuidv7()).matches("^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[0-9a-f]{4}-[0-9a-f]{12}$");
    }

    @RepeatedTest(10)
    void testFarsiIDNs() {
        // in this case, we're just making sure Farsi doesn't blow up.
        // there have been issues with Farsi not being produced.
        final BaseFaker f = new BaseFaker(new Locale("fa"));
        assertThat(f.internet().domainName()).isNotEmpty();
        assertThat(f.internet().emailAddress()).isNotEmpty();
        assertThat(f.internet().safeEmailAddress()).isNotEmpty();
        assertThat(f.internet().webdomain()).isNotEmpty();
    }

    @Test
    void testUserAgent() {
        Internet.UserAgent[] agents = Internet.UserAgent.values();
        for (var agent : agents) {
            assertThat(faker.internet().userAgent(agent)).isNotEmpty();
        }

        //Test faker.internet().userAgentAny() for random user_agent retrieval.
        assertThat(faker.internet().userAgent()).isNotEmpty();
    }

    @Test
    void testBotUserAgent() {
        Internet.BotUserAgent[] agents = Internet.BotUserAgent.values();
        for (var agent : agents) {
            assertThat(faker.internet().botUserAgent(agent)).isNotEmpty();
        }

        //Test faker.internet().userAgentAny() for random user_agent retrieval.
        assertThat(faker.internet().botUserAgentAny()).isNotEmpty();
    }

    @Test
    void testSlugWithNull() {
        assertThat(faker.internet().slug(null, "_")).isNotNull();
    }

    @RepeatedTest(10)
    void testDomainWordCanBeUsedInUrl() {
        String domainWord = faker.internet().domainWord();
        assertDoesNotThrow(() -> new URL("https://" + domainWord + ".com/"));
    }

    @RepeatedTest(10)
    void testDomainNameCanBeUsedInUrl() {
        String domainName = faker.internet().domainName();
        assertDoesNotThrow(() -> new URL("https://" + domainName + "/"));
    }

    @RepeatedTest(10)
    void testDomainNameCanBeUsedInUri() {
        String domainName = faker.internet().domainName();
        assertDoesNotThrow(() -> new URI("https://" + domainName + "/"));
    }

    @Test
    void testWebdomainCanBeUsedInUrl() {
        String webdomain = faker.internet().webdomain();
        assertDoesNotThrow(() -> new URL("https://" + webdomain + "/"));
    }

    @Test
    void testWebdomainCanBeUsedInUri() {
        String webdomain = faker.internet().webdomain();
        assertDoesNotThrow(() -> new URI("https://" + webdomain + "/"));
    }

    @RepeatedTest(10)
    void testHebrewIDNs() {
        // Regression test for bidirectional language handling (PR #1757)
        final BaseFaker f = new BaseFaker(new Locale("he"));
        String domainName = f.internet().domainName();
        assertThat(domainName).isNotEmpty();
        // Should be ASCII/punycode, not raw Hebrew characters
        assertThat(domainName).matches(RFC_1123_DOMAIN);
        // Must be usable in URL
        assertDoesNotThrow(() -> new URL("https://" + domainName + "/"));
    }

    @RepeatedTest(10)
    void testCyrillicIDNs() {
        // Regression test for Cyrillic locale (PR #1757)
        final BaseFaker f = new BaseFaker(new Locale("bg"));
        String domainName = f.internet().domainName();
        assertThat(domainName).isNotEmpty();
        // Should be ASCII/punycode, not raw Cyrillic
        assertThat(domainName).matches(RFC_1123_DOMAIN);
        // Must be usable in URL
        assertDoesNotThrow(() -> new URL("https://" + domainName + "/"));
    }

    @RepeatedTest(10)
    void testCJKIDNs() {
        // Test that CJK characters are properly converted to punycode
        final BaseFaker f = new BaseFaker(new Locale("ja"));
        String domainName = f.internet().domainName();
        assertThat(domainName).isNotEmpty();
        // Should be ASCII (punycode or latin chars), no raw Unicode
        assertThat(domainName).matches(RFC_1123_DOMAIN);
        // Must be usable in URL
        assertDoesNotThrow(() -> new URL("https://" + domainName + "/"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ar", "be", "bg", "el-GR", "fa", "he", "hy", "ja", "ka", "mk", "ru", "th", "uk"})
    void webdomainCanBeDecoded(String locale) {
        final BaseFaker f = new BaseFaker(Locale.forLanguageTag(locale));
        for (int i = 0; i < 20; i++) {
            String webdomain = f.internet().webdomain();
            // IDN.toUnicode returns a label unchanged when it is not valid Punycode
            assertThat(IDN.toUnicode(webdomain)).as(webdomain).doesNotContain("xn--");
        }
    }
}
