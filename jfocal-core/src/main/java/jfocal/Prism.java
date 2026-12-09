package jfocal;

import java.util.Optional;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * An optic that focuses on one case of a sum type: a value of type {@code S} may or may not be an
 * {@code A}, and every {@code A} can be turned back into an {@code S}.
 *
 * <p>Generated prisms target the permitted subtypes of a sealed type, where {@link #build} is an
 * upcast.
 *
 * <p>Laws:
 *
 * <ul>
 *   <li>{@code match(build(a))} is {@code Optional.of(a)};
 *   <li>if {@code match(s)} is {@code Optional.of(a)}, then {@code build(a)} equals {@code s}.
 * </ul>
 *
 * @param <S> the source type
 * @param <A> the focus type
 */
public interface Prism<S, A extends @Nullable Object> extends Affine<S, A> {

  /** Returns the focus if {@code source} is the case this prism targets. */
  Optional<A> match(S source);

  /** Builds a source from a focus. */
  S build(A value);

  @Override
  default Optional<A> find(S source) {
    return match(source);
  }

  /** {@inheritDoc} Unchanged if {@code source} is not the targeted case. */
  @Override
  default S set(S source, A value) {
    return match(source).isPresent() ? build(value) : source;
  }

  /** Composes this prism with {@code next}; the result is a prism. */
  default <B extends @Nullable Object> Prism<S, B> then(Prism<A, B> next) {
    Prism<S, A> outer = this;
    return Prism.from(s -> outer.match(s).flatMap(next::match), b -> outer.build(next.build(b)));
  }

  /** Builds a prism from a matcher and a builder. */
  static <S, A extends @Nullable Object> Prism<S, A> from(
      Function<S, Optional<A>> match, Function<A, S> build) {
    return new Prism<>() {
      @Override
      public Optional<A> match(S source) {
        return match.apply(source);
      }

      @Override
      public S build(A value) {
        return build.apply(value);
      }
    };
  }

  /** The prism from {@code S} to its subtype {@code A}. */
  static <S, A extends S> Prism<S, A> ofType(Class<A> type) {
    return Prism.from(
        s -> type.isInstance(s) ? Optional.of(type.cast(s)) : Optional.empty(), a -> a);
  }
}
