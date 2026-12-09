package jfocal;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Generates a companion class of optics for a record or sealed type.
 *
 * <p>For {@code record Person(String name, Address address)} the processor generates
 * {@code Person_} with one static method per component:
 *
 * <pre>{@code
 * Lens<Person, String> name = Person_.name();
 * Lens<Person, String> postcode = Person_.address().postcode();   // Address is also @Focus
 * }</pre>
 *
 * <p>For a sealed interface or class the companion has one prism per permitted subtype, and one
 * lens per component that every record in the hierarchy shares (same name and type). Permitted
 * subtypes get companions of their own without needing the annotation.
 *
 * <p>A nested type {@code Outer.Inner} gets the companion {@code Outer_Inner_}.
 *
 * <p>Nullness follows JSpecify: a component whose type is annotated
 * {@link org.jspecify.annotations.Nullable @Nullable} is reached through a nullable path, whose
 * {@code nonNull()} method continues navigation as an {@link Affine}.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Focus {}
