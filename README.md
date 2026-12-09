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
| `jfocal-tests` | A sample domain run through the processor and NullAway; behaviour, compile, property and torture tests. |
| `jfocal-benchmarks` | JMH benchmarks; run with `scripts/bench.sh`. |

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

Bindings apply in order, and each one sees the result of the bindings before it. The result is
always the same as applying them one at a time, but `update` doesn't actually work that way: it
uses drafts to build each record it changes only once.

### Nested drafts

Applying bindings one at a time copies every record on each binding's path, every time:

```java
Person updated = Person_.update(person).with(
    Person_.address().city().name().of("Lyon"),   // copies City, Address, Person
    Person_.address().street().of("1 Rue"),       // copies Address, Person
    Person_.age(42));                              // copies Person
```

That would be six constructor calls: three `Person`, two `Address`, one `City`. `update` makes
three, one for each record that changes.

**Paths remember their components.** Every generated path starts with a chain of component lenses.
`Person_.address().city().name()` is the chain `address → city → name`, and the optic keeps that
chain as it is composed. A binding made from it means "apply this function to the field at the end
of `address → city → name`".

**A draft is one record's components in an array.** Every companion generates a `RecordShape`
with two methods: `read`, which copies a record's components into an array in constructor order,
and `build`, which calls the canonical constructor with them. `update(person)` reads `Person` into
a draft. Each binding walks its chain down from there by component index, opening a draft for each
record it passes through, or reusing one that is already open, and writes the slot at the end. A
nested draft sits in its parent's slot until it is built. After the three bindings above, the
drafts look like this:

```
Person draft   [0] name  [1] nickname  [2] age = 42  [3] address  [4] billing  [5] previous
                                                          │
                                                          ▼
Address draft  [0] street = "1 Rue"  [1] postcode  [2] city
                                                     │
                                                     ▼
City draft     [0] name = "Lyon"  [1] country
```

**Drafts are built innermost first.** When the bindings run out, the `City` draft is built and
written into the `Address` draft's `city` slot. Then the `Address` draft is built and written into
the `Person` draft, and the `Person` draft is built. Each build is one call to the canonical
constructor. The `billing` and `previous` components were never opened, so the new `Person` holds
the same objects as the old one.

Rules that keep the result equal to applying the bindings one at a time:

- **Shared prefixes share drafts.** Every binding under `address` writes into the same `Address`
  draft, in order.
- **Reading a whole record builds its draft first.** `Person_.address().modified(f)` after deep
  changes to the address builds the `Address` draft, so `f` sees those changes. A later deep
  binding opens a new draft from `f`'s result.
- **Replacing a component discards the drafts below it.** After `Person_.address(newAddress)`, the
  earlier changes to the old address are gone, as they would be if the bindings were applied one at
  a time. Later deep bindings open drafts from `newAddress`.
- **`nonNull()` stays in the chain.** If the value is null, the binding does nothing. The whole path
  is checked before any draft is opened, so a binding that stops at a null copies nothing.
- **The chain ends at the first step that isn't a component lens**, such as a prism, `each()` or
  `at(...)`. The rest of the path is applied to the value at the end of the chain:
  `Person_.previous().each().street().of(s)` updates the `previous` field of the `Person` draft,
  but copies the list and each `Address` in it normally.
- **Bindings from other optics see a real record.** A binding from an optic with no chain, such as
  a hand-written `Lens.from(...)` over the whole `Person`, needs a `Person`. The drafts are built,
  the binding is applied, and a new draft is opened from the result.
- **A run of one binding skips the draft.** Copying along the path builds the same records, and is
  cheaper than reading them into arrays first.
- **Generic records and type variables work too.** A component typed by a type variable returns a
  plain optic, but re-entering paths with `focus(...)` keeps the chain:
  `Address_.focus(Holder_.pair().second()).city().name().of("Lyon")` uses drafts all the way down.

Equality with one-at-a-time application assumes the constructors don't normalise their arguments.
If one does, its compact constructor runs once on the final values rather than once per binding.
[`NestedDraftTest`](jfocal-tests/src/test/java/jfocal/tests/NestedDraftTest.java) counts
constructor calls to check all of this.

## Performance

Measured with JMH on JDK 25 (`scripts/bench.sh`, which passes its arguments to JMH; with none it
runs every benchmark with the GC profiler). Times are averages per operation on one machine, so
read them as ratios rather than absolutes.

| Operation | jfocal | Handwritten |
| --- | --- | --- |
| `get` four levels deep, path in a static field | 13.0 ns | 1.1 ns |
| `set` four levels deep, path in a static field | 36.5 ns, 168 B | 12.2 ns, 128 B |
| the same `set`, path built at the call site | 47.2 ns, 536 B | |
| `set` at depth 64 | 337 ns, 1.8 KB | |
| `modify` every element of a 10,000-element list | 340 µs | 300 µs |
| `toList` over the same list | 101 µs | 44 µs |
| `update(...).with(...)`, 5 bindings, 4 records deep | 162 ns, 896 B | 12.5 ns, 128 B |
| the same 5 bindings applied one at a time | 104 ns, 568 B | |

