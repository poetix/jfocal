package jfocal.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import jfocal.Affine;
import jfocal.Lens;
import jfocal.Prism;
import jfocal.Traversal;
import jfocal.sample.people.Address;
import jfocal.sample.people.Address_;
import jfocal.sample.people.City;
import jfocal.sample.people.City_;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import jfocal.sample.shapes.Circle;
import jfocal.sample.shapes.Drawing;
import jfocal.sample.shapes.Drawing_;
import jfocal.sample.shapes.Polygon;
import jfocal.sample.shapes.Rect;
import jfocal.sample.shapes.Shape;
import jfocal.sample.shapes.Shape_;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** The optic laws, for generated optics over random values. */
@NullMarked
class OpticLawProperties {

  /** An optic, a source, and two foci to set: one law check. */
  record Case<S, A extends @Nullable Object, O>(String name, O optic, S source, A a, A b) {
    @Override
    public String toString() {
      return name + " on " + source + " with " + a + ", " + b;
    }
  }

  private static <S, A extends @Nullable Object, O> Arbitrary<Case<S, A, O>> cases(
      String name, O optic, Arbitrary<S> sources, Arbitrary<A> values) {
    return Combinators.combine(sources, values, values).as((s, a, b) -> new Case<>(name, optic, s, a, b));
  }

  // ------------------------------------------------------------------ lenses

  @Provide
  @SuppressWarnings("unchecked")
  Arbitrary<Case<Object, Object, Lens<Object, Object>>> lenses() {
    List<Arbitrary<? extends Case<?, ?, ?>>> all =
        List.of(
            cases("Person.name", Person_.name(), Gen.people(), Gen.strings()),
            cases("Person.nickname", Person_.nickname(), Gen.people(), Gen.nullableStrings()),
            cases("Person.age", Person_.age(), Gen.people(), Gen.ints()),
            cases("Person.address", Person_.address(), Gen.people(), Gen.addresses()),
            cases("Person.billing", Person_.billing(), Gen.people(), Gen.nullableAddresses()),
            cases("Person.previous", Person_.previous(), Gen.people(), Gen.addressLists()),
            cases("Person.address.city", Person_.address().city(), Gen.people(), Gen.cities()),
            cases("Person.address.city.name", Person_.address().city().name(), Gen.people(), Gen.strings()),
            cases("Person.address.postcode", Person_.address().postcode(), Gen.people(), Gen.nullableStrings()),
            cases(
                "explicit then",
                Person_.address().then(Address_.city()).then(City_.country()),
                Gen.people(),
                Gen.strings()),
            cases("Company.ceo.address.street", Company_.ceo().address().street(), Gen.companies(), Gen.strings()),
            cases("Shape.colour", Shape_.colour(), Gen.shapes(), Gen.strings()),
            cases("Drawing.main.colour", Drawing_.main().colour(), Gen.drawings(), Gen.strings()));
    return Arbitraries.oneOf((List<Arbitrary<Case<Object, Object, Lens<Object, Object>>>>) (List<?>) all);
  }

  @Property
  <S, A extends @Nullable Object> void getSet(@ForAll("lenses") Case<S, A, Lens<S, A>> c) {
    Lens<S, A> l = c.optic();
    assertThat(l.set(c.source(), l.get(c.source()))).isEqualTo(c.source());
  }

  @Property
  <S, A extends @Nullable Object> void setGet(@ForAll("lenses") Case<S, A, Lens<S, A>> c) {
    Lens<S, A> l = c.optic();
    assertThat(l.get(l.set(c.source(), c.a()))).isEqualTo(c.a());
  }

  @Property
  <S, A extends @Nullable Object> void setSet(@ForAll("lenses") Case<S, A, Lens<S, A>> c) {
    Lens<S, A> l = c.optic();
    assertThat(l.set(l.set(c.source(), c.a()), c.b())).isEqualTo(l.set(c.source(), c.b()));
  }

  @Property
  <S, A extends @Nullable Object> void lensModifyIsGetThenSet(@ForAll("lenses") Case<S, A, Lens<S, A>> c) {
    Lens<S, A> l = c.optic();
    A b = c.b();
    assertThat(l.modify(c.source(), _ -> b)).isEqualTo(l.set(c.source(), b));
  }

  // ------------------------------------------------------------------ affines

