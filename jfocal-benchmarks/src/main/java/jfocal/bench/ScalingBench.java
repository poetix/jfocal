package jfocal.bench;

import java.util.concurrent.TimeUnit;
import jfocal.Binding;
import jfocal.Lens;
import jfocal.Updater;
import jfocal.sample.people.Company;
import jfocal.sample.people.Company_;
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
 * How {@code update} scales with the number of bindings under one deep record, against applying
 * the same bindings one at a time. Bindings are made once, in setup, so only applying them is
 * measured.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class ScalingBench {
  static final Lens<Company, String> CITY = Company_.ceo().address().city().name();
  static final Lens<Company, String> STREET = Company_.ceo().address().street();

  @Param({"1", "2", "4", "8", "16"})
  int n;

  Company company;
  Binding<Company>[] bindings;

  @Setup
  @SuppressWarnings("unchecked")
  public void setup() {
    company = Data.company(1);
    bindings = new Binding[n];
    for (int i = 0; i < n; i++) {
      bindings[i] = (i % 2 == 0 ? CITY : STREET).of("v" + i);
    }
  }

  @Benchmark
  public Company drafted() {
    return Company_.update(company).with(bindings);
  }

  @Benchmark
  public Company oneAtATime() {
    return Updater.of(company).with(bindings);
  }
}
