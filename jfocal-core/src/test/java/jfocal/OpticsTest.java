package jfocal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

@NullMarked
class OpticsTest {
  record Point(int x, int y) {}

  record Line(Point from, Point to) {}

  sealed interface Json permits JNum, JStr {}

  record JNum(double value) implements Json {}

  record JStr(String value) implements Json {}

  record Named(@Nullable String name) {}

  static final Lens<Point, Integer> X = Lens.from(Point::x, (p, x) -> new Point(x, p.y()));
  static final Lens<Line, Point> FROM = Lens.from(Line::from, (l, p) -> new Line(p, l.to()));
  static final Prism<Json, JNum> NUM = Prism.ofType(JNum.class);
  static final Lens<JNum, Double> NUM_VALUE = Lens.from(JNum::value, (n, v) -> new JNum(v));
  static final Lens<Named, @Nullable String> NAME = Lens.from(Named::name, (n, v) -> new Named(v));

  @Test
  void lensLaws() {
    Point p = new Point(1, 2);
    assertThat(X.set(p, X.get(p))).isEqualTo(p);
    assertThat(X.get(X.set(p, 7))).isEqualTo(7);
    assertThat(X.set(X.set(p, 7), 8)).isEqualTo(X.set(p, 8));
  }

  @Test
  void lensComposesToLens() {
    Lens<Line, Integer> fromX = FROM.then(X);
    Line line = new Line(new Point(1, 2), new Point(3, 4));
    assertThat(fromX.get(line)).isEqualTo(1);
    assertThat(fromX.modify(line, x -> x + 10)).isEqualTo(new Line(new Point(11, 2), new Point(3, 4)));
  }

  @Test
  void prismLaws() {
    JNum n = new JNum(1.5);
    assertThat(NUM.match(NUM.build(n))).contains(n);
    Json s = new JStr("a");
    assertThat(NUM.match(s)).isEmpty();
    assertThat(NUM.set(s, n)).isSameAs(s);
  }

  @Test
  void prismThenLensIsAffine() {
    Affine<Json, Double> value = NUM.then(NUM_VALUE);
    assertThat(value.find(new JNum(2))).contains(2.0);
    assertThat(value.find(new JStr("x"))).isEmpty();
    assertThat(value.modify(new JNum(2), v -> v * 2)).isEqualTo(new JNum(4));
    assertThat(value.modify(new JStr("x"), v -> v * 2)).isEqualTo(new JStr("x"));
  }

  @Test
  void affineLaws() {
    Affine<Json, Double> value = NUM.then(NUM_VALUE);
    Json s = new JNum(3);
    assertThat(value.set(s, value.find(s).orElseThrow())).isEqualTo(s);
    assertThat(value.find(value.set(s, 9.0))).contains(9.0);
  }

  @Test
  void nullableLensAndNonNull() {
    Named none = new Named(null);
    Named some = new Named("a");
    assertThat(NAME.get(none)).isNull();
    assertThat(NAME.find(none)).isEmpty();
    assertThat(NAME.set(some, null)).isEqualTo(none);

    Affine<Named, String> name = Optics.nonNull(NAME);
    assertThat(name.find(some)).contains("a");
    assertThat(name.modify(some, String::toUpperCase)).isEqualTo(new Named("A"));
    assertThat(name.set(none, "b")).isEqualTo(none);
  }

  @Test
  void traversalOverListAndNullableElements() {
    Traversal<List<@Nullable String>, @Nullable String> each = Optics.listEach();
    List<@Nullable String> list = Arrays.asList("a", null, "c");
    assertThat(each.toList(list)).containsExactly("a", null, "c");
    Traversal<List<@Nullable String>, String> present = Optics.nonNull(each);
    assertThat(present.modify(list, String::toUpperCase)).containsExactly("A", null, "C");
    assertThat(present.toList(list)).containsExactly("a", "c");
  }

  @Test
  void traversalLaws() {
    Traversal<List<Integer>, Integer> each = Optics.listEach();
    List<Integer> list = List.of(1, 2, 3);
    assertThat(each.modify(list, i -> i)).isEqualTo(list);
    assertThat(each.modify(each.modify(list, i -> i + 1), i -> i * 2))
        .isEqualTo(each.modify(list, i -> (i + 1) * 2));
  }

  @Test
  void listAt() {
    Affine<List<String>, String> second = Optics.listAt(1);
    assertThat(second.find(List.of("a", "b"))).contains("b");
    assertThat(second.find(List.of("a"))).isEmpty();
    assertThat(second.set(List.of("a", "b"), "z")).containsExactly("a", "z");
    assertThat(second.set(List.of("a"), "z")).containsExactly("a");
  }

  @Test
  void setsAndMaps() {
    assertThat(Optics.<String>setEach().modify(Set.of("a"), String::toUpperCase)).containsExactly("A");
    Map<String, Integer> m = Map.of("a", 1);
    assertThat(Optics.<String, Integer>mapEach().modify(m, i -> i + 1)).containsEntry("a", 2);
    assertThat(Optics.<String, Integer>mapAt("a").find(m)).contains(1);
    assertThat(Optics.<String, Integer>mapAt("b").set(m, 5)).isEqualTo(m);
  }

  @Test
  void traversalThenLens() {
    Traversal<List<Point>, Integer> xs = Optics.<Point>listEach().then(X);
    assertThat(xs.modify(List.of(new Point(1, 0), new Point(2, 0)), x -> -x))
        .containsExactly(new Point(-1, 0), new Point(-2, 0));
  }

  @Test
  void bindings() {
    Point p = new Point(1, 2);
    assertThat(X.of(5).applyTo(p)).isEqualTo(new Point(5, 2));
    assertThat(Updater.of(p).with(X.of(5), X.of(6))).isEqualTo(new Point(6, 2));
  }

  @Test
  void identityAndOptionalHelpers() {
    assertThat(Lens.<String>identity().set("a", "b")).isEqualTo("b");
    assertThat(Prism.<Json, JStr>ofType(JStr.class).find(new JStr("q"))).isEqualTo(Optional.of(new JStr("q")));
    List<Integer> seen = new ArrayList<>();
    NUM.then(NUM_VALUE).forEach(new JNum(1), d -> seen.add(d.intValue()));
    assertThat(seen).containsExactly(1);
  }
}
