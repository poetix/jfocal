package jfocal.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import jfocal.Binding;
import jfocal.Lens;
import jfocal.Updater;
import jfocal.sample.counted.Counts;
import jfocal.sample.counted.Leaf;
import jfocal.sample.counted.Leaf_;
import jfocal.sample.counted.Mid;
import jfocal.sample.counted.Root;
import jfocal.sample.counted.Root_;
import jfocal.sample.counted.Tagged;
import jfocal.sample.counted.Tagged_;
import jfocal.sample.people.Address;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.jspecify.annotations.NullMarked;

/**
 * {@code update(...).with(...)} through drafts always equals applying the bindings one at a time,
 * for random sequences mixing every kind of binding; and it builds as few records as promised.
 */
@NullMarked
class UpdateProperties {

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static <S> Binding<S>[] array(List<Binding<S>> bindings) {
    return bindings.toArray(new Binding[0]);
  }

  /** A binding with a label, so failures say which bindings were involved. */
  record Labelled<S>(String label, Binding<S> binding) {
    @Override
    public String toString() {
      return label;
    }
  }

  private static <S> List<Binding<S>> unlabel(List<Labelled<S>> bindings) {
    return bindings.stream().map(Labelled::binding).toList();
  }

  // ------------------------------------------------------------------ Person

  @Provide
  Arbitrary<List<Labelled<Person>>> personBindings() {
    Arbitrary<Labelled<Person>> one =
        Arbitraries.oneOf(
            Gen.strings().map(v -> new Labelled<>("name=" + v, Person_.name(v))),
            Gen.nullableStrings().map(v -> new Labelled<>("nickname=" + v, Person_.nickname(v))),
            Gen.ints().map(v -> new Labelled<>("age=" + v, Person_.age(v))),
            Gen.addresses().map(v -> new Labelled<>("address=" + v, Person_.address(v))),
            Gen.nullableAddresses().map(v -> new Labelled<>("billing=" + v, Person_.billing(v))),
            Gen.strings().map(v -> new Labelled<>("address.city.name=" + v, Person_.address().city().name().of(v))),
            Gen.strings().map(v -> new Labelled<>("address.street=" + v, Person_.address().street().of(v))),
            Gen.nullableStrings().map(v -> new Labelled<>("address.postcode=" + v, Person_.address().postcode().of(v))),
            Arbitraries.just(new Labelled<>("address.street+!", Person_.address().street().modified(s -> s + "!"))),
            Arbitraries.just(
                new Labelled<>(
                    "address(whole)+?",
                    Person_.address().modified(a -> new Address(a.street() + "?", a.postcode(), a.city())))),
            Gen.strings().map(v -> new Labelled<>("billing!.city.name=" + v, Person_.billing().nonNull().city().name().of(v))),
            Gen.nullableStrings().map(v -> new Labelled<>("billing!.postcode=" + v, Person_.billing().nonNull().postcode().of(v))),
            Arbitraries.just(
                new Labelled<>(
                    "billing!.postcode!.upper",
                    Person_.billing().nonNull().postcode().nonNull().modified(String::toUpperCase))),
            Gen.strings().map(v -> new Labelled<>("previous*.street=" + v, Person_.previous().each().street().of(v))),
            Arbitraries.integers().between(0, 3).map(
                i -> new Labelled<>("previous[" + i + "].city.name+" + i,
                    Person_.previous().at(i).city().name().modified(n -> n + i))),
            Gen.addressLists().map(v -> new Labelled<>("previous=" + v, Person_.previous(v))),
            Arbitraries.just(new Labelled<>("age+1", Person_.age().modified(a -> a + 1))),
            Arbitraries.just(
                new Labelled<>(
                    "foreign(name+*)",
                    Lens.<Person>identity()
                        .modified(p -> Person_.name().set(p, p.name() + "*")))));
    return one.list().ofMaxSize(8);
  }

  @Property(tries = 2000)
  void personUpdateMatchesOneByOne(
      @ForAll("people") Person p, @ForAll("personBindings") List<Labelled<Person>> bindings) {
    Binding<Person>[] bs = array(unlabel(bindings));
    assertThat(Person_.update(p).with(bs)).isEqualTo(Updater.of(p).with(bs));
  }

  @Provide
  Arbitrary<Person> people() {
    return Gen.people();
  }

  // ------------------------------------------------------------------ Root / Mid / Leaf

  enum Reads {
    NONE,
    MID,
    LEAF,
    SPARE
  }

  /** A binding for Root, and which whole record (if any) it reads in the middle of a chain. */
  record RootBinding(String label, Binding<Root> binding, Reads reads) {
    @Override
    public String toString() {
      return label;
    }
  }

