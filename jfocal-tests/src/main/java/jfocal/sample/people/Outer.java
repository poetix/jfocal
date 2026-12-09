package jfocal.sample.people;

import jfocal.Focus;

/** Holds a nested record, whose companion is {@code Outer_Inner_}. */
public final class Outer {
  private Outer() {}

  @Focus
  public record Inner(String value, City city) {}

  /** Not public: its companion is package-private. */
  @Focus
  record Hidden(int secret) {}
}
