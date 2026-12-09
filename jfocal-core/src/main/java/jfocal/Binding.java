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
    private final @Nullable Object value;

    // the chain's route, copied here so a write touches only this object and the draft
    private final Class<?> recordType;
    private final boolean guarded;
    private final int[] indices;
    private final RecordShape<?>[] shapes;

    /**
     * @param constant whether {@code update} ignores the old value and returns {@code value}; a
     *     draft open for the component is then dropped rather than built
     */
    Component(
        Chain<S, C> chain, UnaryOperator<C> update, boolean constant, @Nullable Object value) {
      this.chain = chain;
      this.update = update;
      this.constant = constant;
      this.value = value;
      this.recordType = chain.recordType();
      this.guarded = chain.guarded();
      Chain.Route route = chain.route();
      this.indices = route.indices();
      this.shapes = route.shapes();
    }

    @Override
    public S applyTo(S source) {
      return chain.modify(source, update);
    }

    Class<?> recordType() {
      return recordType;
    }

    /**
     * Applies the binding to {@code draft}, opening nested drafts down the chain. Guards are
     * checked first, without opening drafts, so a binding stopped by a guard copies nothing.
     */
    @SuppressWarnings({"unchecked", "NullAway"})
    void writeTo(Draft draft) {
      if (guarded && !chain.reaches(draft)) {
        return;
      }
      Draft d = draft;
      int last = indices.length - 1;
      for (int i = 0; i < last; i++) {
        d = d.descend(indices[i], shapes[i]);
      }
      int k = indices[last];
      d.put(k, constant ? value : update.apply((C) d.settled(k)));
    }
  }
}
