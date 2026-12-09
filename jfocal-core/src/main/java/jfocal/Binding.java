package jfocal;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * A value or function bound to an optic: an update waiting for a source to apply to.
 *
 * <p>Make one with {@link Traversal#of(Object) optic.of(value)}, {@link Traversal#modified
 * optic.modified(f)}, or a generated companion's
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
   * A binding to one record component: a function from the component's old value to its new one.
   * Made by a {@link ComponentLens} or by any optic composed from one, so a deep path's binding
   * updates the component it starts at. An {@link Updater} applies it to the record's draft,
   * where earlier bindings are visible to it.
   *
   * @param <D> the draft type of the record's companion
   * @param <A> the component type
   */
  final class Component<S, D, A extends @Nullable Object> implements Binding<S> {
    private final Lens<S, A> lens;
    final Class<D> draftType;
    private final Function<D, A> take;
    private final BiConsumer<D, A> put;
    private final UnaryOperator<A> update;

    Component(
        Lens<S, A> lens,
        Class<D> draftType,
        Function<D, A> take,
        BiConsumer<D, A> put,
        UnaryOperator<A> update) {
      this.lens = lens;
      this.draftType = draftType;
      this.take = take;
      this.put = put;
      this.update = update;
    }

    @Override
    public S applyTo(S source) {
      return lens.modify(source, update);
    }

    void writeTo(Object draft) {
      D d = draftType.cast(draft);
      put.accept(d, update.apply(take.apply(d)));
    }
  }
}
