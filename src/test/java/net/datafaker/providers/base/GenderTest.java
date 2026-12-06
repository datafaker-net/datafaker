package net.datafaker.providers.base;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Collection;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class GenderTest extends BaseFakerTest {

    @Override
    protected Collection<TestSpec> providerListTest() {
        Gender gender = faker.gender();
        return List.of(TestSpec.of(gender::types, "gender.types", "(\\w+ ?){1,2}"),
            TestSpec.of(gender::binaryTypes, "gender.binary_types"),
            TestSpec.of(gender::shortBinaryTypes, "gender.short_binary_types", "[fm]"));
    }

    @ParameterizedTest
    @CsvSource({
        "zh-CN, 非二元性别",
        "zh-TW, 非二元性別"
    })
    void chineseGenderTypes(String locale, String nonBinary) {
        BaseFaker chineseFaker = new BaseFaker(Locale.forLanguageTag(locale));
        Gender gender = chineseFaker.gender();
        for (int i = 0; i < 50; i++) {
            assertThat(gender.types()).isIn("男性", "女性", nonBinary);
            assertThat(gender.binaryTypes()).isIn("男性", "女性");
            assertThat(gender.shortBinaryTypes()).isIn("男", "女");
        }
    }

}
