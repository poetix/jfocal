package jfocal.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import jfocal.Affine;
import jfocal.Binding;
import jfocal.Lens;
import jfocal.Optics;
import jfocal.Traversal;
import jfocal.Updater;
import jfocal.sample.counted.Counts;
import jfocal.sample.counted.Leaf;
import jfocal.sample.counted.Leaf_;
import jfocal.sample.counted.Mid;
import jfocal.sample.counted.Mid_;
import jfocal.sample.counted.Root;
import jfocal.sample.counted.Root_;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@code update} through nested drafts: one copy of each record it changes, whatever the bindings. */
@NullMarked
class NestedDraftTest {
  static final Root ROOT = new Root("r", new Mid("m", new Leaf("l", 1), null), 0);

  @BeforeEach
  void reset() {
    Counts.reset();
  }

  /** Applies {@code bindings} with {@code update}, counting constructor calls from zero. */
  private static Root drafted(Root source, List<Binding<Root>> bindings) {
    Counts.reset();
    return Root_.update(source).with(array(bindings));
  }

  /** The same bindings, applied one at a time with plain copies. */
  private static Root oneByOne(Root source, List<Binding<Root>> bindings) {
    return Updater.of(source).with(array(bindings));
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static Binding<Root>[] array(List<Binding<Root>> bindings) {
    return bindings.toArray(new Binding[0]);
  }

  @Test
  void pathsComposedWithThenJoinTheDraft() {
    Lens<Root, String> value = Root_.mid().then(Mid_.leaf()).then(Leaf_.value());
    Lens<Root, Integer> size = Root_.mid().leaf().then(Leaf_.size());
    Lens<Root, String> label = Root_.mid().then(Mid_.leaf().value()); // a path on the right
    Root updated =
        drafted(
            ROOT, List.of(value.of("a"), size.modified(s -> s + 1), label.modified(v -> v + "!")));
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1, "Leaf", 1));
    assertThat(updated.mid().leaf()).isEqualTo(new Leaf("a!", 2));
  }

  @Test
  void opticsNonNullKeepsThePathInTheDraft() {
    Root spared = new Root("r", new Mid("m", new Leaf("l", 1), new Leaf("s", 1)), 0);
    Affine<Root, Leaf> spare = Optics.nonNull(Root_.mid().then(Mid_.spare()));
    Root updated =
        drafted(
            spared,
            List.of(
                spare.then(Leaf_.value()).of("S"),
                Root_.mid().label().of("M"),
                spare.then(Leaf_.size()).modified(n -> n + 1)));
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1, "Leaf", 1));
    assertThat(updated.mid().spare()).isEqualTo(new Leaf("S", 2));

    Traversal<Mid, @Nullable Leaf> spareLeaf = Mid_.spare();
    Traversal<Root, Leaf> spares = Optics.nonNull(Root_.mid().then(spareLeaf));
    Root again =
        drafted(
            spared,
            List.of(
                spares.then(Leaf_.value()).of("T"),
                Root_.mid().label().of("M"),
                spares.then(Leaf_.size()).modified(n -> n + 2)));
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1, "Leaf", 1));
    assertThat(again.mid().spare()).isEqualTo(new Leaf("T", 3));
  }

  @Test
  void manyDeepBindingsBuildEachRecordOnce() {
    Root updated =
        drafted(
            ROOT,
            List.of(
              Root_.mid().leaf().value().of("a"),
              Root_.mid().leaf().size().modified(s -> s + 1),
              Root_.mid().label().of("M"),
              Root_.n(3),
              Root_.mid().leaf().value().modified(v -> v + "!")));
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1, "Leaf", 1));
    assertThat(updated).isEqualTo(new Root("r", new Mid("M", new Leaf("a!", 2), null), 3));
  }

  @Test
  void untouchedRecordsAreNotCopied() {
    Root updated = drafted(ROOT, List.of(Root_.mid().label().of("M")));
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1));
    assertThat(updated.mid().leaf()).isSameAs(ROOT.mid().leaf());
  }

  @Test
  void aBindingThatReadsARecordSeesEarlierDeepBindings() {
    Root updated =
        drafted(
            ROOT,
            List.of(
              Root_.mid().leaf().value().of("a"),
              // needs the whole Leaf: the Leaf draft is built here, then a new one opened below
              Root_.mid().leaf().modified(l -> new Leaf(l.value() + "?", l.size())),
              Root_.mid().leaf().size().of(5)));
    assertThat(updated.mid().leaf()).isEqualTo(new Leaf("a?", 5));
  }

  @Test
  void replacingAComponentDiscardsDraftsBelowIt() {
    Mid other = new Mid("o", new Leaf("x", 7), null);
    Root updated =
        drafted(
            ROOT,
            List.of(
              Root_.mid().leaf().value().of("lost"),
              Root_.mid(other),
              Root_.mid().leaf().size().of(9)));
    assertThat(updated.mid()).isEqualTo(new Mid("o", new Leaf("x", 9), null));
  }

  @Test
  void guardedLinksSkipNulls() {
    Root none = drafted(ROOT, List.of(Root_.mid().spare().nonNull().value().of("x")));
    assertThat(none).isSameAs(ROOT);
    assertThat(Counts.get()).isEmpty(); // nothing built: the guard stopped the only binding

    Root labelled =
        drafted(
            ROOT,
            List.of(Root_.mid().spare().nonNull().value().of("x"), Root_.mid().label().of("L")));
    assertThat(labelled.mid().label()).isEqualTo("L");
    assertThat(Counts.get()).isEqualTo(Map.of("Root", 1, "Mid", 1)); // no Leaf built

    Root withSpare = Root_.mid().spare().set(ROOT, new Leaf("s", 0));
    Root updated =
        drafted(
            withSpare,
            List.of(
              Root_.mid().spare().nonNull().value().of("x"),
              Root_.mid().spare().nonNull().size().of(4)));
    Map<String, Integer> counts = Counts.get(); // before the assertions build records of their own
    assertThat(counts).isEqualTo(Map.of("Root", 1, "Mid", 1, "Leaf", 1));
    assertThat(updated.mid().spare()).isEqualTo(new Leaf("x", 4));
  }

  @Test
  void settingANullableComponentThroughNonNullAndThenWritingBelowIt() {
    Root updated =
        drafted(
            ROOT,
            List.of(
              Root_.mid().spare().of(new Leaf("s", 0)),
              Root_.mid().spare().nonNull().size().of(4)));
    assertThat(updated.mid().spare()).isEqualTo(new Leaf("s", 4));
  }

  @Test
  void foreignBindingsSeeABuiltRecord() {
    Lens<Root, Root> whole = Lens.identity();
    Root updated =
        drafted(
            ROOT,
            List.of(
              Root_.mid().leaf().value().of("a"),
              whole.modified(r -> new Root(r.name() + r.mid().leaf().value(), r.mid(), r.n())),
              Root_.mid().leaf().size().of(2)));
    assertThat(updated).isEqualTo(new Root("ra", new Mid("m", new Leaf("a", 2), null), 0));
  }

  @Test
  void draftedUpdatesMatchOneByOne() {
    Mid other = new Mid("o", new Leaf("x", 7), new Leaf("y", 8));
    List<List<Binding<Root>>> cases =
        List.of(
            List.of(Root_.mid().leaf().value().of("a"), Root_.mid().leaf().value().of("b")),
            List.of(Root_.mid(other), Root_.mid().spare().nonNull().size().modified(s -> s * 2)),
            List.of(
                Root_.mid().spare().nonNull().value().of("z"),
                Root_.mid().leaf().of(new Leaf("n", 0)),
                Root_.mid().leaf().size().modified(s -> s - 1),
                Root_.name("q")),
            List.of(Root_.mid().label().modified(String::toUpperCase), Root_.mid(other), Root_.n(1)));
    for (List<Binding<Root>> bindings : cases) {
      assertThat(drafted(ROOT, bindings)).isEqualTo(oneByOne(ROOT, bindings));
    }
  }
}
