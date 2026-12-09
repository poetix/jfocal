package jfocal;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Optics that start with a {@link Chain} of record component lenses, followed by an optional tail:
 * any other optic, from the end of the chain.
 *
 * <p>Composing with a component lens, or with another rooted optic, extends the chain while there
 * is no tail; anything else starts or extends the tail. Bindings made from these optics are {@link Binding.Component}s, which
 * an {@link Updater} applies through drafts: see {@link Chain#write}.
 *
 * <p>{@link ComponentLens#then} creates these; generated paths compose through it.
 */
final class Rooted {
  private Rooted() {}

  /** A rooted optic that can narrow a nullable focus without losing its chain. */
  interface Narrowing {
    /** {@link Optics#nonNull} of this optic, still rooted. */
    Traversal<?, ?> narrowed();
  }

  /** The affine optic from a nullable value to the value, if it is not null. */
  @SuppressWarnings({"unchecked", "NullAway"})
  static <C extends @Nullable Object, A> Affine<C, A> present() {
    return Affine.from(c -> c == null ? Optional.empty() : Optional.of((A) c), (c, a) -> (C) a);
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static <S, C extends @Nullable Object, B extends @Nullable Object> Lens<S, B> lens(
      Chain<S, C> chain, Lens<C, B> next) {
    return switch (next) {
      case ComponentLens<?, ?, ?> link -> new RootedLens<>(chain.then((ComponentLens<?, ?, B>) link), null);
      case RootedLens<?, ?, ?> r -> {
        RootedLens<C, Object, B> rest = (RootedLens<C, Object, B>) r;
        yield new RootedLens<>(chain.then(rest.chain), rest.tail);
      }
      default -> new RootedLens<>(chain, next);
    };
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static <S, C extends @Nullable Object, B extends @Nullable Object> Affine<S, B> affine(
      Chain<S, C> chain, @Nullable Affine<C, B> next) {
    return switch (next) {
      case null -> new RootedAffine<>((Chain<S, B>) chain, null);
      case ComponentLens<?, ?, ?> link -> new RootedAffine<>(chain.then((ComponentLens<?, ?, B>) link), null);
      case RootedLens<?, ?, ?> r -> {
        RootedLens<C, Object, B> rest = (RootedLens<C, Object, B>) r;
        yield new RootedAffine<>(chain.then(rest.chain), rest.tail);
      }
      case RootedAffine<?, ?, ?> r -> {
        RootedAffine<C, Object, B> rest = (RootedAffine<C, Object, B>) r;
        yield new RootedAffine<>(chain.then(rest.chain), rest.tail);
      }
      default -> new RootedAffine<>(chain, next);
    };
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static <S, C extends @Nullable Object, B extends @Nullable Object> Traversal<S, B> traversal(
      Chain<S, C> chain, @Nullable Traversal<C, B> next) {
    return switch (next) {
      case null -> new RootedTraversal<>((Chain<S, B>) chain, null);
      case ComponentLens<?, ?, ?> link -> new RootedTraversal<>(chain.then((ComponentLens<?, ?, B>) link), null);
      case Base<?, ?, ?, ?> r -> {
        Base<C, Object, B, Traversal<Object, B>> rest = (Base<C, Object, B, Traversal<Object, B>>) r;
        yield new RootedTraversal<>(chain.then(rest.chain), rest.tail);
      }
      default -> new RootedTraversal<>(chain, next);
    };
  }

  /**
   * Shared logic: a chain to {@code C}, then an optional tail from {@code C} to {@code A}. With no
   * tail, {@code C} is {@code A}.
   */
  @SuppressWarnings({"unchecked", "NullAway"})
  private abstract static class Base<S, C extends @Nullable Object, A extends @Nullable Object, T extends Traversal<C, A>>
      implements Narrowing {
    final Chain<S, C> chain;
    final @Nullable T tail;

    Base(Chain<S, C> chain, @Nullable T tail) {
      this.chain = chain;
      this.tail = tail;
    }

    final S setAt(S source, A value) {
      return chain.modify(source, c -> tail == null ? (C) value : tail.set(c, value));
    }

    final S modifyAt(S source, UnaryOperator<A> f) {
      return chain.modify(source, c -> tail == null ? (C) f.apply((A) c) : tail.modify(c, f));
    }

    final Binding<S> bindValue(A value) {
      return tail == null ? chain.bindConstant((C) value) : chain.bind(c -> tail.set(c, value));
    }

    final Binding<S> bindFunction(UnaryOperator<A> f) {
      return chain.bind(c -> tail == null ? (C) f.apply((A) c) : tail.modify(c, f));
    }

    final void visit(S source, Consumer<? super A> action) {
      if (!chain.reaches(source)) {
        return;
      }
      C c = chain.get(source);
      if (tail == null) {
        action.accept((A) c);
      } else {
        tail.forEach(c, action);
      }
    }

    final Optional<A> findAt(S source) {
      if (!chain.reaches(source)) {
        return Optional.empty();
      }
      C c = chain.get(source);
      if (tail == null) {
        return Optional.ofNullable((A) c);
      }
      return ((Affine<C, A>) tail).find(c);
    }
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static final class RootedLens<S, C extends @Nullable Object, A extends @Nullable Object>
      extends Base<S, C, A, Lens<C, A>> implements Lens<S, A> {

    RootedLens(Chain<S, C> chain, @Nullable Lens<C, A> tail) {
      super(chain, tail);
    }

    @Override
    public A get(S source) {
      C c = chain.get(source);
      return tail == null ? (A) c : tail.get(c);
    }

    @Override
    public S set(S source, A value) {
      return setAt(source, value);
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return modifyAt(source, f);
    }

    @Override
    public Binding<S> of(A value) {
      return bindValue(value);
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return bindFunction(f);
    }

    @Override
    public <B extends @Nullable Object> Lens<S, B> then(Lens<A, B> next) {
      return tail == null ? lens((Chain<S, A>) chain, next) : new RootedLens<>(chain, tail.then(next));
    }

    @Override
    public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
      return tail == null ? affine((Chain<S, A>) chain, next) : new RootedAffine<>(chain, tail.then(next));
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return tail == null
          ? traversal((Chain<S, A>) chain, next)
          : new RootedTraversal<>(chain, tail.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return tail == null
          ? new RootedAffine<>(chain.nonNull(), null)
          : new RootedAffine<>(chain, tail.then(Rooted.<A, Object>present()));
    }
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static final class RootedAffine<S, C extends @Nullable Object, A extends @Nullable Object>
      extends Base<S, C, A, Affine<C, A>> implements Affine<S, A> {

    RootedAffine(Chain<S, C> chain, @Nullable Affine<C, A> tail) {
      super(chain, tail);
    }

    @Override
    public Optional<A> find(S source) {
      return findAt(source);
    }

    @Override
    public S set(S source, A value) {
      return setAt(source, value);
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return modifyAt(source, f);
    }

    @Override
    public void forEach(S source, Consumer<? super A> action) {
      findAt(source).ifPresent(action);
    }

    @Override
    public Binding<S> of(A value) {
      return bindValue(value);
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return bindFunction(f);
    }

    @Override
    public <B extends @Nullable Object> Affine<S, B> then(Affine<A, B> next) {
      return tail == null ? affine((Chain<S, A>) chain, next) : new RootedAffine<>(chain, tail.then(next));
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return tail == null
          ? traversal((Chain<S, A>) chain, next)
          : new RootedTraversal<>(chain, tail.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return tail == null
          ? new RootedAffine<>(chain.nonNull(), null)
          : new RootedAffine<>(chain, tail.then(Rooted.<A, Object>present()));
    }
  }

  @SuppressWarnings({"unchecked", "NullAway"})
  static final class RootedTraversal<S, C extends @Nullable Object, A extends @Nullable Object>
      extends Base<S, C, A, Traversal<C, A>> implements Traversal<S, A> {

    RootedTraversal(Chain<S, C> chain, @Nullable Traversal<C, A> tail) {
      super(chain, tail);
    }

    @Override
    public S modify(S source, UnaryOperator<A> f) {
      return modifyAt(source, f);
    }

    @Override
    public void forEach(S source, Consumer<? super A> action) {
      visit(source, action);
    }

    @Override
    public Binding<S> of(A value) {
      return bindValue(value);
    }

    @Override
    public Binding<S> modified(UnaryOperator<A> f) {
      return bindFunction(f);
    }

    @Override
    public <B extends @Nullable Object> Traversal<S, B> then(Traversal<A, B> next) {
      return tail == null
          ? traversal((Chain<S, A>) chain, next)
          : new RootedTraversal<>(chain, tail.then(next));
    }

    @Override
    public Traversal<?, ?> narrowed() {
      return tail == null
          ? new RootedTraversal<>(chain.nonNull(), null)
          : new RootedTraversal<>(chain, tail.then(Rooted.<A, Object>present()));
    }
  }
}
