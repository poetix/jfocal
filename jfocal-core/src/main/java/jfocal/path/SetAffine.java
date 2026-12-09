package jfocal.path;

import java.util.Set;
import java.util.function.Function;
import jfocal.Optics;
import jfocal.Affine;
import jfocal.Traversal;
import org.jspecify.annotations.Nullable;

/**
 * A Affine path to a set.
 *
 * @param <S> the source type
 * @param <E> the element type
 * @param <PT> the path type returned by {@link #each()}
 */
public final class SetAffine<S, E extends @Nullable Object, PT extends Traversal<S, E>> extends AffinePath<S, Set<E>> {
  private final Function<? super Traversal<S, E>, ? extends PT> eachPath;

  /** Wraps {@code optic}; {@code eachPath} turns the element traversal into a path. */
  public SetAffine(Affine<S, Set<E>> optic, Function<? super Traversal<S, E>, ? extends PT> eachPath) {
    super(optic);
    this.eachPath = eachPath;
  }

  /** Every element. See {@link Optics#setEach()} for when the traversal laws hold. */
  public PT each() {
    return eachPath.apply(optic.then(Optics.<E>setEach()));
  }
}
