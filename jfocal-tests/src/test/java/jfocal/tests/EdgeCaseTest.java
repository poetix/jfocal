package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import jfocal.Affine;
import jfocal.Lens;
import jfocal.Optics;
import jfocal.Traversal;
import jfocal.sample.people.Address;
import jfocal.sample.people.Address_;
import jfocal.sample.people.City;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Edge cases found by mutation testing: bounds, no-op updates, and less common compositions. */
@NullMarked
class EdgeCaseTest {

  static final City LONDON = new City("London", "UK");
  static final Address HOME = new Address("1 High St", "N1", LONDON);
  static final Address OLD = new Address("2 Low Rd", null, LONDON);
  static final Person ALICE = new Person("Alice", null, 30, HOME, null, List.of(OLD, HOME));

  // ------------------------------------------------------------------ collections

  @Test
  void listAtOutsideTheListFindsNothing() {
    List<String> list = List.of("a", "b");
    assertThat(Optics.<String>listAt(-1).find(list)).isEmpty();
    assertThat(Optics.<String>listAt(2).find(list)).isEmpty();
    assertThat(Optics.<String>listAt(2).modify(list, s -> s + "!")).isSameAs(list);
    assertThat(Optics.<String>listAt(1).find(list)).contains("b");
  }

  @Test
  void settingAnElementToItselfKeepsTheList() {
    List<String> list = new ArrayList<>(List.of("a", "b"));
    assertThat(Optics.<String>listAt(1).set(list, list.get(1))).isSameAs(list);
    assertThat(Optics.<String>listAt(1).set(list, "c")).containsExactly("a", "c");
  }

  @Test
  void setEachKeepsAnUnchangedSetAndVisitsEveryElement() {
    Set<String> set = new LinkedHashSet<>(List.of("a", "b"));
    Traversal<Set<String>, String> each = Optics.setEach();
    assertThat(each.modify(set, s -> s)).isSameAs(set);
    assertThat(each.modify(set, String::toUpperCase)).containsExactly("A", "B");
    List<String> seen = new ArrayList<>();
    each.forEach(set, seen::add);
    assertThat(seen).containsExactly("a", "b");
  }

  @Test
  void mapAtFindsOnlyPresentKeysAndKeepsAnUnchangedMap() {
    Integer big = 1000; // not a cached Integer, so only the same instance is ==
    Map<String, Integer> map = new LinkedHashMap<>(Map.of("a", big));
    Affine<Map<String, Integer>, Integer> a = Optics.mapAt("a");
    Affine<Map<String, Integer>, Integer> b = Optics.mapAt("b");
    assertThat(b.find(map)).isEmpty();
    assertThat(b.modify(map, v -> v + 1)).isSameAs(map);
    assertThat(a.set(map, big)).isSameAs(map);
    assertThat(a.set(map, 2)).containsExactly(Map.entry("a", 2));
  }

  @Test
  void anAffineModifyThatChangesNothingKeepsTheSource() {
    Affine<List<String>, String> first =
        Affine.from(
            l -> l.isEmpty() ? Optional.empty() : Optional.of(l.getFirst()),
            (l, s) -> {
              List<String> out = new ArrayList<>(l);
              out.set(0, s);
              return out;
            });
    List<String> list = List.of("a");
    assertThat(first.modify(list, s -> s)).isSameAs(list);
    assertThat(first.modify(list, s -> s + "!")).containsExactly("a!");
  }

  // ------------------------------------------------------------------ rooted compositions

  @Test
  void anAffinePathVisitsItsFocusIfPresent() {
    Affine<Person, String> postcode = Person_.address().postcode().nonNull();
    List<String> seen = new ArrayList<>();
    postcode.forEach(ALICE, seen::add);
    assertThat(seen).containsExactly("N1");
    seen.clear();
    Person_.billing().nonNull().street().forEach(ALICE, seen::add);
    assertThat(seen).isEmpty();
  }

  @Test
  void narrowingAfterANonComponentStepSkipsNulls() {
    // at(0) is not a record component, so postcode() is composed after it rather than chained
    Affine<Person, String> first = Person_.previous().at(0).postcode().nonNull();
    assertThat(first.find(ALICE)).isEmpty();
    assertThat(first.set(ALICE, "E1")).isSameAs(ALICE);
    Affine<Person, String> second = Person_.previous().at(1).postcode().nonNull();
    assertThat(second.find(ALICE)).contains("N1");
    assertThat(second.set(ALICE, "E1").previous().get(1).postcode()).isEqualTo("E1");
  }

  @Test
  void narrowingATraversalAfterANonComponentStepSkipsNulls() {
    Traversal<Person, String> postcodes = Person_.previous().each().postcode().nonNull();
    assertThat(postcodes.toList(ALICE)).containsExactly("N1");
    Person updated = postcodes.modify(ALICE, String::toLowerCase);
    assertThat(updated.previous().get(0)).isSameAs(OLD);
    assertThat(updated.previous().get(1).postcode()).isEqualTo("n1");
  }

