package jfocal;

import java.util.function.BiConsumer;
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
 * @param <D> the record's draft type
 * @param <A> the component type
 */
public final class ComponentLens<S, D extends Draft<S>, A extends @Nullable Object>
    implements Lens<S, A>, Rooted.Narrowing {
  private final Function<S, A> get;
  private final BiFunction<S, A, S> set;
  private final Class<?> draftType;
  private final Function<S, D> open;
  private final int index;
  private final Function<D, A> take;
  private final BiConsumer<D, A> put;

  /**
   * @param get reads the component
   * @param set copies the record with the component replaced
   * @param draftType the record's draft class; for a generic record, its raw class literal
   * @param open makes a draft from a record
   * @param index the component's position in the canonical constructor
   * @param take reads the component from a draft
   * @param put writes the component into a draft
   */
  public ComponentLens(
      Function<S, A> get,
      BiFunction<S, A, S> set,
      Class<?> draftType,
      Function<S, D> open,
      int index,
      Function<D, A> take,
      BiConsumer<D, A> put) {
    this.get = get;
    this.set = set;
    this.draftType = draftType;
    this.open = open;
    this.index = index;
    this.take = take;
    this.put = put;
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

  Class<?> draftType() {
    return draftType;
  }

  /**
   * {@code parent} as this record's draft. The class check makes the cast safe for generic
   * records too: a draft only ever holds components of the record it was opened from.
   */
  @SuppressWarnings("unchecked")
  private D draft(Draft<?> parent) {
    return (D) draftType.cast(parent);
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
  @Nullable Draft<?> child(Draft<?> parent) {
    return draft(parent).child(index);
  }

  /** This component's value in {@code parent}, which has no nested draft open for it. */
  @Nullable Object takeUntyped(Draft<?> parent) {
    return take.apply(draft(parent));
  }

  /**
   * The nested draft for this component in {@code parent}, opened with {@code next}'s draft type
   * if not already open. The caller has checked, with {@code Chain.reaches}, that the component
   * is not null.
   */
  @SuppressWarnings({"unchecked", "NullAway"})
  Draft<?> descend(Draft<?> parent, ComponentLens<?, ?, ?> next) {
    D d = draft(parent);
    Draft<?> child = d.child(index);
    if (child != null) {
      return child;
    }
    Draft<A> opened = ((ComponentLens<A, ?, ?>) next).openDraft(take.apply(d));
    d.adopt(index, opened, this);
    return opened;
  }

  /**
   * Applies {@code f} to this component in {@code parent}; the caller has checked any guard. If
   * {@code f} ignores the old value ({@code constant}), a nested draft open for the component is
   * dropped without being built; otherwise it is built first, so that {@code f} sees its changes.
   */
  /** Writes {@code value}, a built nested draft, to this component in {@code parent}. */
  @SuppressWarnings({"unchecked", "NullAway"})
  void putUntyped(Draft<?> parent, @Nullable Object value) {
    put.accept(draft(parent), (A) value);
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  void update(Draft<?> parent, UnaryOperator<?> f, boolean constant) {
    D d = draft(parent);
    if (constant) {
      d.discard(index);
      put.accept(d, ((UnaryOperator<A>) f).apply(null));
    } else {
      d.settle(index);
      put.accept(d, ((UnaryOperator<A>) f).apply(take.apply(d)));
    }
  }

  private D openDraft(S source) {
    return open.apply(source);
  }
}
