package jfocal;

import org.jspecify.annotations.Nullable;

/**
 * A record being updated: its components in an array, as {@link RecordShape} read them.
 *
 * <p>A component that is itself a drafted record can hold a nested draft, opened when a binding
 * reaches through it. The nested draft sits in the component's slot of the array until it is
 * built, innermost first, when the draft that holds it is built or when a binding needs the
 * component's value. No component value can be a {@code Draft}: the class is not visible outside
 * this package and its instances never leave it.
 */
final class Draft {
  private final RecordShape<?> shape;
  private final @Nullable Object[] values;
  private boolean nested;

  Draft(RecordShape<?> shape, @Nullable Object[] values) {
    this.shape = shape;
    this.values = values;
  }

  /** Builds the record: builds nested drafts into their slots, then calls the constructor. */
  Object build() {
    if (nested) {
      for (int i = 0; i < values.length; i++) {
        if (values[i] instanceof Draft child) {
          values[i] = child.build();
        }
      }
    }
    return shape.build(values);
  }

  /** The nested draft open for component {@code index}, if any. */
  @Nullable Draft child(int index) {
    return values[index] instanceof Draft child ? child : null;
  }

  /** Component {@code index}, which has no nested draft open. */
  @Nullable Object value(int index) {
    return values[index];
  }

  /** The nested draft for component {@code index}, opened with {@code shape} if not open. */
  Draft descend(int index, RecordShape<?> shape) {
    if (values[index] instanceof Draft child) {
      return child;
    }
    Draft child = shape.openUntyped(values[index]);
    values[index] = child;
    nested = true;
    return child;
  }

  /** Component {@code index}, with any nested draft for it built first. */
  @Nullable Object settled(int index) {
    if (values[index] instanceof Draft child) {
      values[index] = child.build();
    }
    return values[index];
  }

  /** Replaces component {@code index}, dropping any nested draft for it. */
  void put(int index, @Nullable Object value) {
    values[index] = value;
  }
}
