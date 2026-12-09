package jfocal.sample.counted;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public record Mid(String label, Leaf leaf, @Nullable Leaf spare) {
  public Mid {
    Counts.count(Mid.class);
  }
}
