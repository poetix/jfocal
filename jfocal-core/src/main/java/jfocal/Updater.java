package jfocal;

import java.util.function.Function;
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
   * An updater that combines component bindings for {@code draftType} into one constructor call.
   * Generated companions call this.
   *
   * @param draftType the companion's draft class: one mutable field per record component
   * @param open makes a draft holding a record's components
   * @param close builds a record from a draft, with the canonical constructor
   */
  public static <S, D> Updater<S> drafted(
      S source, Class<D> draftType, Function<S, D> open, Function<D, S> close) {
    return new Updater<>(source, (s, bindings) -> drafted(s, draftType, open, close, bindings));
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

  private static <S, D> S drafted(
      S source, Class<D> draftType, Function<S, D> open, Function<D, S> close, Binding<S>[] bindings) {
    S current = source;
    @Nullable D draft = null;
    for (Binding<S> b : bindings) {
      if (b instanceof Binding.Component<S, ?, ?> c && c.draftType == draftType) {
        if (draft == null) {
          draft = open.apply(current);
        }
        c.writeTo(draft);
      } else {
        if (draft != null) {
          current = close.apply(draft);
          draft = null;
        }
        current = b.applyTo(current);
      }
    }
    return draft == null ? current : close.apply(draft);
  }
}
