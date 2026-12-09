package jfocal.path;

import java.util.Map;
import java.util.function.Function;
import jfocal.Affine;
import jfocal.Optics;
import jfocal.Lens;
import jfocal.Traversal;
import org.jspecify.annotations.Nullable;

/**
 * A Lens path to a map.
 *
 * @param <S> the source type
 * @param <K> the key type
 * @param <V> the value type
 * @param <PA> the path type returned by {@link #at(Object)}
 * @param <PT> the path type returned by {@link #each()}
 */
public final class MapLens<
        S, K, V extends @Nullable Object, PA extends Affine<S, V>, PT extends Traversal<S, V>>
    extends LensPath<S, Map<K, V>> {
  private final Function<? super Affine<S, V>, ? extends PA> atPath;
  private final Function<? super Traversal<S, V>, ? extends PT> eachPath;

  /** Wraps {@code optic}; the functions turn value optics into paths. */
  public MapLens(
      Lens<S, Map<K, V>> optic,
      Function<? super Affine<S, V>, ? extends PA> atPath,
      Function<? super Traversal<S, V>, ? extends PT> eachPath) {
    super(optic);
    this.atPath = atPath;
    this.eachPath = eachPath;
  }

  /** Every value. */
  public PT each() {
    return eachPath.apply(optic.then(Optics.<K, V>mapEach()));
  }

  /** The value for {@code key}, if there is one. */
  public PA at(K key) {
    return atPath.apply(optic.then(Optics.<K, V>mapAt(key)));
  }
}
