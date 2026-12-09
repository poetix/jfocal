package jfocal.sample.counted;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

/** A generic record: drafts work through its type parameter as well as its other components. */
@Focus
public record Tagged<T extends @Nullable Object>(String tag, T value, Leaf leaf) {
  public Tagged {
    Counts.count(Tagged.class);
  }
}
