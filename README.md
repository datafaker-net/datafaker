
# Datafaker

[![Maven Status](https://img.shields.io/maven-central/v/net.datafaker/datafaker?label=Maven%20Status)](http://mvnrepository.com/artifact/net.datafaker/datafaker)
[![License](http://img.shields.io/:license-apache-brightgreen.svg)](http://www.apache.org/licenses/LICENSE-2.0.html)
[![codecov](https://codecov.io/gh/datafaker-net/datafaker/branch/main/graph/badge.svg?token=FJ6EXMUTFD)](https://codecov.io/gh/datafaker-net/datafaker)

This library is a modern fork of [java-faker](https://github.com/DiUS/java-faker) with up to date libraries and several newly added Fake Generators.

Datafaker 2.x and 3.x require Java 17 or later.

*If Java 17 is not an option for you, you can choose to use Datafaker 1.x. Datafaker 1.x is built on Java 8, but this version is no longer maintained. We recommend upgrading to Datafaker 2.x or later.*

This library generates fake data, similar to other fake data generators, such as:

* Ruby's [faker](https://github.com/stympy/faker) gem
* Perl's [Data::Faker](https://metacpan.org/pod/Data::Faker) library
* Python [faker](https://faker.readthedocs.io/en/master/) package
* PHP [faker](https://fakerphp.github.io/) library
* Javascript [Faker.js](https://github.com/faker-js/faker) library

It's useful when you're developing a new project and need some pretty data for showcase.

## Usage

In the pom.xml, add the following fragment to the `dependencies` section:

```xml
<dependency>
    <groupId>net.datafaker</groupId>
    <artifactId>datafaker</artifactId>
    <version>3.0.0</version>
</dependency>
```

For Gradle users, add the following to your build.gradle file.

```groovy
dependencies {
    implementation 'net.datafaker:datafaker:3.0.0'
}

```

You can also use the snapshot version (`3.1.0-SNAPSHOT`), which automatically gets published
after every push to the main branch of this repository. Binary repository URL for snapshots download is
`https://central.sonatype.com/repository/maven-snapshots/`.

See the [3.0 upgrade guide](docs/documentation/upgrade-3.0.md) for API changes and new providers.

### Get started

In your Java code:

```java
Faker faker = new Faker();

String name = faker.name().fullName(); // Miss Samanta Schmidt
String firstName = faker.name().firstName(); // Emory
String lastName = faker.name().lastName(); // Barton

String streetAddress = faker.address().streetAddress(); // 60018 Sawayn Brooks Suite 449
```

Or in your Kotlin code:

```kotlin
val faker = Faker()

val name = faker.name().fullName() // Miss Samanta Schmidt
val firstName = faker.name().firstName() // Emory
val lastName = faker.name().lastName() // Barton

val streetAddress = faker.address().streetAddress() // 60018 Sawayn Brooks Suite 449
```

JShell
```
# from project root folder
jshell --class-path $(ls -d target/*.jar | tr '\n' ':')
```

or JShell w/[JBang](https://www.jbang.dev/)
```
# can be run anywhere, no project root/download needed.
jbang -i net.datafaker:datafaker:3.0.0
```

```
|  Welcome to JShell -- Version 17.0.4
|  For an introduction type: /help intro

jshell> import net.datafaker.Faker;

jshell> var faker = new Faker();
faker ==> net.datafaker.Faker@c4437c4

jshell> faker.address().city();
$3 ==> "Brittneymouth"

jshell> faker.name().fullName();
$5 ==> "Vernie Schmidt"
```

### Expressions

```java
Faker faker = new Faker();
faker.expression("#{letterify 'test????test'}"); // testqwastest
faker.expression("#{numerify '#test#'}"); // 3test5
faker.expression("#{templatify 'test','t','q','@'}"); // @esq
faker.expression("#{examplify 'test'}"); // ghjk
faker.expression("#{regexify '[a-z]{4,10}'}"); // wbevoa
faker.expression("#{options.option '23','2','5','$','%','*'}"); // *
faker.expression("#{timeAndDate.birthday 'uuuu-MM-dd'}"); // 1961-11-23
faker.expression("#{csv '1','name_column','#{Name.first_name}','last_name_column','#{Name.last_name}'}");
// "name_column";"last_name_column"
// "Sabrina";"Kihn"
faker.expression("#{json 'person','#{json ''first_name'',''#{Name.first_name}'',''last_name'',''#{Name.last_name}''}','address','#{json ''country'',''#{Address.country}'',''city'',''#{Address.city}''}'}");
// {"person": {"first_name": "Barbie", "last_name": "Durgan"}, "address": {"country": "Albania", "city": "East Catarinahaven"}}
```
also more examples at https://www.datafaker.net/documentation/expressions/

### Collections
```java
Faker faker = new Faker();
List<String> names = faker.collection(
                              () -> faker.name().firstName(),
                              () -> faker.name().lastName())
                         .len(3, 5)
                         .generate();
System.out.println(names);
// [Skiles, O'Connell, Lorenzo, West]
```
more examples about that at https://www.datafaker.net/documentation/sequences/

### Streams
```java
Faker faker = new Faker();
// generate an infinite stream
Stream<String> names = faker.stream(
                              () -> faker.name().firstName(),
                              () -> faker.name().lastName())
                         .generate();
```

### Formats

#### Schema
There are 2 ways of data generation in specific formats
1. Generate it from scratch
2. There is already a sequence of objects and we could extract from them some values and return it in specific format

For both cases we need a `Schema` which could describe fields and a way of data generation.
In case of generation from scratch `Suppliers` are enough, in case of transformation `Functions` are required
#### CSV

```java
// transformer could be the same for both
CsvTransformer<Name> transformer =
        CsvTransformer.<Name>builder().header(true).separator(",").build();
// Schema for from scratch
Schema<Name, String> fromScratch =
    Schema.of(field("firstName", () -> faker.name().firstName()),
        field("lastname", () -> faker.name().lastName()));
System.out.println(transformer.generate(fromScratch, 2));
// POSSIBLE OUTPUT
// "firstName","lastname"
// "Kimberely","Considine"
// "Mariela","Krajcik"
// ----------------------
// Schema for transformations
Schema<Name, String> schemaForTransformations =
    Schema.of(field("firstName", Name::firstName),
        field("lastname", Name::lastName));
// Here we pass a collection of Name objects and extract first and last names from each element
System.out.println(
    transformer.generate(
        faker.collection(faker::name).maxLen(2).generate(), schemaForTransformations));
// POSSIBLE OUTPUT
// "firstName","lastname"
// "Kimberely","Considine"
// "Mariela","Krajcik"
```

#### JShell

```
# from project root folder
jshell --class-path $(ls -d target/*.jar | tr '\n' ':')
|  Welcome to JShell -- Version 17.0.4
|  For an introduction type: /help intro

jshell> import net.datafaker.Faker;

jshell> import net.datafaker.providers.base.Name;

jshell> import net.datafaker.transformations.Schema;

jshell> import net.datafaker.transformations.CsvTransformer;

jshell> import static net.datafaker.transformations.Field.field;

jshell> var faker = new Faker();
faker ==> net.datafaker.Faker@c4437c4

jshell> Schema fromScratch =
   ...>     Schema.of(field("firstName", () -> faker.name().firstName()),
   ...>         field("lastname", () -> faker.name().lastName()));
fromScratch ==> net.datafaker.transformations.Schema@306a30c7

jshell> CsvTransformer<Name> transformer =
   ...>     CsvTransformer.<Name>builder().header(true).separator(",").build();
transformer ==> net.datafaker.transformations.CsvTransformer@506c589e

jshell> System.out.println(transformer.generate(fromScratch, 2));
"firstName","lastname"
"Darcel","Schuppe"
"Noelle","Smitham"
```

#### JSON

```java
Schema<Object, ?> schema = Schema.of(
    field("firstName", () -> faker.name().firstName()),
    field("lastName", () -> faker.name().lastName())
    );

JsonTransformer<Object> transformer = JsonTransformer.builder().build();
String json = transformer.generate(schema, 2);
// [{"firstName": "Oleta", "lastName": "Toy"},
// {"firstName": "Gerard", "lastName": "Windler"}]
```
More complex examples and other formats like YAML, SQL and TOML can be found at https://www.datafaker.net/documentation/schemas/

### Unique Values

```java
Faker faker = new Faker();

// The values returned in the following lines will never be the same.
String firstUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // "Flute"
String secondUniqueInstrument = faker.unique().fetchFromYaml("music.instruments"); // "Clarinet"
```
More examples can be found in https://www.datafaker.net/documentation/unique-values

### Custom provider

Add your own custom provider in your app following steps from https://www.datafaker.net/documentation/custom-providers/

Documentation
-----
[Getting started](https://www.datafaker.net/documentation/getting-started/).


Contributions
-------------
See [CONTRIBUTING.md](https://github.com/datafaker-net/datafaker/blob/main/CONTRIBUTING.md)

If this is your first time contributing then you may find it helpful to read [FIRST_TIME_CONTRIBUTOR.md](https://github.com/datafaker-net/datafaker/blob/main/FIRST_TIME_CONTRIBUTOR.md)

Providers
-----
The list below is not complete and shows only a part of available providers. To view the full list of providers, please follow the link: [Full list of providers](https://www.datafaker.net/documentation/providers/).


* Address
* Ancient
* Animal
* App
* Apple
* Appliance
* Aqua Teen Hunger Force
* Artist
* Australia
* Avatar
* Aviation
* AWS
* Azure
* Babylon 5
* Back To The Future
* Barcode
* Baseball
* Basketball
* Battlefield 1
* Beer
* Big Bang Theory
* Blood Type
* Boardgame
* Bojack Horseman
* Book
* Bool
* Bossa Nova
* Brand
* Breaking Bad
* Brooklyn Nine-Nine
* Buffy
* Business
* CNPJ ([Brazilian National Registry of Legal Entities](https://en.wikipedia.org/wiki/CNPJ))
* CPF ([Brazilian individual taxpayer registry identification](https://en.wikipedia.org/wiki/CPF_number))
* Camera
* Cat
* Cheese
* Chuck Norris
* Clash of Clans
* Code
* Coin
* Color
* Commerce
* Community
* Company
* Compass
* Computer
* Control
* Country
* Credit Card Type
* Cricket
* Crypto
* Currency
* Database
* Date and Time
* DC Comics
* Demographic
* Departed
* Dessert
* Device
* Disease
* Doctor Who
* Dog
* Domain
* Doraemon
* Dota 2
* Dragon Ball
* Driving License
* Dumb and Dumber
* Dune
* Durations
* Educator
* Elden Ring
* Elder Scrolls
* Electrical Components
* Emoji
* England Football
* Esports
* Fallout
* Family Guy
* Famous Last Words
* File
* Final Space
* Finance
* Fingerprint
* Food
* Formula 1 (:racing_car:)
* Friends
* Fullmetal Alchemist: Brotherhood
* Funny Name
* Futurama
* Game Of Thrones
* Garment Size
* Gender
* Ghostbusters
* Grateful Dead
* Gravity Falls
* Greek Philosopher
* Hacker
* Harry Potter
* Hashing
* Hearthstone
* Heroes of the Storm
* Hey Arnold
* Hipster
* Hitchhiker's Guide To The Galaxy
* Hobbit
* Hobby
* Horse
* House
* How I Met Your Mother
* IdNumber
* Industry Segments
* Internet
* Job
* Joke
* K-pop (Korean popular music)
* Kaamelott
* Language Code
* League Of Legends
* Lebowski
* Locality
* Lord Of The Rings
* Lorem
* Marketing
* Marvel Snap
* Mass Effect
* Matz
* MBTI
* Measurement
* Medical
* Military
* Minecraft
* Money
* Money Heist
* Mood
* Mountaineering
* Mountains
* Movie
* Music
* Name
* Naruto
* Nation
* Nato Phonetic Alphabet
* Nigeria
* Number
* One Piece
* Options
* Oscar Movie
* Overwatch
* Passport
* Password
* Phone Number
* Photography
* Planet
* Pokemon
* Princess Bride
* Programming Language
* Red Dead Redemption 2
* Relationship Terms
* Resident Evil
* Restaurant
* Rick and Morty
* Robin
* Rock Band
* RuPaul's Drag Race
* Science
* Seinfeld
* Severance
* Shakespeare
* Silicon Valley
* Simpsons
* Sip
* Size
* Slack Emoji
* Soul Knight
* Space
* Star Craft
* Star Trek
* Star Wars
* Stock
* Studio Ghibli
* Subscription
* Super Mario
* Superhero
* Tea
* Team
* The Expanse
* The IT Crowd
* The Kingkiller Chronicle
* The Matrix
* The Room
* The Thick Of It
* The Venture Bros
* Time
* Tormenta
* Touhou
* Tron
* Twin Peaks
* Twitter
* University
* Vehicle
* Verb
* Volleyball
* Weather
* Witcher
* Yoda
* Zelda

Usage with Locales
-----

```java
Faker faker = new Faker(Locale.of("lang", "COUNTRY"));
```

For example:

```java
String californiaZipCode = new Faker(Locale.of("en", "US")).address().zipCodeByState("CA");
String albanianIdNumber = new Faker(Locale.of("sq", "AL")).idNumber().valid();
String moldovanPhone = new Faker(Locale.of("ru", "MD")).phoneNumber().cellPhone();
```

Note that most of the data depends on language,
but some data depends purely on country (personal ID and phone numbers).
In the example above,
* "en", "sq", "ru" are language codes (English, Albanian and Russian), and
* "US", "AL", "MD" are country codes (USA, Albania and Moldova)

<details>
<summary>Supported Locales</summary>

-----
* ar (Arabic)
* be_BY (Belarusian)
* bg_BG (Bulgarian)
* ca_CA (Canada)
* ca-CAT
* cs_CZ (Czech republic)
* da-DK (language: Danish, country: Denmark)
* de (German)
* de-AT (language: German, country: Austria)
* de_CH (language: German, country: Switzerland)
* el-GR (Greek)
* en
* en-AU (Australia)
* en-au-ocker
* en-BORK
* en-CA
* en-GB (Great Britain)
* en-IE (Republic Of Ireland)
* en-IN (India)
* en-MS
* en-NEP
* en-NG
* en-NZ
* en-PAK
* en-SG
* en-UG
* en-US
* en-ZA
* en-PH
* es-AR (language: Spanish, country: Argentina)
* es_ES (language: Spanish, country: Spain)
* es-MX (language: Spanish, country: Mexico)
* es-PY (language: Spanish, country: Paraguay)
* es-US (language: Spanish, country: United States)
* et_EE (Estonian)
* fa (Persian)
* fi-FI (language: Finnish, country: Finland)
* fr_FR (language: French, country: France)
* fr_CH (language: French, country: Switzerland)
* ge_GE (Georgia)
* he_IL (language: Hebrew, country: Israel)
* hr_HR (Croatian)
* hu_HU (Hungarian)
* hy_AM (Armenian)
* id_ID (Indonesia)
* it (Italian)
* ja_JP (language: Japanese, country: Japan)
* ka_GE (language: Georgian, country: Georgia)
* ko_KR (language: Korean, country: South Korea)
* lv_LV (language: Latvian, country: Latvia)
* mk_MK (North Macedonia)
* nb_NO (language: Norwegian, country: Norway)
* nl_NL (language: Dutch, country: Netherlands)
* nl_BE (language: Dutch, country: Belgium)
* pl (language: Polish, country: Poland)
* pt (language: Portuguese)
* pt_BR (language: Portuguese, country: Brazil)
* ro_MD (language: Romanian a.k.a. Moldavian, country: Moldova)
* ru_RU (Russian)
* sk_SK (Slovak)
* sq_AL (Albanian)
* sv (Swedish)
* sv-SE (language: Swedish, country: Sweden)
* ta (Tamil)
* tr (Turkish)
* th_TH (language: Thai, country: Thailand)
* uk_UA (language: Ukrainian, country: Ukraine)
* uz (Uzbek)
* vi_VN (language: Vietnamese, country: Vietnam)
* zh_CN (language: Chinese, country: China)
* zh-TW (language: Chinese, country: Taiwan)
</details>

### Java 17 and 18

`Locale.of` was added in Java 19. On Java 17 and 18, use the `Locale` constructor (deprecated since Java 19):

```java
Faker french = new Faker(new Locale("fr", "FR")); // fr_FR
Faker swedishChef = new Faker(new Locale("en", "BORK")); // en-BORK
```

`Locale.forLanguageTag("fr-FR")` works too, but not with an underscore (`fr_FR`),
and not for `ca-CAT`, `en-BORK`, `en-NEP` and `en-PAK`.

RELATED PROJECTS
----------------

* **CLI generator:** [datafaker-gen](https://github.com/datafaker-net/datafaker-gen)
* **Native image demo:** [datafaker-native-demo](https://github.com/datafaker-net/datafaker-native-demo)

NATIVE IMAGE
------------

Datafaker 3.0 ships generated GraalVM Native Image metadata for its built-in providers. The Maven build generates reflection
metadata for provider methods and registers the resources in the runtime classpath. New providers and resources are
picked up during packaging. Use `faker.addPath()` or `faker.addUrl()` to load custom locale data in a native image.
Applications using custom providers or reflectively transforming their own classes may need to supply metadata for
those classes.

CI builds a native executable from the packaged Datafaker JAR and runs it on GraalVM for JDK 21 and 25.
To run the check locally, set `JAVA_HOME` to a GraalVM installation with `native-image`.

```sh
./scripts/test-native-image.sh
```

For additional metadata discovered by the GraalVM tracing agent, run `./scripts/update-native-image-metadata.sh`
with GraalVM for JDK 25 and `jq`. The script filters test entries and validates the result before updating the
checked-in metadata.

See the [Native Image guide](docs/documentation/native-image.md) for application setup and custom providers.

LICENSE
-------
Copyright (c) 2026 Datafaker.net See the LICENSE file for license rights and limitations.
