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
| --- | --- |
| `jfocal-core` | `Traversal`, `Affine`, `Lens`, `Prism`, `Optics`, `Binding`, `Updater`, `@Focus`, and the path classes in `jfocal.path`. JPMS module `jfocal`. |
| `jfocal-processor` | The annotation processor. Depends only on `java.compiler` and JSpecify. |
| `jfocal-tests` | A sample domain run through the processor and NullAway; law, behaviour and compile tests. |

To use it, depend on `jfocal-core` and add `jfocal-processor` to `annotationProcessorPaths`.

## Optics

```
Traversal<S, A>        zero or more foci           modify, forEach, set, toList, of, modified
  └ Affine<S, A>       zero or one                 find
      ├ Lens<S, A>     exactly one                 get
      └ Prism<S, A>    one case of a sum type      match, build
```

An optic picks out some part of a value, its *focus*, so the part can be read or replaced
without rebuilding the rest of the value by hand. Records are immutable, so "replace" always means
"return a copy with that part changed".

The four kinds differ only in how many foci there can be. A `Lens` always has exactly one: every
`Person` has a name. A `Prism` targets one case of a sealed type: a `Shape` might be a `Circle`.
A `Traversal` can have any number: a company's staff. An `Affine` sits between a lens and a
traversal (see the next section).

`then` composes two optics, and the result is the weaker of the two kinds:

| `a.then(b)` | b: `Lens` | b: `Prism` | b: `Affine` | b: `Traversal` |
| --- | --- | --- | --- | --- |
| **a: `Lens`** | `Lens` | `Affine` | `Affine` | `Traversal` |
| **a: `Prism`** | `Affine` | `Prism` | `Affine` | `Traversal` |
| **a: `Affine`** | `Affine` | `Affine` | `Affine` | `Traversal` |
| **a: `Traversal`** | `Traversal` | `Traversal` | `Traversal` | `Traversal` |

Overloads pick the result kind at compile time. Generated paths follow the same table, so you
rarely call `then` yourself. Factories are `Lens.from(get, set)`, `Prism.from(match, build)` and so
on. `of(value)` and `modified(f)` make a `Binding`.

### What "affine" means

An `Affine<S, A>` focuses on **at most one** `A` inside an `S`: sometimes one, sometimes none.
It's what you get from any path that might not lead anywhere:

```java
Affine<Person, String> billingStreet = Person_.billing().nonNull().street(); // billing may be null
Affine<Person, String> secondStreet  = Person_.previous().at(1).street();    // list may be shorter
Affine<Company, String> hqStreet     = Company_.sites().at("hq").street();   // key may be missing
Affine<Shape, Double> radius         = Shape_.circle().radius();             // shape may not be a circle
```

You read it with `find`, which returns a `java.util.Optional`, or check it with `matches`.
Writing through it with `set` or `modify` changes the focus if there is one and otherwise
returns the source unchanged:

```java
billingStreet.find(bob);                 // Optional[1 High St]
billingStreet.find(alice);               // Optional.empty: Alice has no billing address
billingStreet.set(alice, "3 Low Rd");    // alice, unchanged: no Address is invented
Person_.billing().set(alice, address);   // to create one, set it where it may be null
```

That last point is how an affine optic differs from the two kinds it generalises:

- Unlike a **lens**, it can't promise a focus is there, so `get` is replaced by `find`.
- Unlike a **prism**, it can't build the whole from the part. `Shape_.circle().build(circle)`
  makes a `Shape`, but no street can make a `Person`.

The name comes from the optics literature. Haskell's `optics` library calls these *affine
traversals*, and in type theory "affine" means "used at most once". Scala's Monocle calls them
`Optional`. jfocal avoids that name because it would clash with `java.util.Optional`.

## Traversals

A `Traversal<S, A>` focuses on every `A` inside an `S`, wherever they are. `each()` on a `List`,
`Set` or `Map` component starts one, and navigation continues from it as normal. Every step after
that stays a traversal.

Reading:

```java
List<String> names = Company_.staff().each().name().toList(acme);              // [Alice, Bob]
int totalAge = Company_.staff().each().age().stream(acme).mapToInt(Integer::intValue).sum();
List<String> siteCities = Company_.sites().each().city().name().toList(acme);  // map values
Company_.staff().each().nickname().nonNull().forEach(acme, seen::add);         // nulls skipped
```

