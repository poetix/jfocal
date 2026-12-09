package jfocal.path;

import java.util.Optional;
import java.util.function.UnaryOperator;
import jfocal.Binding;
import jfocal.Prism;
import org.jspecify.annotations.Nullable;

/**
 * Base class for prism paths: a prism that also has navigation methods.
 *
 * @param <S> the source type
 * @param <A> the focus type
 */
public abstract class PrismPath<S, A extends @Nullable Object> implements Prism<S, A> {
  /** The prism this path delegates to. */
  protected final Prism<S, A> optic;

  /** Wraps {@code optic}. */
  protected PrismPath(Prism<S, A> optic) {
    this.optic = optic;
  }

  @Override
  public final Optional<A> match(S source) {
    return optic.match(source);
  }

  @Override
  public final S build(A value) {
    return optic.build(value);
  }

  /** Delegates, so a path over a component lens still makes component bindings. */
  @Override
  public final Binding<S> of(A value) {
    return optic.of(value);
  }

  /** Delegates, so a path over a component lens still makes component bindings. */
  @Override
  public final Binding<S> modified(UnaryOperator<A> f) {
    return optic.modified(f);
  }

  /** Delegates, so composing keeps what the wrapped optic knows, such as its root component. */
  @Override
  public final <B extends @Nullable Object> jfocal.Prism<S, B> then(jfocal.Prism<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }

  /** Delegates, so composing keeps what the wrapped optic knows, such as its root component. */
  @Override
  public final <B extends @Nullable Object> jfocal.Affine<S, B> then(jfocal.Affine<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }

  /** Delegates, so composing keeps what the wrapped optic knows, such as its root component. */
  @Override
  public final <B extends @Nullable Object> jfocal.Traversal<S, B> then(jfocal.Traversal<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }
}
