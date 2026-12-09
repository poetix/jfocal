package jfocal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * A path made only of record component lenses, such as {@code address → city → name}, from a
 * record {@code S} to a value {@code C}. A link may be guarded: if the value it reaches is null,
 * the path ends there and updates do nothing (this is how {@code nonNull()} is kept in the chain).
 *
 * <p>Through a {@link Draft}, a chain updates its target by opening a nested draft for each record
 * on the way, so that many updates below the same component share one copy of each record.
 *
 * <p>Links are heterogeneous, so the internals are untyped; the type parameters are kept by the
 * {@link Rooted} optics that hold chains.
 */
final class Chain<S, C extends @Nullable Object> {
  private static final Object ABSENT = new Object();

  private final List<ComponentLens<?, ?, ?>> links;
  private final List<Boolean> guarded;

  private Chain(List<ComponentLens<?, ?, ?>> links, List<Boolean> guarded) {
    this.links = links;
    this.guarded = guarded;
  }

  static <S, A extends @Nullable Object> Chain<S, A> of(ComponentLens<S, ?, A> lens) {
    return new Chain<>(List.of(lens), List.of(false));
  }

  /** This chain followed by {@code next}. */
  <B extends @Nullable Object> Chain<S, B> then(ComponentLens<?, ?, B> next) {
    List<ComponentLens<?, ?, ?>> l = new ArrayList<>(links);
    l.add(next);
    List<Boolean> g = new ArrayList<>(guarded);
    g.add(false);
    return new Chain<>(List.copyOf(l), List.copyOf(g));
  }

  /** This chain, ending where its value is null. */
  <B> Chain<S, B> nonNull() {
    List<Boolean> g = new ArrayList<>(guarded);
    g.set(g.size() - 1, true);
    return new Chain<>(links, List.copyOf(g));
  }

  /** The draft class of the record the chain starts at. */
  Class<?> draftType() {
    return links.getFirst().draftType();
  }

  /** The value at the end of the chain, or {@link #ABSENT} if a guard stopped it. */
  private @Nullable Object walk(S source) {
    @Nullable Object value = source;
    for (int i = 0; i < links.size(); i++) {
      value = links.get(i).getUntyped(value);
      if (value == null && guarded.get(i)) {
        return ABSENT;
      }
    }
    return value;
  }

  /** The value at the end; only for chains without guards. */
  @SuppressWarnings({"unchecked", "NullAway"})
  C get(S source) {
    return (C) walk(source);
  }

  /** Whether the chain reaches a value; {@code false} only where a guard stopped it. */
  boolean reaches(S source) {
    return walk(source) != ABSENT;
  }

  /** Copies {@code source} with {@code f} applied at the end of the chain. */
  @SuppressWarnings({"unchecked", "NullAway"})
  S modify(S source, UnaryOperator<C> f) {
    int n = links.size();
    @Nullable Object[] values = new Object[n + 1];
    values[0] = source;
    for (int i = 0; i < n; i++) {
      values[i + 1] = links.get(i).getUntyped(values[i]);
      if (values[i + 1] == null && guarded.get(i)) {
        return source;
      }
    }
    @Nullable Object value = f.apply((C) values[n]);
    for (int i = n - 1; i >= 0; i--) {
      value = links.get(i).setUntyped(values[i], value);
    }
    return (S) value;
  }

  /** Applies {@code f} at the end of the chain, through nested drafts below {@code draft}. */
  void write(Draft<?> draft, UnaryOperator<C> f) {
    if (!reaches(draft)) {
      return;
    }
    Draft<?> current = draft;
    int last = links.size() - 1;
    for (int i = 0; i < last; i++) {
      Draft<?> next = links.get(i).descend(current, links.get(i + 1));
      if (next == null) {
        return;
      }
      current = next;
    }
    links.get(last).update(current, f, guarded.get(last));
  }

  /**
   * Whether the chain reaches a value from {@code draft}, checked without opening nested drafts: a
   * binding stopped by a guard must not copy the records above the guard.
   */
  private boolean reaches(Draft<?> draft) {
    Draft<?> current = draft;
    @Nullable Object value = null;
    boolean inDraft = true;
    for (int i = 0; i < links.size(); i++) {
      ComponentLens<?, ?, ?> link = links.get(i);
      if (inDraft) {
        Draft<?> child = link.child(current);
        if (child != null) {
          current = child; // an open draft means a non-null value
          continue;
        }
        value = link.takeUntyped(current);
        inDraft = false;
      } else {
        value = link.getUntyped(value);
      }
      if (value == null && guarded.get(i)) {
        return false;
      }
    }
    return true;
  }

  /** A binding that applies {@code f} at the end of the chain. */
  Binding<S> bind(UnaryOperator<C> f) {
    return new Binding.Component<>(this, f);
  }
}
