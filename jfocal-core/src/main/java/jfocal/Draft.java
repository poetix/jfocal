package jfocal;

import org.jspecify.annotations.Nullable;

/**
 * Base class for the drafts in generated companions: a mutable copy of one record's components,
 * used by {@link Updater} to apply many bindings with one constructor call.
 *
 * <p>A component that is itself a drafted record can hold a nested draft, opened when a binding
 * reaches through it. Nested drafts are built, innermost first, when the draft that holds them is
 * built or when a binding needs the component's value.
 *
 * @param <S> the record type
 */
public abstract class Draft<S> {
  private final @Nullable Draft<?>[] children;
  private final @Nullable Runnable[] settlers;

  /** @param components the number of record components */
  protected Draft(int components) {
    this.children = new Draft<?>[components];
    this.settlers = new Runnable[components];
  }

  /** Builds the record: settles nested drafts, then calls the canonical constructor. */
  public final S build() {
    for (int i = 0; i < children.length; i++) {
      settle(i);
    }
    return construct();
  }

  /** Calls the canonical constructor with the current component values. */
  protected abstract S construct();

  /** The nested draft open for component {@code index}, if any. */
  final @Nullable Draft<?> child(int index) {
    return children[index];
  }

  /** Records a nested draft for component {@code index}; {@code settle} writes it back. */
  final void adopt(int index, Draft<?> child, Runnable settle) {
    children[index] = child;
    settlers[index] = settle;
  }

  /** Builds the nested draft for component {@code index}, if one is open, into the field. */
  final void settle(int index) {
    Runnable settle = settlers[index];
    if (settle != null) {
      children[index] = null;
      settlers[index] = null;
      settle.run();
    }
  }

  /** Drops any nested draft for component {@code index}: the field is about to be replaced. */
  final void discard(int index) {
    children[index] = null;
    settlers[index] = null;
  }
}