  /** Affine optics whose focus is non-null, so "absent" and "find is empty" coincide. */
  @Provide
  @SuppressWarnings("unchecked")
  Arbitrary<Case<Object, Object, Affine<Object, Object>>> affines() {
    List<Arbitrary<? extends Case<?, ?, ?>>> all =
        List.of(
            cases("billing.nonNull.street", Person_.billing().nonNull().street(), Gen.people(), Gen.strings()),
            cases("billing.nonNull.city", Person_.billing().nonNull().city(), Gen.people(), Gen.cities()),
            cases(
                "billing.nonNull.postcode.nonNull",
                Person_.billing().nonNull().postcode().nonNull(),
                Gen.people(),
                Gen.strings()),
            cases("previous.at(1).street", Person_.previous().at(1).street(), Gen.people(), Gen.strings()),
            cases("sites.at(a).city", Company_.sites().at("a").city(), Gen.companies(), Gen.cities()),
            cases("circle.radius", Shape_.circle().radius(), Gen.shapes(), Gen.ints().map(Integer::doubleValue)),
            cases("polygon.rect.width", Shape_.polygon().rect().width(), Gen.shapes(), Gen.ints().map(Integer::doubleValue)),
            cases("background.nonNull.colour", Drawing_.background().nonNull().colour(), Gen.drawings(), Gen.strings()),
            cases("main.square.side", Drawing_.main().square().side(), Gen.drawings(), Gen.ints().map(Integer::doubleValue)));
    return Arbitraries.oneOf((List<Arbitrary<Case<Object, Object, Affine<Object, Object>>>>) (List<?>) all);
  }

  @Property
  <S, A> void affineFindSet(@ForAll("affines") Case<S, A, Affine<S, A>> c) {
    Affine<S, A> o = c.optic();
    Optional<A> found = o.find(c.source());
    found.ifPresent(a -> assertThat(o.set(c.source(), a)).isEqualTo(c.source()));
  }

  @Property
  <S, A> void affineSetFind(@ForAll("affines") Case<S, A, Affine<S, A>> c) {
    Affine<S, A> o = c.optic();
    if (o.matches(c.source())) {
      assertThat(o.find(o.set(c.source(), c.a()))).contains(c.a());
    } else {
      assertThat(o.set(c.source(), c.a())).isEqualTo(c.source());
      assertThat(o.modify(c.source(), _ -> c.a())).isEqualTo(c.source());
    }
  }

  @Property
  <S, A> void affineSetSet(@ForAll("affines") Case<S, A, Affine<S, A>> c) {
    Affine<S, A> o = c.optic();
    assertThat(o.set(o.set(c.source(), c.a()), c.b())).isEqualTo(o.set(c.source(), c.b()));
  }

  // ------------------------------------------------------------------ prisms

  @Property
  void prismBuildMatch(@ForAll("circles") Circle circle) {
    Prism<Shape, Circle> p = Shape_.circle();
    assertThat(p.match(p.build(circle))).contains(circle);
    Prism<Shape, Rect> rect = Shape_.polygon().rect();
    Rect r = new Rect(circle.colour(), circle.radius(), 1);
    assertThat(rect.match(rect.build(r))).contains(r);
  }

  @Property
  void prismMatchBuild(@ForAll("shapes") Shape s) {
    for (Prism<Shape, ? extends Shape> p :
        List.<Prism<Shape, ? extends Shape>>of(
            Shape_.circle(), Shape_.square(), Shape_.polygon(), Shape_.polygon().triangle(), Shape_.polygon().rect())) {
      checkMatchBuild(p, s);
    }
  }

  private static <A extends Shape> void checkMatchBuild(Prism<Shape, A> p, Shape s) {
    p.match(s).ifPresent(a -> assertThat(p.build(a)).isEqualTo(s));
  }

  @Property
  void polygonPrismsAgreeWithInstanceof(@ForAll("shapes") Shape s) {
    assertThat(Shape_.polygon().matches(s)).isEqualTo(s instanceof Polygon);
  }

  @Provide
  Arbitrary<Circle> circles() {
    return Combinators.combine(Gen.strings(), Gen.ints()).as((c, r) -> new Circle(c, r));
  }

  @Provide
  Arbitrary<Shape> shapes() {
    return Gen.shapes();
  }

  // ------------------------------------------------------------------ traversals

