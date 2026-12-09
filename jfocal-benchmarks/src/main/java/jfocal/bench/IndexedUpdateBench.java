package jfocal.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import jfocal.Binding;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
import jfocal.sample.people.Person;
import jfocal.sample.people.Person_;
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

/**
 * Ten bindings to different elements of one large list. Each {@code at(i)} binding is applied to
 * the list on its own, so each copies the whole list: a suspected pitfall.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class IndexedUpdateBench {
  @Param({"100", "10000"})
  int size;

  Company company;

  @Setup
  public void setup() {
    company = Data.company(size);
  }

  @Benchmark
  @SuppressWarnings({"unchecked", "rawtypes"})
  public Company tenAtBindings() {
    Binding<Company>[] bindings = new Binding[10];
    for (int i = 0; i < 10; i++) {
      bindings[i] = Company_.staff().at(i * (size / 10)).age().of(i);
    }
    return Company_.update(company).with(bindings);
  }

  @Benchmark
  public Company oneListModify() {
    return Company_.staff()
        .modify(
            company,
            staff -> {
              List<Person> out = new ArrayList<>(staff);
              for (int i = 0; i < 10; i++) {
                int index = i * (size / 10);
                out.set(index, Person_.age().set(out.get(index), i));
              }
              return List.copyOf(out);
            });
  }
}
