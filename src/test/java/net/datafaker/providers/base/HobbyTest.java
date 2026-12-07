package net.datafaker.providers.base;

import net.datafaker.Faker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Collection;
import java.util.Set;

class HobbyTest extends BaseFakerTest {

    @Override
    protected Collection<TestSpec> providerListTest() {
        Hobby hobby = faker.hobby();
        return List.of(TestSpec.of(hobby::activity, "hobby.activity"));
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 观鸟, 腰旗橄榄球",
        "zh-TW, 賞鳥, 奪旗美式足球"
    })
    void chineseHobby(String locale, String birdWatching, String flagFootball) {
        Set<String> activities = sampleActivities(Locale.forLanguageTag(locale));
        Set<String> english = sampleActivities(Locale.ENGLISH);
        assertThat(activities)
            .allMatch(activity -> activity.matches(".*\\p{IsHan}.*|Cosplay|Poi"))
            .contains(birdWatching, flagFootball)
            .hasSameSizeAs(english);
    }

    private static Set<String> sampleActivities(Locale locale) {
        Hobby hobby = new Faker(locale, new Random(42)).hobby();
        Set<String> activities = new HashSet<>();
        for (int i = 0; i < 5000; i++) {
            activities.add(hobby.activity());
        }
        return activities;
    }
}
