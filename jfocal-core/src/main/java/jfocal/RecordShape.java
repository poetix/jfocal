package jfocal;

import org.jspecify.annotations.Nullable;

/**
 * How {@link Updater} takes a record apart and puts it back together: its components as an array,
 * in canonical constructor order, and the constructor call that builds a record from such an
 * array.
 *
 * <p>An update reads each record it changes into an array once, writes bindings into the array by
 * index, and builds the record once. Only {@code read} and {@code build} are calls to the
 * record's own code; everything between them is array access. They are abstract methods rather
 * than functions because a virtual call is cheaper than an interface call where, as here, one
 * call site sees many records.
 *
 * <p>Generated companions make these; there is little reason to make one by hand.
 *
 * @param <S> the record type
 */
public abstract class RecordShape<S> {
  private final Class<?> type;

  /** @param type the record class; for a generic record, its raw class literal */
  protected RecordShape(Class<?> type) {
    this.type = type;
  }

  /** The record's components, in canonical constructor order. */
  protected abstract @Nullable Object[] read(S source);

  /** Calls the canonical constructor with the components in {@code values}. */
  protected abstract S build(@Nullable Object[] values);

  final Class<?> type() {
    return type;
  }

  final Draft open(S source) {
    return new Draft(this, read(source));
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  final Draft openUntyped(@Nullable Object source) {
    return open((S) source);
  }
}
