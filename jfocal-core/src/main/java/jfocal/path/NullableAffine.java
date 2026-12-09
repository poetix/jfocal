package jfocal.path;

import java.util.function.Function;
import jfocal.Affine;
import jfocal.Optics;

import org.jspecify.annotations.Nullable;

/**
 * A Affine path whose focus may be null.
 *
 * <p>It is itself a {@code Affine<S, @Nullable A>}, so it can read and write null. {@link #nonNull()}
 * continues as an affine optic over the non-null focus.
 *
 * @param <S> the source type
 * @param <A> the focus type, without its nullability
 * @param <P> the path type returned by {@link #nonNull()}
 */
public final class NullableAffine<S, A, P extends Affine<S, A>> extends AffinePath<S, @Nullable A> {
  private final Affine<S, @Nullable A> nullable;
  private final Function<? super Affine<S, A>, ? extends P> next;

  /** Wraps {@code optic}; {@code next} turns the non-null optic into a path. */
  public NullableAffine(Affine<S, @Nullable A> optic, Function<? super Affine<S, A>, ? extends P> next) {
    super(optic);
    this.nullable = optic;
    this.next = next;
  }

  /** Continues over the focus where it is not null. */
  public P nonNull() {
    return next.apply(Optics.nonNull(nullable));
  }
}
