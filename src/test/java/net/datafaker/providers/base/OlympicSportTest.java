package net.datafaker.providers.base;

import static org.assertj.core.api.Assertions.assertThat;

import net.datafaker.Faker;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Collection;
import java.util.Locale;

class OlympicSportTest extends BaseFakerTest {

    @Override
    protected Collection<TestSpec> providerListTest() {
        OlympicSport olympicSport = faker.olympicSport();
        return List.of(TestSpec.of(olympicSport::summerOlympics, "olympic_sport.summer_olympics"),
                TestSpec.of(olympicSport::winterOlympics, "olympic_sport.winter_olympics"),
                TestSpec.of(olympicSport::summerParalympics, "olympic_sport.summer_paralympics"),
                TestSpec.of(olympicSport::winterParalympics, "olympic_sport.winter_paralympics"),
                TestSpec.of(olympicSport::ancientOlympics, "olympic_sport.ancient_olympics"),
                TestSpec.of(olympicSport::unusual, "olympic_sport.unusual"));
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 乒乓球, 花样游泳",
        "zh-TW, 桌球, 水上芭蕾"
    })
    void chineseOlympicSports(String locale, String tableTennis, String artisticSwimming) {
        Faker chineseFaker = new Faker(Locale.forLanguageTag(locale));
        OlympicSport olympicSport = chineseFaker.olympicSport();
        String han = "[\\p{IsHan}/]+";
        testProviderList(TestSpec.of(olympicSport::summerOlympics, "olympic_sport.summer_olympics", han), chineseFaker);
        testProviderList(TestSpec.of(olympicSport::winterOlympics, "olympic_sport.winter_olympics", han), chineseFaker);
        testProviderList(TestSpec.of(olympicSport::summerParalympics, "olympic_sport.summer_paralympics", han), chineseFaker);
        testProviderList(TestSpec.of(olympicSport::winterParalympics, "olympic_sport.winter_paralympics", han), chineseFaker);
        testProviderList(TestSpec.of(olympicSport::ancientOlympics, "olympic_sport.ancient_olympics", han), chineseFaker);
        testProviderList(TestSpec.of(olympicSport::unusual, "olympic_sport.unusual", han), chineseFaker);
        assertThat(getBaseList(chineseFaker, "olympic_sport.summer_olympics")).contains(tableTennis, artisticSwimming);
    }

}
