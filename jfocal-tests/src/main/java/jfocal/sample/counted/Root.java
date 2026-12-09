package jfocal.sample.counted;

import jfocal.Focus;

@Focus
public record Root(String name, Mid mid, int n) {
  public Root {
    Counts.count(Root.class);
  }
}
