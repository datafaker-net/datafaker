package net.datafaker.providers.base;

import net.datafaker.Faker;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class ChineseCurrencyTest {
    private static final String KEY = "currency.name";
    private final Faker zhCN = new Faker(Locale.forLanguageTag("zh-CN"));
    private final Faker en = new Faker(Locale.ENGLISH);

    @Test
    void chineseCurrencyNamesDoNotFallBackToEnglish() {
        assertThat(list(zhCN)).isNotEmpty().doesNotContainAnyElementsOf(list(en));
    }

    @Test
    void chineseCurrencyNamesAlignWithEnglish() {
        assertThat(list(zhCN)).hasSameSizeAs(list(en));
    }

    @Test
    void chineseCurrencyNamesAreClean() {
        assertThat(list(zhCN))
            .doesNotHaveDuplicates()
            .allSatisfy(name -> assertThat(name)
                .isEqualTo(name.strip())
                .matches(".*\\p{IsHan}.*"));
    }

    @Test
    void chineseCurrencyNamesForCommonCurrencies() {
        assertThat(list(zhCN)).contains("人民币元", "美元", "港币", "朝鲜元", "韩元", "新台币");
    }

    @RepeatedTest(10)
    void expressionResolvesChineseCurrencyName() {
        assertThat(list(zhCN)).contains(zhCN.expression("#{Currency.name}"));
    }

    private static @Nullable List<String> list(Faker faker) {
        return faker.fakeValuesService().fetchObject(KEY, faker.getContext());
    }
}
