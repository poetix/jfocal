package jfocal;

import org.jspecify.annotations.Nullable;

/**
 * Applies {@link Binding bindings} to a value. Generated companions return one from {@code
 * update}:
 *
 * <pre>{@code
 * Person moved = Person_.update(person).with(Person_.address(newAddress), Person_.age(42));
 * }</pre>
 *
 * <p>Bindings apply left to right. For a record whose companion has a draft (any non-generic
 * record), {@code with} copies the record's components into the draft, applies each binding to its
 * component there, and builds the record with a single constructor call. That covers every binding
 * made from a generated path, however deep, because those optics remember the component they start
 * at (see {@link ComponentLens}).
 *
 * <p>A binding from any other optic, such as a hand-written lens over the whole record, needs a
 * real record: the draft is built, the binding applied, and a new draft opened from the result.
 *
 * <p>The result is the same as applying the bindings one at a time, provided the record's
 * constructor does not normalise its arguments.
 *
 * @param <S> the type being updated
 */
public final class Updater<S> {
  private final S source;
  private final Applier<S> applier;

  private interface Applier<S> {
    S apply(S source, Binding<S>[] bindings);
  }

  private Updater(S source, Applier<S> applier) {
    this.source = source;
    this.applier = applier;
  }

  /** An updater that applies each binding in turn. */
  public static <S> Updater<S> of(S source) {
    return new Updater<>(source, Updater::oneByOne);
  }

  /**
   * An updater that applies component bindings through a draft of {@code source}, building the
   * record once. Generated companions call this.
   *
   * @param shape reads and builds the record as an array of components
   */
  public static <S> Updater<S> drafted(S source, RecordShape<S> shape) {
    return new Updater<>(source, (s, bindings) -> drafted(s, shape, bindings));
  }

  /** Returns a copy of the source with {@code bindings} applied, left to right. */
  @SafeVarargs
  public final S with(Binding<S>... bindings) {
    return applier.apply(source, bindings);
  }

  private static <S> S oneByOne(S source, Binding<S>[] bindings) {
    S current = source;
    for (Binding<S> b : bindings) {
      current = b.applyTo(current);
    }
    return current;
  }

  @SuppressWarnings("unchecked") // a draft of shape builds an S
  private static <S> S drafted(S source, RecordShape<S> shape, Binding<S>[] bindings) {
    S current = source;
    @Nullable Draft draft = null;
    for (int i = 0; i < bindings.length; i++) {
      Binding<S> b = bindings[i];
      if (joins(b, shape)) {
        if (draft == null) {
          if (i + 1 == bindings.length || !joins(bindings[i + 1], shape)) {
            // a run of one: a plain copy builds the same records, without a draft's overhead
            current = b.applyTo(current);
            continue;
          }
          draft = shape.open(current);
        }
        ((Binding.Component<S, ?>) b).writeTo(draft);
      } else {
        if (draft != null) {
          current = (S) draft.build();
          draft = null;
        }
        current = b.applyTo(current);
      }
    }
    return draft == null ? current : (S) draft.build();
  }

  /** Whether {@code b} writes to a draft of {@code shape}. */
  private static boolean joins(Binding<?> b, RecordShape<?> shape) {
    return b instanceof Binding.Component<?, ?> c && c.recordType() == shape.type();
  }
}