  record TraversalCase<S, A>(String name, Traversal<S, A> optic, S source, UnaryOperator<A> f, UnaryOperator<A> g) {
    @Override
    public String toString() {
      return name + " on " + source;
    }
  }

  private static <S> Arbitrary<TraversalCase<S, String>> stringTraversal(
      String name, Traversal<S, String> t, Arbitrary<S> sources) {
    return sources.map(s -> new TraversalCase<>(name, t, s, x -> x + "!", String::toUpperCase));
  }

  @Provide
  @SuppressWarnings("unchecked")
  Arbitrary<TraversalCase<Object, Object>> traversals() {
    List<Arbitrary<? extends TraversalCase<?, ?>>> all =
        List.of(
            stringTraversal("staff.each.name", Company_.staff().each().name(), Gen.companies()),
            stringTraversal("staff.each.previous.each.city.name",
                Company_.staff().each().previous().each().city().name(), Gen.companies()),
            stringTraversal("staff.each.nickname.nonNull", Company_.staff().each().nickname().nonNull(), Gen.companies()),
            stringTraversal("desks.each.nonNull.name", Company_.desks().each().nonNull().name(), Gen.companies()),
            stringTraversal("sites.each.street", Company_.sites().each().street(), Gen.companies()),
            stringTraversal("layers.each.colour", Drawing_.layers().each().colour(), Gen.drawings()),
            stringTraversal("layers.each.circle.colour", Drawing_.layers().each().circle().colour(), Gen.drawings()),
            stringTraversal("previous.each.postcode.nonNull",
                Person_.previous().each().postcode().nonNull(), Gen.people().map(p -> p)).map(c -> c));
    return Arbitraries.oneOf((List<Arbitrary<TraversalCase<Object, Object>>>) (List<?>) all);
  }

  /** Stronger than the law: an identity modify copies nothing and returns the source itself. */
  @Property
  <S, A> void traversalIdentity(@ForAll("traversals") TraversalCase<S, A> c) {
    assertThat(c.optic().modify(c.source(), a -> a)).isSameAs(c.source());
  }

  @Property
  <S, A extends @Nullable Object> void lensIdentityModifyCopiesNothing(@ForAll("lenses") Case<S, A, Lens<S, A>> c) {
    assertThat(c.optic().modify(c.source(), a -> a)).isSameAs(c.source());
  }

  @Property
  <S, A> void affineIdentityModifyCopiesNothing(@ForAll("affines") Case<S, A, Affine<S, A>> c) {
    assertThat(c.optic().modify(c.source(), a -> a)).isSameAs(c.source());
  }

  @Property
  <S, A> void traversalComposition(@ForAll("traversals") TraversalCase<S, A> c) {
    Traversal<S, A> t = c.optic();
    S twice = t.modify(t.modify(c.source(), c.f()), c.g());
    S once = t.modify(c.source(), a -> c.g().apply(c.f().apply(a)));
    assertThat(twice).isEqualTo(once);
  }

  @Property
  <S, A> void traversalModifyMapsToList(@ForAll("traversals") TraversalCase<S, A> c) {
    Traversal<S, A> t = c.optic();
    List<A> mapped = t.toList(c.source()).stream().map(c.f()).toList();
    assertThat(t.toList(t.modify(c.source(), c.f()))).isEqualTo(mapped);
  }

  // ------------------------------------------------------------------ rooted vs plain

  @Property
  void rootedOpticsAgreeWithPlainComposition(
      @ForAll("people") Person p, @ForAll("strs") String v) {
    Lens<Person, Address> plainAddress = Lens.from(Person::address, (q, a) -> Person_.address().set(q, a));
    Lens<Address, City> plainCity = Lens.from(Address::city, (a, c) -> Address_.city().set(a, c));
    Lens<City, String> plainName = Lens.from(City::name, (c, n) -> City_.name().set(c, n));
    Lens<Person, String> plain = plainAddress.then(plainCity).then(plainName);
    Lens<Person, String> rooted = Person_.address().city().name();
    assertThat(rooted.get(p)).isEqualTo(plain.get(p));
    assertThat(rooted.set(p, v)).isEqualTo(plain.set(p, v));
    assertThat(rooted.modify(p, s -> s + v)).isEqualTo(plain.modify(p, s -> s + v));
  }

  @Provide
  Arbitrary<Person> people() {
    return Gen.people();
  }

  @Provide
  Arbitrary<String> strs() {
    return Gen.strings();
  }
}
