package jfocal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * An optic that focuses on zero or more values of type {@code A} inside a value of type {@code S}.
 *
 * <p>Laws, for any {@code s}:
 *
 * <ul>
 *   <li>{@code modify(s, a -> a)} equals {@code s};
 *   <li>{@code modify(modify(s, f), g)} equals {@code modify(s, f.andThen(g))}.
 * </ul>
 *
 * @param <S> the source type
 * @param <A> the focus type; may be nullable
 */
public interface Traversal<S, A extends @Nullable Object> {

  /** Returns a copy of {@code source} with {@code f} applied to every focus. */
  S modify(S source, UnaryOperator<A> f);

  /** Passes every focus in {@code source} to {@code action}, in order. */
  void forEach(S source, Consumer<? super A> action);

  /** Returns a copy of {@code source} with every focus replaced by {@code value}. */
  default S set(S source, A value) {
    return modify(source, _ -> value);
  }

  /**
   * Binds {@code value} to this optic: the result sets every focus to {@code value} when applied.
   * See {@link Binding}.
   */
  default Binding<S> of(A value) {
    return new Binding.Modify<>(s -> set(s, value));
  }

  /**
   * Binds {@code f} to this optic: the result applies {@code f} to every focus when applied. The
   * function version of {@link #of}. See {@link Binding}.
   */
  default Binding<S> modified(UnaryOperator<A> f) {
    return new Binding.Modify<>(s -> modify(s, f));
  }

  /** Returns the foci of {@code source} as an unmodifiable list, which may contain nulls. */
  default List<A> toList(S source) {
    List<A> out = new ArrayList<>();
    forEach(source, out::add);
    return Collections.unmodifiableList(out);
  }

  /** Returns the foci of {@code source} as a stream. */
  default Stream<A> stream(S source) {
    return toList(source).stream();
  }

  /** Composes this traversal with {@code next}, which is applied to every focus of this one. */
  default <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
    Traversal<S, A> outer = this;
    return Traversal.from(
        (s, f) -> outer.modify(s, a -> next.modify(a, f)),
        (s, k) -> outer.forEach(s, a -> next.forEach(a, k)));
  }

  /** Builds a traversal from its two operations. */
  static <S, A extends @Nullable Object> Traversal<S, A> from(
      BiFunction<S, UnaryOperator<A>, S> modify, BiConsumer<S, Consumer<? super A>> forEach) {
    return new Traversal<>() {
      @Override
      public S modify(S source, UnaryOperator<A> f) {
        return modify.apply(source, f);
      }

      @Override
      public void forEach(S source, Consumer<? super A> action) {
        forEach.accept(source, action);
      }
    };
  }
}
