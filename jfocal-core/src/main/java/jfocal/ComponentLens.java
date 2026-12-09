package jfocal;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * A lens to one component of a record that has a generated {@link Draft}. Besides reading and
 * copying the record, it can read and write the component in the draft, and open a nested draft
 * for it.
 *
 * <p>Its {@link #of} and {@link #modified} make a {@link Binding.Component}. Optics composed from
 * it with {@code then} remember the chain of component lenses they start with, so bindings made
 * from them update the root record's draft, opening nested drafts on the way. See {@link Updater}.
 *
 * <p>Generated companions build these; there is little reason to make one by hand.
 *
 * @param <S> the record type
 * @param <A> the component type
 */
public final class ComponentLens<S, A extends @Nullable Object>
    implements Lens<S, A>, Rooted.Narrowing {
  private final Function<S, A> get;
  private final BiFunction<S, A, S> set;
  private final RecordShape<S> shape;
  private final int index;

  /**
   * @param get reads the component
   * @param set copies the record with the component replaced
   * @param shape reads and builds the record as an array of components
   * @param index the component's position in the canonical constructor
   */
  public ComponentLens(
      Function<S, A> get, BiFunction<S, A, S> set, RecordShape<S> shape, int index) {
    this.get = get;
    this.set = set;
    this.shape = shape;
    this.index = index;
  }

  @Override
  public A get(S source) {
    return get.apply(source);
  }

  @Override
  public S set(S source, A value) {
    return set.apply(source, value);
  }

  @Override
  public Binding<S> of(A value) {
    return Chain.of(this).bindConstant(value);
  }

  @Override
  public Binding<S> modified(UnaryOperator<A> f) {
    return Chain.of(this).bind(f);
  }

  /** Composes, remembering the component chain; see {@link Updater}. */
  @Override
  public <B extends @Nullable Object> Lens<S, B> then(Lens<A, B> next) {
    return Rooted.lens(Chain.of(this), next);
  }

  /** Composes, remembering the component chain; see {@link Updater}. */
  @Override
  public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
    return Rooted.affine(Chain.of(this), next);
  }

  /** Composes, remembering the component chain; see {@link Updater}. */
  @Override
  public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
    return Rooted.traversal(Chain.of(this), next);
  }

  @Override
  public Traversal<?, ?> narrowed() {
    return Rooted.affine(Chain.of(this).nonNull(), null);
  }

  // ------------------------------------------------------------ untyped access for Chain

  /** The record class, which identifies the draft a binding through this lens writes to. */
  Class<?> recordType() {
    return shape.type();
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  @Nullable Object getUntyped(@Nullable Object source) {
    return get.apply((S) source);
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  Object setUntyped(@Nullable Object source, @Nullable Object value) {
    return set.apply((S) source, (A) value);
  }

  /** The nested draft open for this component in {@code parent}, if any. */
  @Nullable Draft child(Draft parent) {
    return parent.child(index);
  }

  /** This component's value in {@code parent}, which has no nested draft open for it. */
  @Nullable Object takeUntyped(Draft parent) {
    return parent.value(index);
  }

  int index() {
    return index;
  }

  RecordShape<S> shape() {
    return shape;
  }
}
