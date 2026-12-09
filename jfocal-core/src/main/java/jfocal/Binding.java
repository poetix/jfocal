package jfocal;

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
   * A binding that updates the value at the end of a chain of record components, such as {@code
   * address → city → name}. Made by a {@link ComponentLens} or by any optic composed from one. An
   * {@link Updater} applies it to the root record's draft, opening nested drafts along the chain,
   * where earlier bindings are visible to it.
   *
   * @param <C> the type at the end of the chain
   */
  final class Component<S, C extends @Nullable Object> implements Binding<S> {
    private final Chain<S, C> chain;
    private final UnaryOperator<C> update;
    private final boolean constant;

    Component(Chain<S, C> chain, UnaryOperator<C> update, boolean constant) {
      this.chain = chain;
      this.update = update;
      this.constant = constant;
    }

    @Override
    public S applyTo(S source) {
      return chain.modify(source, update);
    }

    Class<?> draftType() {
      return chain.draftType();
    }

    void writeTo(Draft<?> draft) {
      chain.write(draft, update, constant);
    }
  }
}
