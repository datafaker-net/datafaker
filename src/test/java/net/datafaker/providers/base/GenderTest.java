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
        "zh-CN, 未知的性别, 未说明的性别",
        "zh-TW, 未知的性別, 未說明的性別"
    })
    void chineseGenderTypes(String locale, String unknown, String unstated) {
        BaseFaker chineseFaker = new BaseFaker(Locale.forLanguageTag(locale));
        Gender gender = chineseFaker.gender();
        for (int i = 0; i < 50; i++) {
            assertThat(gender.types()).isIn(unknown, "男性", "女性", unstated);
            assertThat(gender.binaryTypes()).isIn("男性", "女性");
            assertThat(gender.shortBinaryTypes()).isIn("男", "女");
        }
    }

}
