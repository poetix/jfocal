package jfocal.sample.people;

import java.util.concurrent.atomic.AtomicInteger;
import jfocal.Focus;

/** Counts constructor calls, to show that {@code update} builds one copy per run of bindings. */
@Focus
public record Counted(String a, int b, City c) {
  public static final AtomicInteger CONSTRUCTED = new AtomicInteger();

  public Counted {
    CONSTRUCTED.incrementAndGet();
  }
}
