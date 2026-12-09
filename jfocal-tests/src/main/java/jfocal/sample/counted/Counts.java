package jfocal.sample.counted;

import java.util.Map;
import java.util.TreeMap;

/** Constructor calls per record type since the last {@link #reset()}. */
public final class Counts {
  private static final Map<String, Integer> COUNTS = new TreeMap<>();

  private Counts() {}

  static synchronized void count(Class<?> type) {
    COUNTS.merge(type.getSimpleName(), 1, Integer::sum);
  }

  public static synchronized void reset() {
    COUNTS.clear();
  }

  public static synchronized Map<String, Integer> get() {
    return Map.copyOf(COUNTS);
  }
}