Writing changes every focus in one pass and returns one new value. Everything off the path is
shared with the original:

```java
Company older     = Company_.staff().each().age().modify(acme, age -> age + 1);
Company relocated = Company_.staff().each().address().city().set(acme, london);
```

Paths can go as deep as the data does. Here every postcode of every previous address of every
employee is upper-cased, and the null ones are left alone:

```java
Company tidy = Company_.staff().each().previous().each().postcode().nonNull()
    .modify(acme, String::toUpperCase);
```

Through a sealed type, a prism step filters the foci and a shared component reaches all of them:

```java
Drawing bigger = Drawing_.layers().each().circle().radius().modify(drawing, r -> r * 2); // circles only
Drawing mono   = Drawing_.layers().each().colour().set(drawing, "black");                // every shape
```

A traversal can also be a binding, mixed in with component bindings in an `update`. Use
`of(value)` to set every focus, or `modified(f)` to apply a function to every focus:

```java
Company updated = Company_.update(acme).with(
    Company_.name("Acme Ltd"),
    Company_.staff().each().address().city().country().of("GB"),
    Company_.staff().each().age().modified(age -> age + 1));
```

A traversal you write yourself composes the same way. It needs two functions: one to rebuild the
source with a function applied to each focus, and one to visit the foci:

```java
Traversal<City, String> bothNames = Traversal.from(
    (city, f) -> new City(f.apply(city.name()), f.apply(city.country())),
    (city, action) -> { action.accept(city.name()); action.accept(city.country()); });

Company shouting = Company_.staff().each().address().city().then(bothNames)
    .modify(acme, String::toUpperCase);
```

`modify` must follow two laws. With the identity function it leaves the source unchanged. Two
`modify` calls in a row equal one call with the two functions combined. The built-in traversals
over lists and maps obey both. Set traversals obey them only for functions that never map two
elements to the same value, because the copy would lose one of them.

The examples in this README run as tests in
[`ReadmeExamplesTest`](jfocal-tests/src/test/java/jfocal/tests/ReadmeExamplesTest.java).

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

`optic.of(value)` binds a value to any optic, and `optic.modified(f)` binds a function.
`Person_.age(42)` is shorthand for `Person_.age().of(42)`. `Person_.update(p).with(b1, b2, ...)`
applies bindings left to right:

```java
Affine<Person, String> postcode = Person_.address().postcode().nonNull();

Person updated = Person_.update(person).with(
    Person_.address(newAddress),
    Person_.age(42),
    postcode.modified(String::toUpperCase),          // applies to newAddress's postcode
    Person_.address().city().name().of("Lyon"));
```

Every generated path starts with a chain of component lenses, such as `address → city → name`,
and the optic remembers the chain. A binding made from it means "update the end of this chain".
`update` copies the record's components into a private draft (one mutable field per component).
Each binding walks its chain down through the drafts, opening a nested draft for each record it
passes through, and updates the field at the end. Bindings that share a prefix share the drafts.
At the end, the drafts are built innermost first, each with one constructor call. The update
above builds one `Person`, one `Address` and one `City`, and records it doesn't touch are reused
as they are.

The chain continues through `nonNull()`. If the value there is null, the binding does nothing and
opens no drafts. The chain ends at the first step that isn't a component lens, such as a prism,
`each()` or `at(...)`. The rest of the path is applied to the value at the end of the chain. A
binding that needs a whole record, such as `Person_.address().modified(f)` after deep changes to
the address, builds that record's draft first, so it sees those changes.

The exception is a binding from an optic that doesn't start at a component, such as a
hand-written `Lens.from(...)` over the whole record. That binding needs a real record, so
`update` builds one, applies the binding to it, and continues with a fresh draft.

The result is always the same as applying the bindings one at a time, provided the constructor
does not normalise its arguments.

## Limits

- **Components typed by a type variable.** `Pair<A, B>.second()` is a plain `Lens<…, B>`, because
  Java has no higher-kinded types for the path to carry `B`'s navigation. Resume with the target's
  companion: `Address_.focus(Holder_.pair().second()).city()`.
- **Generic records don't get a draft**, because the draft's class literal would be a raw type.
  Their `update` applies bindings one at a time, building a copy for each.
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
