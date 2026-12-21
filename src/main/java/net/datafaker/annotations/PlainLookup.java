package net.datafaker.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a provider method that does nothing but return a value of its own YAML key.
 * For example, {@code femaleFirstName()} only returns {@code resolve("name.female_first_name")}.
 * <p>
 * Datafaker may then skip calling the method and pick the value from the YAML list itself.
 * For example, {@code name.first_name} is {@code ["#{female_first_name}", "#{male_first_name}"]}:
 * instead of calling {@code femaleFirstName()} or {@code maleFirstName()},
 * a name is picked straight from {@code name.female_first_name} or {@code name.male_first_name}.
 * <p>
 * Do not use it on methods that change the value, e.g. call {@code numerify} on it.
 * It is ignored for subclasses of the class declaring the method.
 *
 * @since 3.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface PlainLookup {
}
