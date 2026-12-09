package jfocal;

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

  /** The chain without its last link, or null if this chain has one link. */
  private final @Nullable Chain<?, ?> prefix;

  private final ComponentLens<?, ?> last;
  private final boolean lastGuarded;
  private final int size;

  /**
   * The links and guards as arrays, built on first use. Extending a chain shares its prefix, so
   * building a path of depth n costs O(n) rather than O(n²) list copies.
   */
  private @Nullable Flat flat;

  private record Flat(ComponentLens<?, ?>[] links, boolean[] guarded, boolean anyGuard) {}

  private Chain(
      @Nullable Chain<?, ?> prefix, ComponentLens<?, ?> last, boolean lastGuarded, int size) {
    this.prefix = prefix;
    this.last = last;
    this.lastGuarded = lastGuarded;
    this.size = size;
  }

  static <S, A extends @Nullable Object> Chain<S, A> of(ComponentLens<S, A> lens) {
    return new Chain<>(null, lens, false, 1);
  }

  /** This chain followed by {@code next}. */
  <B extends @Nullable Object> Chain<S, B> then(ComponentLens<?, B> next) {
    return new Chain<>(this, next, false, size + 1);
  }

  /** This chain followed by every link of {@code next}, guards included. */
  @SuppressWarnings("unchecked")
  <B extends @Nullable Object> Chain<S, B> then(Chain<?, B> next) {
    Flat f = next.flat();
    Chain<S, ?> c = this;
    for (int i = 0; i < next.size; i++) {
      c = new Chain<>(c, f.links()[i], f.guarded()[i], c.size + 1);
    }
    return (Chain<S, B>) c;
  }

  /** This chain, ending where its value is null. */
  <B> Chain<S, B> nonNull() {
    return new Chain<>(prefix, last, true, size);
  }

  private Flat flat() {
    Flat f = flat;
    if (f == null) {
      ComponentLens<?, ?>[] links = new ComponentLens<?, ?>[size];
      boolean[] guarded = new boolean[size];
      @Nullable Chain<?, ?> c = this;
      for (int i = size - 1; c != null; i--, c = c.prefix) {
        links[i] = c.last;
        guarded[i] = c.lastGuarded;
      }
      boolean anyGuard = false;
      for (boolean g : guarded) {
        anyGuard |= g;
      }
      f = new Flat(links, guarded, anyGuard);
      flat = f; // racy but safe: Flat is immutable once published through its final fields
    }
    return f;
  }

  /** The class of the record the chain starts at, which identifies the draft it writes to. */
  Class<?> recordType() {
    return flat().links()[0].recordType();
  }

  /** The value at the end of the chain, or {@link #ABSENT} if a guard stopped it. */
  private @Nullable Object walk(S source) {
    Flat f = flat();
    @Nullable Object value = source;
    for (int i = 0; i < size; i++) {
      value = f.links()[i].getUntyped(value);
      if (value == null && f.guarded()[i]) {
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
    Flat fl = flat();
    ComponentLens<?, ?>[] links = fl.links();
    int n = size;
    @Nullable Object[] values = new Object[n + 1];
    values[0] = source;
    for (int i = 0; i < n; i++) {
      values[i + 1] = links[i].getUntyped(values[i]);
      if (values[i + 1] == null && fl.guarded()[i]) {
        return source;
      }
    }
    @Nullable Object value = f.apply((C) values[n]);
    for (int i = n - 1; i >= 0; i--) {
      // an unchanged value leaves every record above it unchanged: no copies
      value = value == values[i + 1] ? values[i] : links[i].setUntyped(values[i], value);
    }
    return (S) value;
  }

  /** Whether any link is guarded, so that a write must check {@link #reaches(Draft)} first. */
  boolean guarded() {
    return flat().anyGuard();
  }

  /**
   * The chain as a route through drafts: {@code indices[i]} is link {@code i}'s component index,
   * and {@code shapes[i]} the shape of the record link {@code i} reaches, for opening its nested
   * draft. Built when the first binding is made from the chain.
   */
  record Route(int[] indices, RecordShape<?>[] shapes) {}

  private @Nullable Route route;

  Route route() {
    Route r = route;
    if (r == null) {
      ComponentLens<?, ?>[] links = flat().links();
      int[] indices = new int[size];
      RecordShape<?>[] shapes = new RecordShape<?>[size - 1];
      for (int i = 0; i < size; i++) {
        indices[i] = links[i].index();
        if (i > 0) {
          shapes[i - 1] = links[i].shape();
        }
      }
      r = new Route(indices, shapes);
      route = r; // racy but safe, as for flat
    }
    return r;
  }

  /**
   * Whether the chain reaches a value from {@code draft}, checked without opening nested drafts: a
   * binding stopped by a guard must not copy the records above the guard.
   */
  boolean reaches(Draft draft) {
    Flat f = flat();
    Draft current = draft;
    @Nullable Object value = null;
    boolean inDraft = true;
    for (int i = 0; i < size; i++) {
      ComponentLens<?, ?> link = f.links()[i];
      if (inDraft) {
        Draft child = link.child(current);
        if (child != null) {
          current = child; // an open draft means a non-null value
          continue;
        }
        value = link.takeUntyped(current);
        inDraft = false;
      } else {
        value = link.getUntyped(value);
      }
      if (value == null && f.guarded()[i]) {
        return false;
      }
    }
    return true;
  }

  /** A binding that applies {@code f} to the value at the end of the chain. */
  Binding<S> bind(UnaryOperator<C> f) {
    return new Binding.Component<>(this, f, false, null);
  }

  /**
   * A binding that sets the end of the chain to {@code value}. Unlike {@link #bind}, it never
   * needs the old value, so a draft open for it is dropped rather than built.
   */
  Binding<S> bindConstant(C value) {
    return new Binding.Component<>(this, _ -> value, true, value);
  }
}
