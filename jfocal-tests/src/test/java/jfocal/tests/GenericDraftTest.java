package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import jfocal.Binding;
import jfocal.Updater;
import jfocal.sample.counted.Counts;
import jfocal.sample.counted.Leaf;
import jfocal.sample.counted.Leaf_;
import jfocal.sample.counted.Tagged;
import jfocal.sample.counted.Tagged_;
import jfocal.sample.generic.Holder;
import jfocal.sample.generic.Holder_;
import jfocal.sample.generic.Pair;
import jfocal.sample.generic.Pair_;
import jfocal.sample.people.Address;
import jfocal.sample.people.Address_;
import jfocal.sample.people.City;
import jfocal.sample.generic.Box;
import jfocal.sample.generic.Result;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Drafts for generic records, including chains that pass through a type parameter. */
@NullMarked
class GenericDraftTest {
  static final Tagged<Leaf> TAGGED = new Tagged<>("t", new Leaf("v", 1), new Leaf("l", 2));

  @BeforeEach
  void reset() {
    Counts.reset();
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static <S> Binding<S>[] array(List<Binding<S>> bindings) {
    return bindings.toArray(new Binding[0]);
  }

  @Test
  void genericRecordBuildsOnce() {
    Tagged<Leaf> updated =
        Tagged_.update(TAGGED)
            .with(
                Tagged_.tag("x"),
                Tagged_.<Leaf>leaf().size().of(3),
                Tagged_.<Leaf>leaf().value().modified(String::toUpperCase));
    Map<String, Integer> counts = Counts.get();
    assertThat(counts).isEqualTo(Map.of("Tagged", 1, "Leaf", 1));
    assertThat(updated).isEqualTo(new Tagged<>("x", new Leaf("v", 1), new Leaf("L", 3)));
  }

  @Test
  void chainsPassThroughTheTypeParameterViaFocus() {
    Tagged<Leaf> updated =
        Tagged_.update(TAGGED)
            .with(
                Leaf_.focus(Tagged_.<Leaf>value()).value().of("w"),
                Leaf_.focus(Tagged_.<Leaf>value()).size().modified(s -> s + 10),
                Tagged_.tag("y"));
    Map<String, Integer> counts = Counts.get();
    assertThat(counts).isEqualTo(Map.of("Tagged", 1, "Leaf", 1));
    assertThat(updated).isEqualTo(new Tagged<>("y", new Leaf("w", 11), new Leaf("l", 2)));
  }

  @Test
  void genericRecordInsideAPlainOne() {
    Holder h =
        new Holder(new Pair<>("k", new Address("s", null, new City("c", "x"))), new Result.Err<>("e"), new Box<>(null, "b"));
    Holder updated =
        Holder_.update(h)
            .with(
                Holder_.pair().first().of("k2"),
                Address_.focus(Holder_.pair().second()).city().name().of("C"),
                Address_.focus(Holder_.pair().second()).street().of("S"));
    assertThat(updated.pair()).isEqualTo(new Pair<>("k2", new Address("S", null, new City("C", "x"))));
  }

  @Test
  void matchesOneByOne() {
    List<List<Binding<Tagged<Leaf>>>> cases =
        List.of(
            List.of(
                Leaf_.focus(Tagged_.<Leaf>value()).value().of("a"),
                Tagged_.value(new Leaf("b", 0)),
                Leaf_.focus(Tagged_.<Leaf>value()).size().of(5)),
            List.of(
                Tagged_.<Leaf>leaf().size().modified(s -> s * 3),
                Tagged_.<Leaf>leaf().modified(l -> new Leaf(l.value() + l.size(), 0)),
                Tagged_.tag("z")));
    for (List<Binding<Tagged<Leaf>>> bindings : cases) {
      assertThat(Tagged_.update(TAGGED).with(array(bindings)))
          .isEqualTo(Updater.of(TAGGED).with(array(bindings)));
    }
  }

  @Test
  void pairUpdate() {
    Pair<String, Integer> p = new Pair<>("a", 1);
    assertThat(Pair_.update(p).with(Pair_.first("b"), Pair_.<String, Integer>second().modified(i -> i + 1)))
        .isEqualTo(new Pair<>("b", 2));
  }
}