  @Test
  void aComponentUsedAsATraversalExtendsThePath() {
    Traversal<Address, City> city = Address_.city();
    Traversal<Person, City> cities = Person_.address().then(city);
    assertThat(cities.toList(ALICE)).containsExactly(LONDON);
    List<City> seen = new ArrayList<>();
    cities.forEach(ALICE, seen::add);
    assertThat(seen).containsExactly(LONDON);
    Traversal<Person, String> names = cities.then(Traversal.<City, String>from(
        (c, f) -> new City(f.apply(c.name()), c.country()), (c, k) -> k.accept(c.name())));
    assertThat(names.toList(ALICE)).containsExactly("London");
    Traversal<Address, @Nullable String> postcode = Address_.postcode();
    Traversal<Person, String> nonNull = Optics.nonNull(Person_.address().then(postcode));
    assertThat(nonNull.toList(ALICE)).containsExactly("N1");
    assertThat(nonNull.toList(new Person("Bob", null, 1, OLD, null, List.of()))).isEmpty();
  }

  @Test
  void aPathWithAPlainLensStepComposesOnward() {
    Lens<Address, String> upperStreet =
        Lens.from(a -> a.street().toUpperCase(), (a, s) -> new Address(s, a.postcode(), a.city()));
    Lens<Person, String> street = Person_.address().then(upperStreet);
    assertThat(street.get(ALICE)).isEqualTo("1 HIGH ST");

    Affine<String, Character> firstChar =
        Affine.from(
            s -> s.isEmpty() ? Optional.empty() : Optional.of(s.charAt(0)),
            (s, c) -> c + s.substring(1));
    Affine<Person, Character> initial = street.then(firstChar);
    assertThat(initial.find(ALICE)).contains('1');
    assertThat(initial.set(ALICE, '9').address().street()).isEqualTo("9 HIGH ST");

    Traversal<String, Character> chars =
        Traversal.from(
            (s, f) -> {
              StringBuilder b = new StringBuilder();
              s.chars().forEach(c -> b.append(f.apply((char) c)));
              return b.toString();
            },
            (s, k) -> s.chars().forEach(c -> k.accept((char) c)));
    Traversal<Person, Character> all = street.then(chars);
    assertThat(all.toList(ALICE)).hasSize(9).startsWith('1', ' ', 'H');

    Lens<String, Integer> length = Lens.from(String::length, (s, n) -> s.substring(0, n));
    assertThat(street.then(length).get(ALICE)).isEqualTo(9);
  }

  @Test
  void aComponentPathComposesWithAnyOptic() {
    Affine<City, Character> initial =
        Affine.from(
            c -> c.name().isEmpty() ? Optional.empty() : Optional.of(c.name().charAt(0)),
            (c, ch) -> new City(ch + c.name().substring(1), c.country()));
    Affine<Person, Character> fromLens = Person_.address().city().then(initial);
    assertThat(fromLens.find(ALICE)).contains('L');
    assertThat(fromLens.set(ALICE, 'B').address().city().name()).isEqualTo("Bondon");

    Person billed = new Person("Bob", null, 1, HOME, OLD, List.of());
    Affine<Person, Character> fromAffine = Person_.billing().nonNull().city().then(initial);
    assertThat(fromAffine.find(billed)).contains('L');
    assertThat(fromAffine.find(ALICE)).isEmpty();

    Traversal<City, Character> letters =
        Traversal.from(
            (c, f) -> c,
            (c, k) -> c.name().chars().forEach(ch -> k.accept((char) ch)));
    assertThat(Person_.address().city().then(letters).toList(ALICE)).hasSize(6);
    assertThat(Person_.billing().nonNull().city().then(letters).toList(billed)).hasSize(6);
    assertThat(Person_.billing().nonNull().city().then(letters).toList(ALICE)).isEmpty();

    // an affine path with a tail (at) composed with a plain affine
    Affine<Address, Character> streetInitial =
        Affine.from(
            a -> Optional.of(a.street().charAt(0)),
            (a, ch) -> new Address(ch + a.street().substring(1), a.postcode(), a.city()));
    Affine<Person, Character> second = Person_.previous().at(1).then(streetInitial);
    assertThat(second.find(ALICE)).contains('1');
    assertThat(second.set(ALICE, '7').previous().get(1).street()).isEqualTo("7 High St");
    Traversal<Address, Character> streetChars =
        Traversal.from((a, f) -> a, (a, k) -> a.street().chars().forEach(ch -> k.accept((char) ch)));
    assertThat(Person_.previous().at(1).then(streetChars).toList(ALICE)).hasSize(9);
    assertThat(Person_.previous().at(5).then(streetChars).toList(ALICE)).isEmpty();
  }

  @Test
  void narrowingAPathWithAPlainLensStep() {
    Lens<Address, @Nullable String> postcode =
        Lens.from(Address::postcode, (a, p) -> new Address(a.street(), p, a.city()));
    Affine<Person, String> present = Optics.nonNull(Person_.address().then(postcode));
    assertThat(present.find(ALICE)).contains("N1");
    Person moved = new Person("Bob", null, 1, OLD, null, List.of());
    assertThat(present.find(moved)).isEmpty();
    assertThat(present.set(moved, "E1")).isSameAs(moved);
    assertThat(present.set(ALICE, "E1").address().postcode()).isEqualTo("E1");
  }
}
