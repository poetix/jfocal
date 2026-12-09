package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jfocal.Lens;
import jfocal.Traversal;
import jfocal.sample.graph.Node;
import jfocal.sample.graph.Node_;
import jfocal.sample.people.Address;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Shared children, mutable maps and cycles. jfocal treats records as values: it copies what it
 * changes, keeps what it doesn't, and never mutates a source. These tests pin down what that means
 * when the values are not as tidy as records usually are.
 */
@NullMarked
class TortureTest {

  private static <V> V at(Map<String, V> map, String key) {
    return java.util.Objects.requireNonNull(map.get(key), key);
  }

  // ------------------------------------------------------------------ shared children

  static final City SHARED = new City("London", "UK");
  static final Person SHARING =
      new Person(
          "Alice", null, 30, new Address("1 High St", null, SHARED), null,
          List.of(new Address("2 Low Rd", null, SHARED), new Address("3 Mid Ln", null, SHARED)));

  @Test
  void updatingOneReferenceLeavesTheOthersAlone() {
    Person updated = Person_.address().city().name().set(SHARING, "Leeds");
    assertThat(updated.address().city().name()).isEqualTo("Leeds");
    for (Address previous : updated.previous()) {
      assertThat(previous.city()).isSameAs(SHARED);
    }
    assertThat(SHARED.name()).isEqualTo("London");
  }

  @Test
  void aTraversalVisitsASharedChildOncePerReference() {
    List<City> seen = new ArrayList<>();
    Traversal<Person, City> cities = Person_.previous().each().city();
    cities.forEach(SHARING, seen::add);
    assertThat(seen).hasSize(2).allSatisfy(c -> assertThat(c).isSameAs(SHARED));

    int[] calls = {0};
    Person renamed =
        cities.modify(
            SHARING,
            c -> {
              calls[0]++;
              return new City(c.name() + calls[0], c.country());
            });
    assertThat(calls[0]).isEqualTo(2); // once per reference, not once per object
    assertThat(renamed.previous()).extracting(a -> a.city().name()).containsExactly("London1", "London2");
  }

  @Test
  void updatesThroughDifferentPathsToTheSameChildCopyItSeparately() {
    Person updated =
        Person_.update(SHARING)
            .with(
                Person_.address().city().name().of("Leeds"),
                Person_.previous().at(0).city().name().of("Leeds"));
    // equal values, but no longer the same object: aliasing is not preserved for changed values
    assertThat(updated.address().city()).isEqualTo(updated.previous().get(0).city());
    assertThat(updated.address().city()).isNotSameAs(updated.previous().get(0).city());
    // the untouched reference is still shared with the original
    assertThat(updated.previous().get(1).city()).isSameAs(SHARED);
  }

  @Test
  void untouchedComponentsAreTheSameObjects() {
    Person updated = Person_.update(SHARING).with(Person_.age(31), Person_.address().street().of("x"));
    assertThat(updated.previous()).isSameAs(SHARING.previous());
    assertThat(updated.address().city()).isSameAs(SHARED);
  }

  // ------------------------------------------------------------------ mutable maps

  private static Company companyWith(Map<String, Address> sites) {
    Person ceo = new Person("Ceo", null, 50, new Address("a", null, SHARED), null, List.of());
    return new Company("Acme", ceo, List.of(), sites, java.util.Set.of(), List.of());
  }

  @Test
  void optingIntoAMutableMapNeverMutatesIt() {
    Map<String, Address> sites = new HashMap<>();
    sites.put("hq", new Address("1 High St", null, SHARED));
    Company c = companyWith(sites);

    Company moved = Company_.sites().at("hq").street().set(c, "9 New St");
    Company added = Company_.sites().at("branch").street().set(c, "x"); // absent key: no change
    Company all = Company_.sites().each().city().name().set(c, "Paris");

    assertThat(sites).containsOnlyKeys("hq");
    assertThat(sites.get("hq").street()).isEqualTo("1 High St");
    assertThat(at(moved.sites(), "hq").street()).isEqualTo("9 New St");
    assertThat(added).isSameAs(c);
    assertThat(at(all.sites(), "hq").city().name()).isEqualTo("Paris");

    // results are unmodifiable copies, detached from the original map
    assertThatThrownBy(() -> moved.sites().put("x", sites.get("hq")))
        .isInstanceOf(UnsupportedOperationException.class);
    sites.put("late", new Address("late", null, SHARED));
    assertThat(moved.sites()).doesNotContainKey("late");
  }

