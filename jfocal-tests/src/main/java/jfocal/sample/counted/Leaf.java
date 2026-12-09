package jfocal.sample.counted;

import jfocal.Focus;

@Focus
public record Leaf(String value, int size) {
  public Leaf {
    Counts.count(Leaf.class);
  }
}
