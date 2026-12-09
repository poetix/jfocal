package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jfocal.Affine;
import jfocal.Lens;
import jfocal.Prism;
import jfocal.Traversal;
import jfocal.sample.generic.Box;
import jfocal.sample.generic.Holder;
import jfocal.sample.generic.Holder_;
import jfocal.sample.generic.Pair;
import jfocal.sample.generic.Pair_;
import jfocal.sample.generic.Result;
import jfocal.sample.generic.Result_;
import jfocal.sample.legacy.Legacy;
import jfocal.sample.legacy.Legacy_;
import jfocal.sample.people.Address;
import jfocal.sample.people.Address_;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Counted;
import jfocal.sample.people.Counted_;
import jfocal.sample.people.Outer;
import jfocal.sample.people.Outer_Inner_;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import jfocal.sample.shapes.Circle;
import jfocal.sample.shapes.Drawing;
import jfocal.sample.shapes.Drawing_;
import jfocal.sample.shapes.Rect;
import jfocal.sample.shapes.Shape;
import jfocal.sample.shapes.Shape_;
import jfocal.sample.shapes.Square;
import jfocal.sample.shapes.Tree;
import jfocal.sample.shapes.Tree_;
import jfocal.sample.shapes.Triangle;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

@NullMarked
class GeneratedOpticsTest {
  static final City LONDON = new City("London", "UK");
  static final City PARIS = new City("Paris", "FR");
  static final Address HOME = new Address("1 High St", "N1 1AA", LONDON);
  static final Address WORK = new Address("2 Rue", null, PARIS);
  static final Person ALICE = new Person("Alice", null, 30, HOME, null, List.of(WORK, HOME));

  @Test
  void componentLenses() {
    Lens<Person, String> name = Person_.name();
    assertThat(name.get(ALICE)).isEqualTo("Alice");
    assertThat(name.set(ALICE, "Al").name()).isEqualTo("Al");
    assertThat(Person_.age().modify(ALICE, a -> a + 1).age()).isEqualTo(31);
  }

  @Test
  void deepPathsAreLenses() {
    Lens<Person, String> cityName = Person_.address().city().name();
    assertThat(cityName.get(ALICE)).isEqualTo("London");
    Person moved = cityName.set(ALICE, "Leeds");
    assertThat(moved.address().city()).isEqualTo(new City("Leeds", "UK"));
    assertThat(moved.previous()).isEqualTo(ALICE.previous());
  }

  @Test
  void pathEqualsExplicitComposition() {
    Lens<Person, String> viaThen = Person_.address().then(Address_.city()).then(jfocal.sample.people.City_.name());
    assertThat(viaThen.get(ALICE)).isEqualTo(Person_.address().city().name().get(ALICE));
  }

  @Test
  void nullableComponents() {
    assertThat(Person_.nickname().get(ALICE)).isNull();
    assertThat(Person_.nickname().set(ALICE, "Ali").nickname()).isEqualTo("Ali");

    Affine<Person, String> billingStreet = Person_.billing().nonNull().street();
    assertThat(billingStreet.find(ALICE)).isEmpty();
    assertThat(billingStreet.set(ALICE, "x")).isEqualTo(ALICE);

    Person billed = Person_.billing().set(ALICE, WORK);
    assertThat(billingStreet.find(billed)).contains("2 Rue");
    assertThat(billingStreet.modify(billed, String::toUpperCase).billing()).isEqualTo(new Address("2 RUE", null, PARIS));
  }

  @Test
  void nullableInsideNullable() {
    Affine<Person, String> postcode = Person_.billing().nonNull().postcode().nonNull();
    Person billed = Person_.billing().set(ALICE, HOME);
    assertThat(postcode.find(billed)).contains("N1 1AA");
    assertThat(postcode.find(Person_.billing().set(ALICE, WORK))).isEmpty();
  }

  @Test
  void lists() {
    Traversal<Person, String> previousCities = Person_.previous().each().city().name();
    assertThat(previousCities.toList(ALICE)).containsExactly("Paris", "London");
    Person upper = previousCities.modify(ALICE, String::toUpperCase);
    assertThat(upper.previous().get(0).city().name()).isEqualTo("PARIS");

    Affine<Person, String> firstStreet = Person_.previous().at(0).street();
    assertThat(firstStreet.find(ALICE)).contains("2 Rue");
    assertThat(Person_.previous().at(5).street().find(ALICE)).isEmpty();
  }

  @Test
  void collectionsOfFocusedTypes() {
    Person bob = new Person("Bob", "B", 40, WORK, HOME, List.of());
    Company acme =
        new Company("Acme", ALICE, List.of(ALICE, bob), Map.of("hq", HOME), Set.of("x"), Arrays.asList(bob, null));

    assertThat(Company_.staff().each().name().toList(acme)).containsExactly("Alice", "Bob");
    assertThat(Company_.ceo().address().city().country().get(acme)).isEqualTo("UK");
    assertThat(Company_.sites().at("hq").street().find(acme)).contains("1 High St");
    assertThat(Company_.sites().each().city().name().toList(acme)).containsExactly("London");
    assertThat(Company_.tags().each().modify(acme, String::toUpperCase).tags()).containsExactly("X");

    // List<@Nullable Person>: each() yields a nullable path; nonNull() skips empty desks.
    assertThat(Company_.desks().each().nonNull().name().toList(acme)).containsExactly("Bob");
    assertThat(Company_.desks().each().toList(acme)).containsExactly(bob, null);

    // Traversal composed with a nullable component stays a traversal.
    assertThat(Company_.staff().each().billing().nonNull().street().toList(acme)).containsExactly("1 High St");
  }

