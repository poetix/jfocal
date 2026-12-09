package jfocal;

import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * A value bound to an optic: an update waiting for a source to apply to.
 *
 * <p>Make one with {@link Traversal#of(Object) optic.of(value)}, or with a generated companion's
 * one-argument component method, and apply it with an {@link Updater}:
 *
 * <pre>{@code
 * Person moved = Person_.update(person).with(
 *     Person_.address(newAddress),
 *     Person_.age(42),
 *     Person_.address().city().of(city));
 * }</pre>
 *
 * <p>A binding to one of a record's own components ({@link Component}) knows which constructor
 * argument it fills; see {@link Updater} for how that is used.
 *
 * @param <S> the type the binding updates
 */
public sealed interface Binding<S> permits Binding.Modify, Binding.Component {

  /** Returns a copy of {@code source} with this binding applied. */
  S applyTo(S source);

  /** A binding applied by a function. */
  record Modify<S>(UnaryOperator<S> update) implements Binding<S> {
    @Override
    public S applyTo(S source) {
      return update.apply(source);
    }
  }

  /**
   * A binding to one record component: it can write its value into the record's draft.
   *
   * @param <D> the draft type of the record's companion
   * @param <A> the component type
   */
  final class Component<S, D, A extends @Nullable Object> implements Binding<S> {
    private final Lens<S, A> lens;
    final Class<D> draftType;
    private final BiConsumer<D, A> put;
    private final A value;

    Component(Lens<S, A> lens, Class<D> draftType, BiConsumer<D, A> put, A value) {
      this.lens = lens;
      this.draftType = draftType;
      this.put = put;
      this.value = value;
    }

    /** The bound value. */
    public A value() {
      return value;
    }

    @Override
    public S applyTo(S source) {
      return lens.set(source, value);
    }

    void writeTo(Object draft) {
      put.accept(draftType.cast(draft), value);
    }
  }
}
