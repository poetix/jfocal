package jfocal.properties;

import java.util.List;
import jfocal.sample.counted.Leaf;
import jfocal.sample.counted.Mid;
import jfocal.sample.counted.Root;
import jfocal.sample.counted.Tagged;
import jfocal.sample.people.Address;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Person;
import jfocal.sample.shapes.Circle;
import jfocal.sample.shapes.Drawing;
import jfocal.sample.shapes.Rect;
import jfocal.sample.shapes.Shape;
import jfocal.sample.shapes.Square;
import jfocal.sample.shapes.Triangle;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Generators for the sample domain. Small alphabets, so equal values turn up often. */
@NullMarked
final class Gen {
  private Gen() {}

  static Arbitrary<String> strings() {
    return Arbitraries.strings().withChars("abAB").ofMaxLength(3);
  }

  static Arbitrary<@Nullable String> nullableStrings() {
    return strings().injectNull(0.3);
  }

  static Arbitrary<Integer> ints() {
    return Arbitraries.integers().between(-3, 3);
  }

  static Arbitrary<City> cities() {
    return Combinators.combine(strings(), strings()).as(City::new);
  }

  static Arbitrary<Address> addresses() {
    return Combinators.combine(strings(), nullableStrings(), cities()).as(Address::new);
  }

  static Arbitrary<@Nullable Address> nullableAddresses() {
    return addresses().injectNull(0.4);
  }

  static Arbitrary<List<Address>> addressLists() {
    return addresses().list().ofMaxSize(3);
  }

  static Arbitrary<Person> people() {
    return Combinators.combine(
            strings(), nullableStrings(), ints(), addresses(), nullableAddresses(), addressLists())
        .as(Person::new);
  }

  static Arbitrary<Company> companies() {
    return Combinators.combine(
            strings(),
            people(),
            people().list().ofMaxSize(3),
            Arbitraries.maps(strings(), addresses()).ofMaxSize(2),
            strings().set().ofMaxSize(3),
            people().injectNull(0.5).list().ofMaxSize(3))
        .as(Company::new);
  }

  static Arbitrary<Shape> shapes() {
    return Arbitraries.oneOf(
        Combinators.combine(strings(), ints()).as((c, r) -> new Circle(c, r)),
        Combinators.combine(strings(), ints()).as((c, s) -> new Square(c, s)),
        Combinators.combine(strings(), ints()).as((c, a) -> new Triangle(c, a, a, a)),
        Combinators.combine(strings(), ints(), ints()).as((c, w, h) -> new Rect(c, w, h)));
  }

  static Arbitrary<Drawing> drawings() {
    return Combinators.combine(strings(), shapes(), shapes().list().ofMaxSize(4), shapes().injectNull(0.5))
        .as(Drawing::new);
  }

  static Arbitrary<Leaf> leaves() {
    return Combinators.combine(strings(), ints()).as(Leaf::new);
  }

  static Arbitrary<Mid> mids() {
    return Combinators.combine(strings(), leaves(), leaves().injectNull(0.5)).as(Mid::new);
  }

  static Arbitrary<Root> roots() {
    return Combinators.combine(strings(), mids(), ints()).as(Root::new);
  }

  static Arbitrary<Tagged<Leaf>> taggedLeaves() {
    return Combinators.combine(strings(), leaves(), leaves()).as(Tagged::new);
  }
}
