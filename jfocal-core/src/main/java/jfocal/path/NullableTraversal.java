package jfocal.path;

import java.util.function.Function;
import jfocal.Traversal;
import jfocal.Optics;

import org.jspecify.annotations.Nullable;

/**
 * A Traversal path whose focus may be null.
 *
 * <p>It is itself a {@code Traversal<S, @Nullable A>}, so it can read and write null. {@link #nonNull()}
 * continues as a traversal over the non-null focus.
 *
 * @param <S> the source type
 * @param <A> the focus type, without its nullability
 * @param <P> the path type returned by {@link #nonNull()}
 */
public final class NullableTraversal<S, A, P extends Traversal<S, A>> extends TraversalPath<S, @Nullable A> {
  private final Traversal<S, @Nullable A> nullable;
  private final Function<? super Traversal<S, A>, ? extends P> next;

  /** Wraps {@code optic}; {@code next} turns the non-null optic into a path. */
  public NullableTraversal(Traversal<S, @Nullable A> optic, Function<? super Traversal<S, A>, ? extends P> next) {
    super(optic);
    this.nullable = optic;
    this.next = next;
  }

  /** Continues over the focus where it is not null. */
  public P nonNull() {
    return next.apply(Optics.nonNull(nullable));
  }
}
