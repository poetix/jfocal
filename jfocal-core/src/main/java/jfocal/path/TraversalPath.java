package jfocal.path;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import jfocal.Binding;
import jfocal.Traversal;
import org.jspecify.annotations.Nullable;

/**
 * Base class for traversal paths: a traversal that also has navigation methods.
 *
 * @param <S> the source type
 * @param <A> the focus type
 */
public abstract class TraversalPath<S, A extends @Nullable Object> implements Traversal<S, A> {
  /** The traversal this path delegates to. */
  protected final Traversal<S, A> optic;

  /** Wraps {@code optic}. */
  protected TraversalPath(Traversal<S, A> optic) {
    this.optic = optic;
  }

  @Override
  public final S modify(S source, UnaryOperator<A> f) {
    return optic.modify(source, f);
  }

  @Override
  public final void forEach(S source, Consumer<? super A> action) {
    optic.forEach(source, action);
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
  public final <B extends @Nullable Object> jfocal.Traversal<S, B> then(jfocal.Traversal<A, B> next) {
    return optic.then(Unwrap.optic(next));
  }
}
