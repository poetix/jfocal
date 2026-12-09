package jfocal.bench;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

/** A linked chain, for measuring how cost grows with path depth. */
@Focus
public record Link(int value, @Nullable Link next) {
  static Link ofLength(int length) {
    Link l = new Link(length, null);
    for (int i = length - 1; i > 0; i--) {
      l = new Link(i, l);
    }
    return l;
  }
}
