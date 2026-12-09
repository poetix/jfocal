package jfocal;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * A lens to one component of a record, which also knows how to write that component into the
 * record's draft. Its {@link #of} and {@link #modified} make a {@link Binding.Component}, which
 * an {@link Updater} applies to the record's draft. Optics composed from it with {@code then} keep
 * this lens as their root, so bindings made from them do the same, however deep they reach.
 *
 * <p>Generated companions build these; there is little reason to make one by hand.
 *
 * @param <S> the record type
 * @param <D> the draft type of the record's companion
 * @param <A> the component type
 */
public final class ComponentLens<S, D, A extends @Nullable Object>
    implements Lens<S, A>, Rooted.Narrowing {
  private final Function<S, A> get;
  private final BiFunction<S, A, S> set;
  private final Class<D> draftType;
  private final Function<D, A> take;
  private final BiConsumer<D, A> put;

  /**
   * @param get reads the component
   * @param set copies the record with the component replaced
   * @param draftType the companion's draft class
   * @param take reads the component from a draft
   * @param put writes the component into a draft
   */
  public ComponentLens(
      Function<S, A> get,
      BiFunction<S, A, S> set,
      Class<D> draftType,
      Function<D, A> take,
      BiConsumer<D, A> put) {
    this.get = get;
    this.set = set;
    this.draftType = draftType;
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
    return bind(_ -> value);
  }

  @Override
  public Binding<S> modified(UnaryOperator<A> f) {
    return bind(f);
  }

  /** A binding that updates this component with {@code update}. */
  Binding<S> bind(UnaryOperator<A> update) {
    return new Binding.Component<>(this, draftType, take, put, update);
  }

  /** Composes, remembering this component as the root; see {@link Binding.Component}. */
  @Override
  public <B extends @Nullable Object> Lens<S, B> then(Lens<A, B> next) {
    return new Rooted.RootedLens<>(this, next);
  }

  /** Composes, remembering this component as the root; see {@link Binding.Component}. */
  @Override
  public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
    return new Rooted.RootedAffine<>(this, next);
  }

  /** Composes, remembering this component as the root; see {@link Binding.Component}. */
  @Override
  public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
    return new Rooted.RootedTraversal<>(this, next);
  }

  @Override
  public Traversal<?, ?> narrowed() {
    return new Rooted.RootedAffine<>(this, Rooted.<A, Object>present());
  }
}
