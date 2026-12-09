package jfocal.bench;

import java.util.concurrent.TimeUnit;
import jfocal.Binding;
import jfocal.Lens;
import jfocal.Updater;
import jfocal.sample.people.Address;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Person;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/** Five changes across three levels, applied together. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class UpdateBench {
  static final Lens<Company, String> CEO_NAME = Company_.ceo().name();
  static final Lens<Company, Integer> CEO_AGE = Company_.ceo().age();
  static final Lens<Company, String> STREET = Company_.ceo().address().street();
  static final Lens<Company, String> CITY = Company_.ceo().address().city().name();

  @SuppressWarnings("unchecked")
  static final Binding<Company>[] PREBUILT =
      new Binding[] {
        Company_.name("Acme Ltd"),
        CEO_NAME.of("Bob"),
        CEO_AGE.modified(a -> a + 1),
        STREET.of("1 Rue"),
        CITY.of("Lyon")
      };

  Company company;

  /** Experiment: the draft run alone, bindings made once. */
  @Benchmark
  public Company xPrebuiltBindings() {
    return Company_.update(company).with(PREBUILT);
  }

  /** Experiment: making the five bindings alone. */
  @Benchmark
  public Object xMakeBindings() {
    return new Object[] {
      Company_.name("Acme Ltd"),
      CEO_NAME.of("Bob"),
      CEO_AGE.modified(a -> a + 1),
      STREET.of("1 Rue"),
      CITY.of("Lyon")
    };
  }

  /** Experiment: the same prebuilt bindings, one at a time, no draft. */
  @Benchmark
  public Company xPrebuiltOneByOne() {
    return Updater.of(company).with(PREBUILT);
  }

  /** Experiment: one root-level binding through a draft. */
  @Benchmark
  public Company xOneShallowBinding() {
    return Company_.update(company).with(PREBUILT[0]);
  }

  @Setup
  public void setup() {
    company = Data.company(1);
  }

  @Benchmark
  public Company update() {
    return Company_.update(company)
        .with(
            Company_.name("Acme Ltd"),
            Company_.ceo().name().of("Bob"),
            Company_.ceo().age().modified(a -> a + 1),
            Company_.ceo().address().street().of("1 Rue"),
            Company_.ceo().address().city().name().of("Lyon"));
  }

  @Benchmark
  public Company updateWithCachedOptics() {
    return Company_.update(company)
        .with(
            Company_.name("Acme Ltd"),
            CEO_NAME.of("Bob"),
            CEO_AGE.modified(a -> a + 1),
            STREET.of("1 Rue"),
            CITY.of("Lyon"));
  }

  @Benchmark
  public Company oneAtATime() {
    Company c = Company_.name().set(company, "Acme Ltd");
    c = CEO_NAME.set(c, "Bob");
    c = CEO_AGE.modify(c, a -> a + 1);
    c = STREET.set(c, "1 Rue");
    return CITY.set(c, "Lyon");
  }

  @Benchmark
  public Company handwritten() {
    Company c = company;
    Person ceo = c.ceo();
    Address a = ceo.address();
    return new Company(
        "Acme Ltd",
        new Person("Bob", ceo.nickname(), ceo.age() + 1,
            new Address("1 Rue", a.postcode(), new City("Lyon", a.city().country())),
            ceo.billing(), ceo.previous()),
        c.staff(), c.sites(), c.tags(), c.desks());
  }
}
