package net.datafaker.service;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.ref.WeakReference;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class FakeValuesServiceClassUnloadingTest {

    @Test
    void cachesAccessorsOnlyOnClassesThatCannotOutliveDatafaker() {
        assertThat(FakeValuesService.isLoadedBySameOrChildLoader(FakeValuesService.class)).isTrue();
        assertThat(FakeValuesService.isLoadedBySameOrChildLoader(String.class)).isFalse();
    }

    @Test
    void resolvingAMethodOnAJdkObjectDoesNotKeepDatafakerLoaded() throws Exception {
        // #{toString.length} calls Faker.toString() and then String.length(), so String's accessor is resolved.
        WeakReference<ClassLoader> loader = resolveInIsolatedLoader("#{toString.length}");
        replaceRecordToStringCache();

        for (int i = 0; i < 100 && loader.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        assertThat(loader.get()).as("class loader that loaded datafaker").isNull();
    }

    private static WeakReference<ClassLoader> resolveInIsolatedLoader(String expression) throws Exception {
        AtomicReference<Object> result = new AtomicReference<>();
        try (URLClassLoader loader = new URLClassLoader(classPath(), ClassLoader.getPlatformClassLoader())) {
            // A separate thread, so that thread locals set by datafaker go away with it.
            Thread thread = new Thread(() -> {
                try {
                    Class<?> fakerClass = loader.loadClass("net.datafaker.Faker");
                    Object faker = fakerClass.getConstructor().newInstance();
                    result.set(fakerClass.getMethod("expression", String.class).invoke(faker, expression));
                } catch (ReflectiveOperationException e) {
                    result.set(e);
                }
            });
            thread.start();
            thread.join();
            assertThat(result.get()).isInstanceOf(String.class);
            return new WeakReference<>(loader);
        }
    }

    /**
     * JDK 17 keeps the last type that a record's {@code toString()} adapted {@code Objects.toString} to
     * ({@code ObjectMethods.OBJECTS_TOSTRING.asTypeCache}). Tests log at FINE, and datafaker's FINE messages include
     * its records, so that type can name a class from the isolated loader. Converting another record to a string
     * replaces it. JDK 21 and later do not keep it.
     */
    private static void replaceRecordToStringCache() {
        assertThat(new CacheReplacement(new StringBuilder("x")).toString()).contains("x");
    }

    private record CacheReplacement(StringBuilder value) {
    }

    private static URL[] classPath() throws MalformedURLException {
        List<URL> urls = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            urls.add(new File(entry).toURI().toURL());
        }
        return urls.toArray(new URL[0]);
    }
}
