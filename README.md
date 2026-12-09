# jfocal

Generated, null-safe optics for Java 25 records and sealed types.

```java
@Focus record Person(String name, @Nullable String nickname, int age, Address address, List<Address> previous) {}
@Focus record Address(String street, @Nullable String postcode, City city) {}
@Focus record City(String name, String country) {}

Lens<Person, String> cityName = Person_.address().city().name();
Person moved = cityName.set(person, "Leeds");

Traversal<Person, String> streets = Person_.previous().each().street();
Affine<Person, String> postcode = Person_.address().postcode().nonNull();

Person updated = Person_.update(person).with(
    Person_.address(newAddress),
    Person_.age(42),
    Person_.address().city().name().of("Lyon"));
```

## Building

The build needs JDK 25. The project pins a Temurin build in `.sdkmanrc`:

```sh
sdk env            # or: . ./env.sh
mvn install
```

The Maven enforcer rejects older JDKs. NullAway runs in JSpecify mode over every module,
generated code included, and any finding fails the build.

Modules:

| Module | Contents |
|---|---|
| `jfocal-core` | `Traversal`, `Affine`, `Lens`, `Prism`, `Optics`, `Binding`, `Updater`, `@Focus`, and the path classes in `jfocal.path`. JPMS module `jfocal`. |
| `jfocal-processor` | The annotation processor. Depends only on `java.compiler` and JSpecify. |
| `jfocal-tests` | A sample domain run through the processor and NullAway; law, behaviour and compile tests. |

To use it, depend on `jfocal-core` and add `jfocal-processor` to `annotationProcessorPaths`.

## Optics

```
Traversal<S, A>        zero or more foci           modify, forEach, set, toList, of
  └ Affine<S, A>       zero or one                 find
      ├ Lens<S, A>     exactly one                 get
      └ Prism<S, A>    one case of a sum type      match, build
```

`then` composes two optics, and the result is the weaker of the two kinds. Overloads pick the kind
at compile time: lens·lens gives a `Lens`, prism·prism gives a `Prism`, lens·prism gives an
`Affine`, and anything·traversal gives a `Traversal`. Factories are `Lens.from(get, set)`,
`Prism.from(match, build)` and so on. `of(value)` makes a `Binding`.

## Companions

`@Focus` on `Person` generates `Person_`. A nested `Outer.Inner` gets `Outer_Inner_`. A companion
is public only if its type and all enclosing types are public. Everything is reached through
methods: no static fields, so companions that refer to each other cannot hit class-initialisation
cycles.

Each companion contains:

- One static method per component, such as `Person_.address()`, returning a path rooted at the
  record.
- One static one-argument overload per component, such as `Person_.address(value)`, returning a
  `Binding`.
- `update(source)`, returning an `Updater`.
- `focus(optic)` overloads that turn any optic onto the type into a path (see "Limits" below).
- Four nested path classes: `Lens<S>`, `Prism<S>`, `Affine<S>` and `Traversal<S>`. Each is an
  optic from `S` to the type, with one zero-argument method per component. Every method returns a
  path of the composed kind, so `Person_.previous().each().address()` stays a traversal.

None of the optic interfaces declares a zero-argument instance method, so component names never
clash with the optic API. Java forbids the remaining risky component names (`toString`,
`hashCode` and the like) anyway.

### Sealed types

`@Focus` on a sealed type generates one prism per permitted subtype, such as `Shape_.circle()`.
It also generates a lens for each component that every record in the hierarchy declares with the
same name, type and nullability: `Shape_.colour()` works across `Circle`, `Square`, `Triangle`
and `Rect`. The lens is implemented with an exhaustive `switch`. Permitted subtypes get companions
without needing the annotation.

Generic hierarchies work when each subtype passes its type parameters straight through, as in
`record Ok<T>(T value) implements Result<T>`.

### Nullness (JSpecify / NullAway)

- A component typed `@Nullable X` gets a nullable path: `NullableLens`, `NullableAffine` or
  `NullableTraversal`. The path is itself an optic onto `@Nullable X`, so it can read and write
  null. It has no navigation methods; `nonNull()` continues as an affine optic or traversal over
  the non-null value.
- Elements work the same way. `List<@Nullable Person>` gives `each()` a nullable path.
- Inside `@NullMarked` code, unannotated components are non-null. Outside it, JSpecify calls them
  unspecified, and jfocal **assumes nullable**, because a nullable path is always safe to use.
  `@NonNull` opts a component out.
- Bare type variables are parametric: their nullability comes from the type argument.
- Generated companions are `@NullMarked` and must pass NullAway in JSpecify mode. The compile
  tests check that NullAway rejects `Person_.name().set(p, null)`,
  `Person_.nickname().get(p).length()` and `Person_.address(null)`.

`Optional` components are ordinary values. Model optional data with `@Nullable`.

### Bindings and `update`

`optic.of(value)` binds a value to any optic. `Person_.age(42)` is shorthand for
`Person_.age().of(42)`. `Person_.update(p).with(b1, b2, ...)` applies bindings left to right.

A binding made from one of the record's own component lenses carries its place in the canonical
constructor. `update` collects each run of such bindings into a private draft (one mutable field
per component) and builds the record with **one constructor call**. Any other binding, such as
`Person_.address().city().of(c)`, flushes the draft and applies as an ordinary update. The result
is the same as applying the bindings one at a time, provided the constructor does not normalise
its arguments.

## Limits

- **Components typed by a type variable.** `Pair<A, B>.second()` is a plain `Lens<…, B>`, because
  Java has no higher-kinded types for the path to carry `B`'s navigation. Resume with the target's
  companion: `Address_.focus(Holder_.pair().second()).city()`.
- **Generic records don't get a draft**, because the draft's class literal would be a raw type.
  Their `update` applies bindings one at a time.
- **Normalising constructors break lens laws.** Setters use the canonical constructor, so a
  compact constructor that normalises its arguments breaks set-get. Its invariants still hold on
  every update.
- **Sets.** `Set` traversals obey the traversal laws only for functions that are injective on the
  set.
- **Type parameters of permitted subtypes** must map one-to-one onto the sealed parent's type
  parameters; otherwise the processor reports an error.

## Project Amber

The design keeps likely Amber features in mind. None of them should require an API change.

- **Derived record creation (JEP 468, `p with { age = 42; }`).** All record construction happens
  in one place in the processor (`CompanionWriter.construct`). Once `with` expressions are final,
  lenses and drafts can compile to them. `update(p).with(...)` is the library form of the same
  idea. A `with` block can't be passed around or composed, so lenses and bindings stay useful
  either way.
- **Deconstruction patterns and carrier classes.** The proposals to give ordinary classes record
  features (a state description, a deconstructor and a canonical constructor) fit the processor's
  model, which is just "components, accessors, canonical constructor" (`Model.Product`). Accepting
  carrier classes means widening the `@Focus` check and sourcing components from the state
  description.
- **Member and declared patterns.** A prism is a pattern plus a constructor. Generated prisms use
  type patterns today and can switch to declared deconstruction patterns when they arrive, for
  example prisms onto a non-sealed class through a declared pattern.
- **Primitive patterns (JEP 507).** Optic type parameters box primitives. Binding overloads already
  take the primitive type (`Person_.age(int)`), so primitive patterns change nothing at the API.
- **Valhalla (not Amber, but nearby).** Optics and paths don't depend on identity: no locking, no
  `==` on optics. They can become value classes. All nullness reading is in `Nullness`, so
  null-restricted types (`String!`) can be added there and map onto the same nullable and
  non-null paths.
