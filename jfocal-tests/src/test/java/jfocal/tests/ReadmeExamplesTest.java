package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jfocal.Affine;
import jfocal.Traversal;
import jfocal.sample.people.Address;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import jfocal.sample.shapes.Circle;
import jfocal.sample.shapes.Drawing;
import jfocal.sample.shapes.Drawing_;
import jfocal.sample.shapes.Square;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/** The examples in README.md, kept compiling and passing. */
@NullMarked
class ReadmeExamplesTest {
  static final City LONDON = new City("London", "UK");
  static final City PARIS = new City("Paris", "FR");
  static final Address HOME = new Address("1 High St", "n1 1aa", LONDON);
  static final Address WORK = new Address("2 Rue", null, PARIS);
  static final Person ALICE = new Person("Alice", null, 30, HOME, null, List.of(WORK));
  static final Person BOB = new Person("Bob", "B", 40, WORK, HOME, List.of(HOME, WORK));
  static final Company ACME =
      new Company("Acme", ALICE, List.of(ALICE, BOB), Map.of("hq", HOME), Set.of(), List.of());

  @Test
  void traversals() {
    // Read every focus.
    List<String> names = Company_.staff().each().name().toList(ACME);
    assertThat(names).containsExactly("Alice", "Bob");
    int totalAge = Company_.staff().each().age().stream(ACME).mapToInt(Integer::intValue).sum();
    assertThat(totalAge).isEqualTo(70);

    // Change every focus.
    Company older = Company_.staff().each().age().modify(ACME, age -> age + 1);
    assertThat(Company_.staff().each().age().toList(older)).containsExactly(31, 41);
    Company relocated = Company_.staff().each().address().city().set(ACME, LONDON);
    assertThat(Company_.staff().each().address().city().name().toList(relocated))
        .containsExactly("London", "London");

    // Go as deep as the data goes; null postcodes are skipped, not touched.
    Company tidy =
        Company_.staff().each().previous().each().postcode().nonNull()
            .modify(ACME, String::toUpperCase);
    assertThat(Company_.staff().each().previous().each().postcode().toList(tidy))
        .containsExactly(null, "N1 1AA", null);

    // Map values.
    List<String> siteCities = Company_.sites().each().city().name().toList(ACME);
    assertThat(siteCities).containsExactly("London");
  }

  @Test
  void traversalsThroughSumTypes() {
    Drawing drawing =
        new Drawing("d", new Square("red", 1), List.of(new Circle("red", 1), new Square("blue", 2)), null);

    // Only the circles are touched.
    Drawing bigger = Drawing_.layers().each().circle().radius().modify(drawing, r -> r * 2);
    assertThat(bigger.layers()).containsExactly(new Circle("red", 2), new Square("blue", 2));

    // A component every case shares reaches all of them.
    Drawing mono = Drawing_.layers().each().colour().set(drawing, "black");
    assertThat(Drawing_.layers().each().colour().toList(mono)).containsExactly("black", "black");
  }

  @Test
  void traversalsComposeWithHandWrittenOnes() {
    Traversal<City, String> bothNames =
        Traversal.from(
            (city, f) -> new City(f.apply(city.name()), f.apply(city.country())),
            (city, action) -> {
              action.accept(city.name());
              action.accept(city.country());
            });

    Company shouting =
        Company_.staff().each().address().city().then(bothNames).modify(ACME, String::toUpperCase);
    assertThat(Company_.staff().each().address().city().toList(shouting))
        .containsExactly(new City("LONDON", "UK"), new City("PARIS", "FR"));
  }

  @Test
  void traversalsWithSideEffectsAndBindings() {
    List<String> seen = new ArrayList<>();
    Company_.staff().each().nickname().nonNull().forEach(ACME, seen::add);
    assertThat(seen).containsExactly("B");

    Company updated =
        Company_.update(ACME)
            .with(
                Company_.name("Acme Ltd"),
                Company_.staff().each().address().city().country().of("GB"));
    assertThat(updated.name()).isEqualTo("Acme Ltd");
    assertThat(Company_.staff().each().address().city().country().toList(updated))
        .containsExactly("GB", "GB");
  }

  @Test
  void modifiedBindings() {
    Address newAddress = new Address("9 New Rd", "e1 6an", LONDON);
    Affine<Person, String> postcode = Person_.address().postcode().nonNull();

    Person updated =
        Person_.update(ALICE)
            .with(
                Person_.address(newAddress),
                Person_.age(42),
                postcode.modified(String::toUpperCase),
                Person_.address().city().name().of("Lyon"));

    assertThat(updated.address()).isEqualTo(new Address("9 New Rd", "E1 6AN", new City("Lyon", "UK")));
    assertThat(updated.age()).isEqualTo(42);

    // With no focus, a modified binding does nothing.
    assertThat(Person_.update(ALICE).with(Person_.billing().nonNull().street().modified(String::trim)))
        .isEqualTo(ALICE);
    // On a traversal it applies to every focus.
    Company older = Company_.update(ACME).with(Company_.staff().each().age().modified(a -> a + 1));
    assertThat(Company_.staff().each().age().toList(older)).containsExactly(31, 41);
  }

  @Test
  void nestedDrafts() {
    Person updated =
        Person_.update(BOB)
            .with(
                Person_.address().city().name().of("Lyon"),
                Person_.address().street().of("1 Rue"),
                Person_.age(42));
    assertThat(updated.address()).isEqualTo(new Address("1 Rue", null, new City("Lyon", "FR")));
    assertThat(updated.age()).isEqualTo(42);
    // components no binding reached are the same objects
    assertThat(updated.billing()).isSameAs(BOB.billing());
    assertThat(updated.previous()).isSameAs(BOB.previous());
  }

  @Test
  void affines() {
    Affine<Person, String> billingStreet = Person_.billing().nonNull().street();

    assertThat(billingStreet.find(BOB)).contains("1 High St");
    assertThat(billingStreet.find(ALICE)).isEmpty();
    assertThat(billingStreet.matches(ALICE)).isFalse();

    // Setting through an absent focus changes nothing; it does not invent an Address.
    assertThat(billingStreet.set(ALICE, "3 Low Rd")).isEqualTo(ALICE);
    // To create the value, set it at the level where it may be null.
    assertThat(Person_.billing().set(ALICE, WORK).billing()).isEqualTo(WORK);

    // Other ways to get an affine optic.
    Affine<Person, String> secondStreet = Person_.previous().at(1).street();
    assertThat(secondStreet.find(BOB)).contains("2 Rue");
    assertThat(secondStreet.find(ALICE)).isEmpty();
    Affine<Company, String> hqStreet = Company_.sites().at("hq").street();
    assertThat(hqStreet.find(ACME)).contains("1 High St");
  }
}
