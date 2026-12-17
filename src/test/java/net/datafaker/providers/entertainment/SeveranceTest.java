package net.datafaker.providers.entertainment;

import java.util.Collection;
import java.util.List;

class SeveranceTest extends EntertainmentFakerTest {

    private final Severance severance = getFaker().severance();

    @Override
    protected Collection<TestSpec> providerListTest() {
        return List.of(
            TestSpec.of(severance::character, "severance.characters"),
            TestSpec.of(severance::quote, "severance.quotes"),
            TestSpec.of(severance::word, "severance.words")
        );
    }
}