  @Test
  void butUnchangedComponentsStillShareTheMutableMap() {
    Map<String, Address> sites = new HashMap<>();
    Company c = companyWith(sites);
    Company renamed = Company_.update(c).with(Company_.name("Acme Ltd"));
    // jfocal copies only what it changes: the new record holds the same mutable map
    assertThat(renamed.sites()).isSameAs(sites);
    sites.put("late", new Address("late", null, SHARED));
    assertThat(renamed.sites()).containsKey("late");
  }

  @Test
  void aFunctionThatMutatesTheSourceFailsFast() {
    Map<String, Address> sites = new HashMap<>();
    sites.put("a", new Address("a", null, SHARED));
    sites.put("b", new Address("b", null, SHARED));
    Company c = companyWith(sites);
    assertThatThrownBy(
            () ->
                Company_.sites().each().street().modify(
                    c,
                    s -> {
                      sites.put("c" + s, new Address(s, null, SHARED));
                      return s;
                    }))
        .isInstanceOf(java.util.ConcurrentModificationException.class);
  }

  // ------------------------------------------------------------------ cycles

  /** A node that is its own child, through a mutable map. */
  private static Node selfLoop() {
    Map<String, Node> children = new HashMap<>();
    Node node = new Node("loop", children);
    children.put("self", node);
    return node;
  }

  @Test
  void opticsTerminateOnCyclicGraphs() {
    Node n = selfLoop();
    assertThat(Node_.children().at("self").name().find(n)).contains("loop");
    assertThat(Node_.children().each().children().each().name().toList(n)).containsExactly("loop");

    Node renamed = Node_.children().at("self").name().set(n, "child");
    // the copy is a new node whose child is a copy of the old node, which still loops to itself
    assertThat(renamed).isNotSameAs(n);
    Node child = at(renamed.children(), "self");
    assertThat(child.name()).isEqualTo("child");
    assertThat(child.children()).isSameAs(n.children());
    assertThat(at(child.children(), "self")).isSameAs(n);
    // the original cycle is intact
    assertThat(at(n.children(), "self")).isSameAs(n);
    assertThat(n.name()).isEqualTo("loop");
  }

  @Test
  void deepUpdatesOnACycleUnrollItToTheDepthTheyReach() {
    Node n = selfLoop();
    Lens<Node, Node> self = Lens.identity();
    Node updated =
        Node_.update(n)
            .with(
                Node_.children().at("self").children().at("self").name().of("depth 2"),
                Node_.name("depth 0"),
                self.modified(x -> x));
    assertThat(updated.name()).isEqualTo("depth 0");
    Node depth1 = at(updated.children(), "self");
    Node depth2 = at(depth1.children(), "self");
    assertThat(depth1.name()).isEqualTo("loop");
    assertThat(depth2.name()).isEqualTo("depth 2");
    assertThat(at(depth2.children(), "self")).isSameAs(n); // below that, the old cycle
  }

  @Test
  void usingOpticsToCloseACycleWorksButMakesValueEqualityUnsafe() {
    Map<String, Node> children = new LinkedHashMap<>();
    // a lens sets the mutable map in; putting the result into that map closes the cycle
    Node root = Node_.children().set(new Node("root", Map.of()), children);
    children.put("back", root);
    assertThat(at(root.children(), "back")).isSameAs(root);

    // jfocal's own operations on it terminate ...
    Node renamed = Node_.children().each().name().modify(root, String::toUpperCase);
    assertThat(at(renamed.children(), "back").name()).isEqualTo("ROOT");
    assertThat(renamed.name()).isEqualTo("root");

    // ... but record equality and hashing recurse through the map forever
    assertThatThrownBy(root::hashCode).isInstanceOf(StackOverflowError.class);
  }

  @Test
  void setTraversalsHashTheirElements() {
    // Optics.setEach rebuilds a set, which hashes every element: on a cyclic value that overflows.
    Node n = selfLoop();
    Traversal<java.util.Set<Node>, Node> each = jfocal.Optics.setEach();
    assertThatThrownBy(() -> each.modify(java.util.Set.of(new Node("x", Map.of())), x -> n))
        .isInstanceOf(StackOverflowError.class);
  }
}