  @Test
  void sealedPrisms() {
    Prism<Shape, Circle> circle = Shape_.circle();
    Shape c = new Circle("red", 1);
    Shape s = new Square("blue", 2);
    assertThat(circle.match(c)).contains(new Circle("red", 1));
    assertThat(circle.match(s)).isEmpty();
    assertThat(circle.build(new Circle("x", 3))).isEqualTo(new Circle("x", 3));

    // prism then lens is affine
    Affine<Shape, Double> radius = Shape_.circle().radius();
    assertThat(radius.modify(c, r -> r * 10)).isEqualTo(new Circle("red", 10));
    assertThat(radius.modify(s, r -> r * 10)).isEqualTo(s);

    // prism then prism is a prism
    Prism<Shape, Rect> rect = Shape_.polygon().rect();
    assertThat(rect.match(new Rect("g", 1, 2))).isPresent();
    assertThat(rect.match(new Triangle("g", 1, 1, 1))).isEmpty();
  }

  @Test
  void sharedComponentIsALensAcrossTheHierarchy() {
    Lens<Shape, String> colour = Shape_.colour();
    assertThat(colour.get(new Triangle("teal", 1, 1, 1))).isEqualTo("teal");
    assertThat(colour.set(new Rect("a", 1, 2), "b")).isEqualTo(new Rect("b", 1, 2));
    assertThat(colour.set(new Circle("a", 1), "b")).isEqualTo(new Circle("b", 1));
  }

  @Test
  void sealedComponentsOfRecords() {
    Drawing d = new Drawing("t", new Circle("red", 1), List.of(new Square("a", 1), new Circle("b", 2)), null);
    assertThat(Drawing_.layers().each().circle().radius().toList(d)).containsExactly(2.0);
    assertThat(Drawing_.layers().each().colour().toList(d)).containsExactly("a", "b");
    assertThat(Drawing_.main().circle().colour().find(d)).contains("red");
    assertThat(Drawing_.background().nonNull().colour().find(d)).isEmpty();
  }

  @Test
  void recursiveTypes() {
    Tree t = new Tree.Node(new Tree.Leaf(1), new Tree.Node(new Tree.Leaf(2), new Tree.Leaf(3)));
    Affine<Tree, Integer> rightLeft = Tree_.node().right().node().left().leaf().value();
    assertThat(rightLeft.find(t)).contains(2);
    assertThat(rightLeft.set(t, 20))
        .isEqualTo(new Tree.Node(new Tree.Leaf(1), new Tree.Node(new Tree.Leaf(20), new Tree.Leaf(3))));
  }

  @Test
  void generics() {
    Pair<String, Integer> p = new Pair<>("a", 1);
    assertThat(Pair_.<String, Integer>second().set(p, 2)).isEqualTo(new Pair<>("a", 2));

    Holder h = new Holder(new Pair<>("k", HOME), new Result.Ok<>(WORK), new Box<>(null, "l"));
    // Components typed by a type variable are plain optics; focus() resumes navigation.
    assertThat(Address_.focus(Holder_.pair().second()).city().name().get(h)).isEqualTo("London");
    assertThat(Address_.focus(Holder_.result().ok().value()).city().name().find(h)).contains("Paris");
    assertThat(Holder_.result().err().message().find(h)).isEmpty();
    @Nullable String boxed = Holder_.box().value().get(h);
    assertThat(boxed).isNull();

    Result<String> err = new Result.Err<>("boom");
    assertThat(Result_.<String>err().message().find(err)).contains("boom");
  }

  @Test
  void nestedAndPackagePrivateTypes() {
    Outer.Inner inner = new Outer.Inner("v", LONDON);
    assertThat(Outer_Inner_.city().name().get(inner)).isEqualTo("London");
  }

  @Test
  void unmarkedComponentsAreAssumedNullable() {
    Legacy l = new Legacy(null, "id", null, 1);
    assertThat(Legacy_.name().get(l)).isNull();
    assertThat(Legacy_.address().nonNull().city().name().find(l)).isEmpty();
    assertThat(Legacy_.id().get(l)).isEqualTo("id");
  }

  @Test
  void updateWithBindings() {
    Person updated =
        Person_.update(ALICE).with(Person_.address(WORK), Person_.age(42), Person_.nickname("Ali"));
    assertThat(updated).isEqualTo(new Person("Alice", "Ali", 42, WORK, null, ALICE.previous()));
  }

