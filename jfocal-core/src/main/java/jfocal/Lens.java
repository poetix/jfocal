package jfocal;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * An optic that focuses on exactly one value of type {@code A} inside a value of type {@code S}.
 *
 * <p>Laws:
 *
 * <ul>
 *   <li>get-set: {@code set(s, get(s))} equals {@code s};
 *   <li>set-get: {@code get(set(s, a))} equals {@code a};
 *   <li>set-set: {@code set(set(s, a), b)} equals {@code set(s, b)}.
 * </ul>
 *
 * <p>A generated lens for a record component builds the new record with its canonical
 * constructor. If that constructor normalises its arguments, set-get does not hold.
 *
 * @param <S> the source type
 * @param <A> the focus type; may be nullable
 */
public interface Lens<S, A extends @Nullable Object> extends Affine<S, A> {

  /** Returns the focus. */
  A get(S source);

  @Override
  S set(S source, A value);

  /** {@inheritDoc} Returns {@code source} itself if {@code f} returns the focus unchanged. */
  @Override
  default S modify(S source, UnaryOperator<A> f) {
    A old = get(source);
    A updated = f.apply(old);
    return updated == old ? source : set(source, updated);
  }

  /** {@inheritDoc} Empty only when the focus is null. */
  @Override
  default Optional<A> find(S source) {
    return Optional.ofNullable(get(source));
  }

  @Override
  default void forEach(S source, Consumer<? super A> action) {
    action.accept(get(source));
  }

  /** Composes this lens with {@code next}; the result is a lens. */
  default <B extends @Nullable Object> Lens<S, B> then(Lens<A, B> next) {
    Lens<S, A> outer = this;
    return Lens.from(s -> next.get(outer.get(s)), (s, b) -> outer.modify(s, a -> next.set(a, b)));
  }

  /** Builds a lens from a getter and a setter. */
  static <S, A extends @Nullable Object> Lens<S, A> from(
      Function<S, A> get, BiFunction<S, A, S> set) {
    return new Lens<>() {
      @Override
      public A get(S source) {
        return get.apply(source);
      }

      @Override
      public S set(S source, A value) {
        return set.apply(source, value);
      }
    };
  }

  /** The lens whose focus is the whole source. */
  static <S> Lens<S, S> identity() {
    return Lens.from(s -> s, (_, s) -> s);
  }
}
