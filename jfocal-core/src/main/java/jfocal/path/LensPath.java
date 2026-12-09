package jfocal.path;

import java.util.function.UnaryOperator;
import jfocal.Binding;
import jfocal.Lens;
import org.jspecify.annotations.Nullable;

/**
 * Base class for lens paths: a lens that also has navigation methods.
 *
 * @param <S> the source type
 * @param <A> the focus type
 */
public abstract class LensPath<S, A extends @Nullable Object> implements Lens<S, A> {
  /** The lens this path delegates to. */
  protected final Lens<S, A> optic;

  /** Wraps {@code optic}. */
  protected LensPath(Lens<S, A> optic) {
    this.optic = optic;
  }

  @Override
  public final A get(S source) {
    return optic.get(source);
  }

  @Override
  public final S set(S source, A value) {
    return optic.set(source, value);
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
  public final <B extends @Nullable Object> jfocal.Lens<S, B> then(jfocal.Lens<A, B> next) {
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