  @Provide
  Arbitrary<List<RootBinding>> rootBindings() {
    Arbitrary<RootBinding> one =
        Arbitraries.oneOf(
            Gen.strings().map(v -> new RootBinding("name=" + v, Root_.name(v), Reads.NONE)),
            Gen.ints().map(v -> new RootBinding("n=" + v, Root_.n(v), Reads.NONE)),
            Gen.mids().map(v -> new RootBinding("mid=" + v, Root_.mid(v), Reads.NONE)),
            Gen.strings().map(v -> new RootBinding("mid.label=" + v, Root_.mid().label().of(v), Reads.NONE)),
            Gen.strings().map(v -> new RootBinding("mid.leaf.value=" + v, Root_.mid().leaf().value().of(v), Reads.NONE)),
            Arbitraries.just(new RootBinding("mid.leaf.size+1", Root_.mid().leaf().size().modified(s -> s + 1), Reads.NONE)),
            Gen.leaves().map(v -> new RootBinding("mid.leaf=" + v, Root_.mid().leaf().of(v), Reads.NONE)),
            Gen.leaves().injectNull(0.5).map(v -> new RootBinding("mid.spare=" + v, Root_.mid().spare().of(v), Reads.NONE)),
            Gen.strings().map(v -> new RootBinding("mid.spare!.value=" + v, Root_.mid().spare().nonNull().value().of(v), Reads.NONE)),
            Arbitraries.just(new RootBinding("mid.spare!.size*2", Root_.mid().spare().nonNull().size().modified(s -> s * 2), Reads.NONE)),
            Arbitraries.just(
                new RootBinding(
                    "mid(whole).label+?",
                    Root_.mid().modified(m -> new Mid(m.label() + "?", m.leaf(), m.spare())),
                    Reads.MID)),
            Arbitraries.just(
                new RootBinding(
                    "mid.leaf(whole).value+size",
                    Root_.mid().leaf().modified(l -> new Leaf(l.value() + l.size(), l.size())),
                    Reads.LEAF)),
            Arbitraries.just(
                new RootBinding(
                    "mid.spare!(whole).size-1",
                    Root_.mid().spare().nonNull().modified(l -> new Leaf(l.value(), l.size() - 1)),
                    Reads.SPARE)));
    return one.list().ofMaxSize(8);
  }

  @Provide
  Arbitrary<Root> roots() {
    return Gen.roots();
  }

  @Property(tries = 2000)
  void rootUpdateMatchesOneByOne(@ForAll("roots") Root r, @ForAll("rootBindings") List<RootBinding> bindings) {
    Binding<Root>[] bs = array(bindings.stream().map(RootBinding::binding).toList());
    assertThat(Root_.update(r).with(bs)).isEqualTo(Updater.of(r).with(bs));
  }

  /**
   * Each record is built at most once, plus twice for every binding that reads it whole in the
   * middle of the update: once to build the draft (the function must see a real record) and once
   * by the function itself, which constructs the replacement. Never once per binding.
   */
  @Property(tries = 2000)
  void rootUpdateBuildsEachRecordAtMostOncePerRead(
      @ForAll("roots") Root r, @ForAll("rootBindings") List<RootBinding> bindings) {
    Binding<Root>[] bs = array(bindings.stream().map(RootBinding::binding).toList());
    Counts.reset();
    Root_.update(r).with(bs);
    Map<String, Integer> counts = Counts.get();

    int midReads = (int) bindings.stream().filter(b -> b.reads() == Reads.MID).count();
    int leafReads = (int) bindings.stream().filter(b -> b.reads() == Reads.LEAF || b.reads() == Reads.SPARE).count();
    assertThat(counts.getOrDefault("Root", 0)).isLessThanOrEqualTo(1);
    assertThat(counts.getOrDefault("Mid", 0)).isLessThanOrEqualTo(1 + 2 * midReads);
    // two Leaf slots (leaf, spare), each built at most once per Mid draft; plus two per Leaf read
    assertThat(counts.getOrDefault("Leaf", 0)).isLessThanOrEqualTo(2 * (1 + midReads) + 2 * leafReads);
  }

  /** With only chain bindings that never read a whole record, every record is built at most once. */
  @Property(tries = 2000)
  void chainOnlyUpdatesBuildEachRecordAtMostOnce(
      @ForAll("roots") Root r, @ForAll("rootBindings") List<RootBinding> bindings) {
    List<RootBinding> chainOnly = bindings.stream().filter(b -> b.reads() == Reads.NONE).toList();
    Binding<Root>[] bs = array(chainOnly.stream().map(RootBinding::binding).toList());
    Counts.reset();
    Root_.update(r).with(bs);
    Map<String, Integer> counts = Counts.get();
    assertThat(counts.getOrDefault("Root", 0)).isLessThanOrEqualTo(1);
    assertThat(counts.getOrDefault("Mid", 0)).isLessThanOrEqualTo(1);
    assertThat(counts.getOrDefault("Leaf", 0)).isLessThanOrEqualTo(2);
  }

  @Property
  void emptyUpdateBuildsNothing(@ForAll("roots") Root r) {
    Counts.reset();
    assertThat(Root_.update(r).with()).isSameAs(r);
    assertThat(Counts.get()).isEmpty();
  }

  // ------------------------------------------------------------------ generic

  @Provide
  Arbitrary<List<Binding<Tagged<Leaf>>>> taggedBindings() {
    Arbitrary<Binding<Tagged<Leaf>>> one =
        Arbitraries.oneOf(
            Gen.strings().map(Tagged_::<Leaf>tag),
            Gen.leaves().map(Tagged_::value),
            Gen.strings().map(v -> Leaf_.focus(Tagged_.<Leaf>value()).value().of(v)),
            Arbitraries.just(Leaf_.focus(Tagged_.<Leaf>value()).size().modified(s -> s + 1)),
            Gen.ints().map(v -> Tagged_.<Leaf>leaf().size().of(v)),
            Arbitraries.just(Tagged_.<Leaf>leaf().modified(l -> new Leaf(l.value() + "!", l.size()))));
    return one.list().ofMaxSize(6);
  }

  @Provide
  Arbitrary<Tagged<Leaf>> tagged() {
    return Gen.taggedLeaves();
  }

  @Property(tries = 1000)
  void genericUpdateMatchesOneByOne(
      @ForAll("tagged") Tagged<Leaf> t, @ForAll("taggedBindings") List<Binding<Tagged<Leaf>>> bindings) {
    Binding<Tagged<Leaf>>[] bs = array(bindings);
    assertThat(Tagged_.update(t).with(bs)).isEqualTo(Updater.of(t).with(bs));
  }
}
