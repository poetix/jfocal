package jfocal.bench;

import java.util.List;
import java.util.concurrent.TimeUnit;
import jfocal.Traversal;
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
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/** Every employee's city name, over a staff list of {@code size}. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class TraversalBench {
  static final Traversal<Company, String> CITIES = Company_.staff().each().address().city().name();
  static final Traversal<Company, String> PREVIOUS_CITIES =
      Company_.staff().each().previous().each().city().name();

  @Param({"100", "10000"})
  int size;

  Company company;

  @Setup
  public void setup() {
    company = Data.company(size);
  }

  @Benchmark
  public Company modify() {
    return CITIES.modify(company, String::toUpperCase);
  }

  @Benchmark
  public Company modifyNested() {
    return PREVIOUS_CITIES.modify(company, String::toUpperCase);
  }

  @Benchmark
  public Company modifyNoChange() {
    return CITIES.modify(company, s -> s);
  }

  @Benchmark
  public Company handwrittenModify() {
    Company c = company;
    List<Person> staff =
        c.staff().stream()
            .map(
                p -> {
                  Address a = p.address();
                  City city = a.city();
                  return new Person(p.name(), p.nickname(), p.age(),
                      new Address(a.street(), a.postcode(), new City(city.name().toUpperCase(), city.country())),
                      p.billing(), p.previous());
                })
            .toList();
    return new Company(c.name(), c.ceo(), staff, c.sites(), c.tags(), c.desks());
  }

  @Benchmark
  public List<String> toList() {
    return CITIES.toList(company);
  }

  @Benchmark
  public List<String> handwrittenToList() {
    return company.staff().stream().map(p -> p.address().city().name()).toList();
  }
}
