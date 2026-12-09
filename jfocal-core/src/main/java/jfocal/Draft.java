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
  private final int components;

  /** Nested drafts by component index; allocated when the first is opened. */
  private @Nullable Draft<?> @Nullable [] children;

  /** For a nested draft: the component lens that writes it back into its parent. */
  private @Nullable ComponentLens<?, ?, ?> slot;

  /** @param components the number of record components */
  protected Draft(int components) {
    this.components = components;
  }

  /** Builds the record: settles nested drafts, then calls the canonical constructor. */
  public final S build() {
    if (children != null) {
      for (int i = 0; i < components; i++) {
        settle(i);
      }
    }
    return construct();
  }

  /** Calls the canonical constructor with the current component values. */
  protected abstract S construct();

  /** The nested draft open for component {@code index}, if any. */
  final @Nullable Draft<?> child(int index) {
    return children == null ? null : children[index];
  }

  /** Records a nested draft for component {@code index}, which {@code slot} writes back. */
  final void adopt(int index, Draft<?> child, ComponentLens<?, ?, ?> slot) {
    if (children == null) {
      children = new Draft<?>[components];
    }
    children[index] = child;
    child.slot = slot;
  }

  /** Builds the nested draft for component {@code index}, if one is open, into the field. */
  @SuppressWarnings("NullAway") // slot is set on every adopted draft
  final void settle(int index) {
    Draft<?> child = child(index);
    if (child != null) {
      children[index] = null;
      child.slot.putUntyped(this, child.build());
    }
  }

  /** Drops any nested draft for component {@code index}: the field is about to be replaced. */
  final void discard(int index) {
    if (children != null) {
      children[index] = null;
    }
  }
}
