package jfocal;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Optics that start at a record component: a {@link ComponentLens} (the root) followed by any
 * optic from the component (the rest).
 *
 * <p>Composing keeps the root, so a binding made from a rooted optic is still a {@link
 * Binding.Component}: "update this component with this function". An {@link Updater} applies it to
 * the record's draft, however deep the path goes, and the record is built once.
 *
 * <p>{@link ComponentLens#then} creates these; generated paths compose through it.
 */
final class Rooted {
  private Rooted() {}

  /** A rooted optic that can narrow a nullable focus without losing its root. */
  interface Narrowing {
    /** {@link Optics#nonNull} of this optic, still rooted. */
    Traversal<?, ?> narrowed();
  }

  /** The affine optic from a nullable value to the value, if it is not null. */
  @SuppressWarnings({"unchecked", "NullAway"})
  static <C extends @Nullable Object, A> Affine<C, A> present() {
    return Affine.from(c -> c == null ? Optional.empty() : Optional.of((A) c), (c, a) -> (C) a);
  }

  static final class RootedLens<S, D, C extends @Nullable Object, A extends @Nullable Object>
      implements Lens<S, A>, Narrowing {
    private final ComponentLens<S, D, C> root;
    private final Lens<C, A> rest;

    RootedLens(ComponentLens<S, D, C> root, Lens<C, A> rest) {
      this.root = root;
      this.rest = rest;
    }

    @Override
    public A get(S source) {
      return rest.get(root.get(source));
    }

    @Override
    public S set(S source, A value) {
      return root.modify(source, c -> rest.set(c, value));
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return root.modify(source, c -> rest.modify(c, f));
    }

    @Override
    public Binding<S> of(A value) {
      return root.bind(c -> rest.set(c, value));
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return root.bind(c -> rest.modify(c, f));
    }

    @Override
    public <B extends @Nullable Object> Lens<S, B> then(Lens<A, B> next) {
      return new RootedLens<>(root, rest.then(next));
    }

    @Override
    public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
      return new RootedAffine<>(root, rest.then(next));
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return new RootedTraversal<>(root, rest.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return new RootedAffine<>(root, rest.then(Rooted.<A, Object>present()));
    }
  }

  static final class RootedAffine<S, D, C extends @Nullable Object, A extends @Nullable Object>
      implements Affine<S, A>, Narrowing {
    private final ComponentLens<S, D, C> root;
    private final Affine<C, A> rest;

    RootedAffine(ComponentLens<S, D, C> root, Affine<C, A> rest) {
      this.root = root;
      this.rest = rest;
    }

    @Override
    public Optional<A> find(S source) {
      return rest.find(root.get(source));
    }

    @Override
    public S set(S source, A value) {
      return root.modify(source, c -> rest.set(c, value));
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return root.modify(source, c -> rest.modify(c, f));
    }

    @Override
    public Binding<S> of(A value) {
      return root.bind(c -> rest.set(c, value));
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return root.bind(c -> rest.modify(c, f));
    }

    @Override
    public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
      return new RootedAffine<>(root, rest.then(next));
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return new RootedTraversal<>(root, rest.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return new RootedAffine<>(root, rest.then(Rooted.<A, Object>present()));
    }
  }

  static final class RootedTraversal<S, D, C extends @Nullable Object, A extends @Nullable Object>
      implements Traversal<S, A>, Narrowing {
    private final ComponentLens<S, D, C> root;
    private final Traversal<C, A> rest;

    RootedTraversal(ComponentLens<S, D, C> root, Traversal<C, A> rest) {
      this.root = root;
      this.rest = rest;
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return root.modify(source, c -> rest.modify(c, f));
    }

    @Override
    public void forEach(S source, Consumer<? super A> action) {
      rest.forEach(root.get(source), action);
    }

    @Override
    public Binding<S> of(A value) {
      return root.bind(c -> rest.set(c, value));
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return root.bind(c -> rest.modify(c, f));
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return new RootedTraversal<>(root, rest.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return new RootedTraversal<>(root, rest.then(Rooted.<A, Object>present()));
    }
  }
}
