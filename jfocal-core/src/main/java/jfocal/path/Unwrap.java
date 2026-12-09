package jfocal.path;

import jfocal.Traversal;

/**
 * Unwraps a path to the optic it delegates to, so that composing with a path, as in {@code
 * Person_.address().then(Address_.city())}, extends the left-hand path's chain of components
 * instead of treating the right-hand path as an opaque optic.
 */
final class Unwrap {
  private Unwrap() {}

  @SuppressWarnings("unchecked")
  static <T extends Traversal<?, ?>> T optic(T next) {
    Traversal<?, ?> o = next;
    while (true) {
      switch (o) {
        case LensPath<?, ?> p -> o = p.optic;
        case AffinePath<?, ?> p -> o = p.optic;
        case PrismPath<?, ?> p -> o = p.optic;
        case TraversalPath<?, ?> p -> o = p.optic;
        default -> {
          return (T) o;
        }
      }
    }
  }
}
