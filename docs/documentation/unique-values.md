# Unique values

## Values from YAML files

Unique values can be retrieved from the YAML files by key, if the key references a list of values.
If the list contains expressions such as `#{Name.first_name}`, they are evaluated.

=== "Java"

    ```java
    Faker faker = new Faker();

    // The values returned in the following lines will never be the same.
    String firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // "Flute"
    String secondUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // "Clarinet"
    ```

=== "Kotlin"

    ```kotlin
    val faker = Faker()

    // The values returned in the following lines will never be the same.
    val firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Flute"
    val secondUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Clarinet"
    ```

=== "Groovy"

    ```groovy
    def faker = new Faker()

    // The values returned in the following lines will never be the same.
    def firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Flute"
    def secondUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Clarinet"
    ```

> **Note**: Unique values are based on key and locale, so it's possible to get the same value if the locale is manually changed or if two different keys contain the same value.

If all possible values have been returned, an exception will be thrown.

=== "Java"

    ```java
    Faker faker = new Faker();
    String firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // "Ukulele"
    ...
    String nthUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // throws NoSuchElementException
    ```

=== "Kotlin"

    ```kotlin
    val faker = Faker()
    val firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Ukulele"
    ...
    val nthUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // throws NoSuchElementException
    ```

=== "Groovy"

    ```groovy
    def faker = new Faker()
    def firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // "Ukulele"
    ...
    def nthUniqueInstrument = faker.unique().fetchFromYaml("music.instruments") // throws NoSuchElementException
    ```

Call `faker.unique().reset()` to start again with all values, for example before each test.
This affects everyone using the same faker, so tests running in parallel need their own one.

If YAML with new values for the key is added after the first call, the remaining values of the old list are returned first.
Lists with expressions use the new values right away.

Any non-string values will be converted.

=== "Java"

    ```java
    Faker faker = new Faker();
    String successCode = faker.unique().fetchFromYaml("sip.response.codes.success"); // "200"
    ```

=== "Kotlin"

    ```kotlin
    val faker = Faker()
    val successCode = faker.unique().fetchFromYaml("sip.response.codes.success") // "200"
    ```

=== "Groovy"

    ```groovy
    def faker = new Faker()
    def successCode = faker.unique().fetchFromYaml("sip.response.codes.success") // "200"
    ```

## Values from any generator

Any generator can be wrapped into a supplier that never returns the same value twice.
Values are compared with `equals()`, so it does not work for arrays and classes without their own `equals()`.
Do not change returned objects, otherwise an equal one can be returned again.

=== "Java"

    ```java
    Faker faker = new Faker();
    Supplier<String> emails = faker.unique().of(() -> faker.internet().emailAddress());

    // The values returned in the following lines will never be the same.
    String firstUniqueEmail = emails.get();
    String secondUniqueEmail = emails.get();
    ```

=== "Kotlin"

    ```kotlin
    val faker = Faker()
    val emails = faker.unique().of { faker.internet().emailAddress() }

    // The values returned in the following lines will never be the same.
    val firstUniqueEmail = emails.get()
    val secondUniqueEmail = emails.get()
    ```

=== "Groovy"

    ```groovy
    def faker = new Faker()
    def emails = faker.unique().of { faker.internet().emailAddress() }

    // The values returned in the following lines will never be the same.
    def firstUniqueEmail = emails.get()
    def secondUniqueEmail = emails.get()
    ```

> **Note**: Keep the supplier and reuse it: each call to `of` starts over, so two suppliers can return the same value.

Values that already exist, for example in a database, can be excluded: `faker.unique().of(generator, existingEmails)`.

If no new value can be found, a `NoSuchElementException` will be thrown. By default, this takes at least 10,000 tries.
For generators with few values, the number of tries can be limited, for example to 100: `faker.unique().of(generator, 100)`.
Both can be combined: `faker.unique().of(generator, existingEmails, 100)`.