The cost of a deep `set` grows linearly with depth, and so does the cost of building a path. Each
step adds one link to a shared chain, so a path of depth 64 is built in 0.38 µs.

What to watch for:

- **Keep paths you use in a loop.** A path is immutable and safe to share, so a `static final`
  field works. Building one costs about as much as using it.
- **`update` pays off from about four bindings.** It builds each changed record once, where
  bindings applied one at a time copy every record on the path once per binding. With n bindings
  under one record four levels deep:

  | n | `update` | one at a time |
  | --- | --- | --- |
  | 1 | 36 ns | 34 ns |
  | 2 | 78 ns | 59 ns |
  | 4 | 110 ns | 121 ns |
  | 8 | 148 ns | 248 ns |
  | 16 | 234 ns | 479 ns |

  Reading the four records into drafts and building them again costs about 70 ns, and each
  binding about 10 ns on top. Applied one at a time, each binding copies the whole path, about
  30 ns at this depth. A run of one binding skips the draft, so `update` is never much slower
  than a copy.
  The cost per record is mostly calls the JIT cannot inline: one `read` and one `build` per record,
  through a call site that sees every record type. Handwritten code has no such calls, which is
  why it is ten times faster than either.
- **Indexed bindings copy the whole list.** Each `at(i)` binding copies the list it changes, so
  ten `at` bindings on a 10,000-element list take 36 µs against 12 µs for one `modify` of the
  list that changes all ten elements. Batch changes to a collection into one function.
- **Traversals allocate.** `modify` over a list copies it once, close to handwritten code; a
  `modify` that changes nothing returns the source and allocates only the traversal's
  bookkeeping. `toList` is about twice the handwritten cost.
- **Unchanged means identical.** Every optic returns its source, not an equal copy, when the new
  focus is the same object as the old one, so `modify(x -> x)` allocates nothing on the path and
  `==` is a valid "did anything change?" test.

## Testing

```sh
mvn install                 # unit, compile, property and torture tests
scripts/bench.sh DeepSet    # JMH benchmarks whose names match DeepSet
scripts/mutation.sh         # pitest over jfocal-core; report in target/pit-reports
```

Build from clean (`mvn clean install`) after changing `jfocal-core`. When an incremental build
reads the core classes from bytecode, NullAway does not see the `@Nullable` bounds on their type
variables and reports errors that a clean build does not.

- **Properties** (jqwik, `jfocal.properties`). The lens, affine, prism and traversal laws, over
  generated records and every kind of generated path, including paths through nullable
  components, lists, maps and type variables. For random sequences of up to eight bindings,
  `update` gives the same result as applying the bindings one at a time, and builds each record
  at most once for each binding that reads it.
- **Torture tests** (`TortureTest`). Records sharing a child, mutable maps, and cycles built
  through mutable maps; see below.
- **Mutation testing** (pitest, `STRONGER` mutators, over `jfocal-core`). 240 of 248 mutants are
  killed. The eight survivors are equivalent: removing a cache, an early exit that only saves
  work, or a defensive type check gives the same results.

### Shared children, mutable maps and cycles

jfocal treats records as values. It copies what it changes, keeps what it doesn't, and never
mutates a source. In practice:

- **Shared children.** If `address` and `previous[0]` refer to the same `City`, updating the city
  through one path copies it there and leaves the other reference pointing at the original. An
  update does not preserve aliasing. A traversal that reaches the same object by two paths visits
  it, and calls your function, once per path.
- **Mutable maps.** Optics into a `HashMap` component never mutate it: a changed map is a new,
  unmodifiable copy. A record whose map is unchanged keeps the same mutable map, so a later
  mutation through the original is visible in the updated record too. A function that mutates the
  map it is given fails with `ConcurrentModificationException`.
- **Cycles.** A mutable map lets a record graph contain itself, and an optic can close the cycle.
  `get`, `set` and deep updates terminate. A deep update copies each record it passes through, so
  the result has the cycle unrolled to the depth the update reached. Record `equals`, `hashCode` and
  `toString` recurse, though, and overflow the stack on a cycle. Set traversals hash their
  elements, so `setEach` overflows too.

## Limits

- **Components typed by a type variable.** `Pair<A, B>.second()` is a plain `Lens<…, B>`, because
  Java has no higher-kinded types for the path to carry `B`'s navigation. Resume with the target's
  companion: `Address_.focus(Holder_.pair().second()).city()`. Paths re-entered this way still
  update through drafts, so `update` builds each changed record once even across a type variable.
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
