package jfocal.bench;

import java.util.concurrent.TimeUnit;
import jfocal.Lens;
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

/** One set, four records deep: company → ceo → address → city → name. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class DeepSetBench {
  static final Lens<Company, String> CACHED = Company_.ceo().address().city().name();

  /** The same path built from Lens.from, which knows nothing of components or drafts. */
  static final Lens<Company, String> PLAIN =
      Lens.<Company, Person>from(
              Company::ceo,
              (c, p) -> new Company(c.name(), p, c.staff(), c.sites(), c.tags(), c.desks()))
          .then(
              Lens.<Person, Address>from(
                  Person::address,
                  (p, a) -> new Person(p.name(), p.nickname(), p.age(), a, p.billing(), p.previous())))
          .then(Lens.<Address, City>from(Address::city, (a, c) -> new Address(a.street(), a.postcode(), c)))
          .then(Lens.<City, String>from(City::name, (c, n) -> new City(n, c.country())));

  Company company;
  String value = "Leeds";

  @Setup
  public void setup() {
    company = Data.company(1);
  }

  @Benchmark
  public Company handwritten() {
    Company c = company;
    Person ceo = c.ceo();
    Address a = ceo.address();
    City city = a.city();
    return new Company(
        c.name(),
        new Person(ceo.name(), ceo.nickname(), ceo.age(),
            new Address(a.street(), a.postcode(), new City(value, city.country())),
            ceo.billing(), ceo.previous()),
        c.staff(), c.sites(), c.tags(), c.desks());
  }

  @Benchmark
  public Company cachedPath() {
    return CACHED.set(company, value);
  }

  @Benchmark
  public Company pathBuiltEachTime() {
    return Company_.ceo().address().city().name().set(company, value);
  }

  @Benchmark
  public Company plainComposition() {
    return PLAIN.set(company, value);
  }

  @Benchmark
  public String cachedGet() {
    return CACHED.get(company);
  }

  @Benchmark
  public String handwrittenGet() {
    return company.ceo().address().city().name();
  }
}
