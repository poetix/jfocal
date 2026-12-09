package jfocal;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * An optic that focuses on at most one value of type {@code A} inside a value of type {@code S}.
 *
 * <p>Also known as an optional optic; it is not called {@code Optional} here to avoid confusion
 * with {@link java.util.Optional}. When the focus is absent, {@link #set} and {@link #modify}
 * return the source unchanged.
 *
 * <p>Laws, in addition to those of {@link Traversal}:
 *
 * <ul>
 *   <li>if {@code find(s)} is {@code Optional.of(a)}, then {@code set(s, a)} equals {@code s};
 *   <li>if {@code find(s)} is present, then {@code find(set(s, b))} is {@code Optional.of(b)}.
 * </ul>
 *
 * @param <S> the source type
 * @param <A> the focus type; may be nullable
 */
public interface Affine<S, A extends @Nullable Object> extends Traversal<S, A> {

  /**
   * Returns the focus, or empty if there is none.
   *
   * <p>If {@code A} is nullable and the focus is present but null, the result is also empty.
   * Use {@link Lens#get} to tell the two apart.
   */
  Optional<A> find(S source);

  @Override
  S set(S source, A value);

  /** {@inheritDoc} Returns {@code source} itself if {@code f} returns the focus unchanged. */
  @Override
  default S modify(S source, UnaryOperator<A> f) {
    return find(source)
        .map(
            a -> {
              A updated = f.apply(a);
              return updated == a ? source : set(source, updated);
            })
        .orElse(source);
  }

  @Override
  default void forEach(S source, Consumer<? super A> action) {
    find(source).ifPresent(action);
  }

  /** Returns {@code true} if {@code source} has a focus. */
  default boolean matches(S source) {
    return find(source).isPresent();
  }

  /** Composes this optic with {@code next}; the result is affine. */
  default <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
    Affine<S, A> outer = this;
    // Not Affine.from: its set is skipped where find is empty, which includes a present but null
    // focus of next. Here set and modify go through outer.modify, which skips only absent foci.
    return new Affine<>() {
      @Override
      public Optional<B> find(S source) {
        return outer.find(source).flatMap(next::find);
      }

      @Override
      public S set(S source, B value) {
        return outer.modify(source, a -> next.set(a, value));
      }

      @Override
      public S modify(S source, UnaryOperator<B> f) {
        return outer.modify(source, a -> next.modify(a, f));
      }
    };
  }

  /** Builds an affine optic from a partial getter and a setter. */
  static <S, A extends @Nullable Object> Affine<S, A> from(
      Function<S, Optional<A>> find, BiFunction<S, A, S> set) {
    return new Affine<>() {
      @Override
      public Optional<A> find(S source) {
        return find.apply(source);
      }

      @Override
      public S set(S source, A value) {
        return find.apply(source).isPresent() ? set.apply(source, value) : source;
      }
    };
  }
}
