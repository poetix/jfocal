package jfocal.path;

import java.util.Optional;
import java.util.function.UnaryOperator;
import jfocal.Binding;
import jfocal.Affine;
import org.jspecify.annotations.Nullable;

/**
 * Base class for affine paths: an affine optic that also has navigation methods.
 *
 * @param <S> the source type
 * @param <A> the focus type
 */
public abstract class AffinePath<S, A extends @Nullable Object> implements Affine<S, A> {
  /** The optic this path delegates to. */
  protected final Affine<S, A> optic;

  /** Wraps {@code optic}. */
  protected AffinePath(Affine<S, A> optic) {
    this.optic = optic;
  }

  @Override
  public final Optional<A> find(S source) {
    return optic.find(source);
  }

  @Override
  public final S set(S source, A value) {
    return optic.set(source, value);
  }

  @Override
  public final S modify(S source, UnaryOperator<A> f) {
    return optic.modify(source, f);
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
  public final <B extends @Nullable Object> jfocal.Affine<S, B> then(jfocal.Affine<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }

  /** Delegates, so composing keeps what the wrapped optic knows, such as its root component. */
  @Override
  public final <B extends @Nullable Object> jfocal.Traversal<S, B> then(jfocal.Traversal<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }
}