  @Test
  void updateMixesComponentAndDeepBindingsInOrder() {
    Person updated =
        Person_.update(ALICE)
            .with(
                Person_.address(WORK),
                Person_.address().city().name().of("Lyon"),
                Person_.previous().each().street().of("?"),
                Person_.age(1));
    assertThat(updated.address()).isEqualTo(new Address("2 Rue", null, new City("Lyon", "FR")));
    assertThat(updated.age()).isEqualTo(1);
    assertThat(updated.previous()).extracting(Address::street).containsExactly("?", "?");
  }

  @Test
  void componentBindingsShareOneConstructorCall() {
    Counted start = new Counted("a", 1, LONDON);
    Counted.CONSTRUCTED.set(0);
    Counted updated = Counted_.update(start).with(Counted_.a("b"), Counted_.b(2), Counted_.c(PARIS));
    assertThat(updated).isEqualTo(new Counted("b", 2, PARIS));
    assertThat(Counted.CONSTRUCTED.get()).isEqualTo(2); // one for update, one for the expected value

    // Deep bindings start at a component too, so they also write to the draft.
    Counted.CONSTRUCTED.set(0);
    Counted deep =
        Counted_.update(start)
            .with(
                Counted_.a("b"),
                Counted_.c().name().of("x"),
                Counted_.c().country().modified(String::toLowerCase),
                Counted_.b(2));
    assertThat(Counted.CONSTRUCTED.get()).isEqualTo(1);
    assertThat(deep).isEqualTo(new Counted("b", 2, new City("x", "uk")));
  }

  @Test
  void bindingsThatDoNotStartAtAComponentSeeABuiltRecord() {
    Counted start = new Counted("a", 1, LONDON);
    Lens<Counted, Counted> whole = Lens.identity();
    Counted.CONSTRUCTED.set(0);
    Counted updated =
        Counted_.update(start)
            .with(
                Counted_.a("b"),
                whole.modified(c -> new Counted(c.a() + "!", c.b(), c.c())), // sees a = "b"
                Counted_.b(2));
    // one build before the foreign binding, one inside it, one at the end
    assertThat(Counted.CONSTRUCTED.get()).isEqualTo(3);
    assertThat(updated).isEqualTo(new Counted("b!", 2, LONDON));
  }

  @Test
  void rootedOpticsKeepTheirRootThroughEveryStep() {
    Person p =
        Person_.update(ALICE)
            .with(
                Person_.billing(HOME),
                Person_.billing().nonNull().postcode().nonNull().modified(String::toLowerCase),
                Person_.previous().each().city().name().modified(String::toUpperCase),
                Person_.previous().at(0).street().of("first"),
                Person_.address().then(Address_.city()).then(jfocal.sample.people.City_.country()).of("GB"));
    assertThat(p.billing()).isEqualTo(new Address("1 High St", "n1 1aa", LONDON));
    assertThat(p.previous())
        .containsExactly(new Address("first", null, new City("PARIS", "FR")), new Address("1 High St", "N1 1AA", new City("LONDON", "UK")));
    assertThat(p.address().city().country()).isEqualTo("GB");

    // The rooted optics behave like the plain composition.
    Lens<Person, String> plain =
        Lens.<Person, Address>from(Person::address, (q, a) -> Person_.address().set(q, a))
            .then(Address_.city()).then(jfocal.sample.people.City_.name());
    Lens<Person, String> rooted = Person_.address().city().name();
    assertThat(rooted.get(ALICE)).isEqualTo(plain.get(ALICE));
    assertThat(rooted.set(ALICE, "Leeds")).isEqualTo(plain.set(ALICE, "Leeds"));
    assertThat(rooted.set(ALICE, rooted.get(ALICE))).isEqualTo(ALICE);
  }

  @Test
  void bindingsFromPathsOverComponentLensesStillBatch() {
    Counted start = new Counted("a", 1, LONDON);
    Counted.CONSTRUCTED.set(0);
    // Counted_.c() is a City_.Lens path; of() delegates to the underlying component lens.
    Counted_.update(start).with(Counted_.c().of(PARIS), Counted_.a("z"));
    assertThat(Counted.CONSTRUCTED.get()).isEqualTo(1);
  }

  @Test
  void modifiedComponentBindingsJoinTheRun() {
    Counted start = new Counted("a", 1, LONDON);
    Counted.CONSTRUCTED.set(0);
    Counted updated =
        Counted_.update(start)
            .with(
                Counted_.b(10),
                Counted_.b().modified(b -> b + 1), // sees the 10 written earlier in the run
                Counted_.a().modified(String::toUpperCase),
                Counted_.c().modified(c -> PARIS)); // via a path over the component lens
    assertThat(Counted.CONSTRUCTED.get()).isEqualTo(1);
    assertThat(updated).isEqualTo(new Counted("A", 11, PARIS));
  }

  @Test
  void sharedComponentBindings() {
    Shape s = Shape_.update(new Circle("red", 1)).with(Shape_.colour("blue"));
    assertThat(s).isEqualTo(new Circle("blue", 1));
  }
}
