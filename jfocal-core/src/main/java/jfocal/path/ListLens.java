package jfocal.path;

import java.util.List;
import java.util.function.Function;
import jfocal.Affine;
import jfocal.Optics;
import jfocal.Lens;
import jfocal.Traversal;
import org.jspecify.annotations.Nullable;

/**
 * A Lens path to a list.
 *
 * @param <S> the source type
 * @param <E> the element type
 * @param <PA> the path type returned by {@link #at(int)}
 * @param <PT> the path type returned by {@link #each()}
 */
public final class ListLens<
        S, E extends @Nullable Object, PA extends Affine<S, E>, PT extends Traversal<S, E>>
    extends LensPath<S, List<E>> {
  private final Function<? super Affine<S, E>, ? extends PA> atPath;
  private final Function<? super Traversal<S, E>, ? extends PT> eachPath;

  /** Wraps {@code optic}; the functions turn element optics into paths. */
  public ListLens(
      Lens<S, List<E>> optic,
      Function<? super Affine<S, E>, ? extends PA> atPath,
      Function<? super Traversal<S, E>, ? extends PT> eachPath) {
    super(optic);
    this.atPath = atPath;
    this.eachPath = eachPath;
  }

  /** Every element. */
  public PT each() {
    return eachPath.apply(optic.then(Optics.<E>listEach()));
  }

  /** The element at {@code index}, if there is one. */
  public PA at(int index) {
    return atPath.apply(optic.then(Optics.<E>listAt(index)));
  }
}
