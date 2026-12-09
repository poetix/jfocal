package jfocal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Optics for nullable values and the standard collections.
 *
 * <p>Collections built by these optics are unmodifiable and keep iteration order. Lists and maps
 * may hold nulls when their element type is nullable. When nothing changes (every function returns
 * the very object it was given), the source collection itself is returned, not a copy.
 */
public final class Optics {
  private Optics() {}

  /**
   * Narrows an optic with a nullable focus to one that skips null foci.
   *
   * <p>The result has a focus only where {@code optic} has a non-null one, and {@code set} leaves
   * the source unchanged where the focus is null.
   */
  public static <S, A> Affine<S, A> nonNull(Affine<S, @Nullable A> optic) {
    if (optic instanceof Rooted.Narrowing rooted) {
      @SuppressWarnings("unchecked")
      Affine<S, A> narrowed = (Affine<S, A>) rooted.narrowed();
      return narrowed;
    }
    return Affine.from(
        s -> {
          @Nullable A a = optic.find(s).orElse(null);
          return a == null ? Optional.empty() : Optional.of(a);
        },
        optic::set);
  }

  /** Narrows a traversal with nullable foci to one that skips null foci. */
  public static <S, A> Traversal<S, A> nonNull(Traversal<S, @Nullable A> optic) {
    if (optic instanceof Rooted.Narrowing rooted) {
      @SuppressWarnings("unchecked")
      Traversal<S, A> narrowed = (Traversal<S, A>) rooted.narrowed();
      return narrowed;
    }
    return Traversal.from(
        (s, f) -> optic.modify(s, a -> a == null ? null : f.apply(a)),
        (s, k) ->
            optic.forEach(
                s,
                a -> {
                  if (a != null) {
                    k.accept(a);
                  }
                }));
  }

  /** Traverses every element of a list. */
  public static <E extends @Nullable Object> Traversal<List<E>, E> listEach() {
    return Traversal.from(
        (list, f) -> {
          List<E> out = new ArrayList<>(list.size());
          boolean changed = false;
          for (E e : list) {
            E updated = f.apply(e);
            changed |= updated != e;
            out.add(updated);
          }
          return changed ? Collections.unmodifiableList(out) : list;
        },
        (list, k) -> list.forEach(k));
  }

  /** Focuses on the element at {@code index}, if the list has one. */
  public static <E extends @Nullable Object> Affine<List<E>, E> listAt(int index) {
    return Affine.from(
        list ->
            index >= 0 && index < list.size()
                ? Optional.ofNullable(list.get(index))
                : Optional.empty(),
        (list, e) -> {
          if (list.get(index) == e) {
            return list;
          }
          List<E> out = new ArrayList<>(list);
          out.set(index, e);
          return Collections.unmodifiableList(out);
        });
  }

  /**
   * Traverses every element of a set.
   *
   * <p>If {@code modify} maps two elements to equal values the result has fewer elements, so the
   * traversal laws hold only for functions that are injective on the set.
   */
  public static <E extends @Nullable Object> Traversal<Set<E>, E> setEach() {
    return Traversal.from(
        (set, f) -> {
          Set<E> out = new LinkedHashSet<>();
          boolean changed = false;
          for (E e : set) {
            E updated = f.apply(e);
            changed |= updated != e;
            out.add(updated);
          }
          return changed ? Collections.unmodifiableSet(out) : set;
        },
        (set, k) -> set.forEach(k));
  }

  /** Traverses every value of a map. */
  public static <K, V extends @Nullable Object> Traversal<Map<K, V>, V> mapEach() {
    return Traversal.from(
        (map, f) -> {
          Map<K, V> out = new LinkedHashMap<>();
          boolean[] changed = {false};
          map.forEach(
              (k, v) -> {
                V updated = f.apply(v);
                changed[0] |= updated != v;
                out.put(k, updated);
              });
          return changed[0] ? Collections.unmodifiableMap(out) : map;
        },
        (map, k) -> map.values().forEach(k));
  }

  /** Focuses on the value for {@code key}, if the map has one and it is not null. */
  public static <K, V extends @Nullable Object> Affine<Map<K, V>, V> mapAt(K key) {
    return Affine.from(
        map -> Optional.ofNullable(map.get(key)),
        (map, v) -> {
          if (map.get(key) == v) {
            return map;
          }
          Map<K, V> out = new LinkedHashMap<>(map);
          out.put(key, v);
          return Collections.unmodifiableMap(out);
        });
  }
}
