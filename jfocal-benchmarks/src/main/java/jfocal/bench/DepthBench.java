package jfocal.bench;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import jfocal.Affine;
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

/** How the cost of a deep set and of building a path grows with depth. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class DepthBench {
  @Param({"1", "4", "16", "64"})
  int depth;

  Link chain;
  Affine<Link, Integer> generated;
  Affine<Link, Integer> plain;

  static Affine<Link, Integer> generatedPath(int depth) {
    Affine<Link, Link> p = Link_.next().nonNull();
    for (int i = 1; i < depth; i++) {
      p = Link_.focus(p).next().nonNull();
    }
    return Link_.focus(p).value();
  }

  static Affine<Link, Integer> plainPath(int depth) {
    Affine<Link, Link> next =
        Affine.from(l -> Optional.ofNullable(l.next()), (l, n) -> new Link(l.value(), n));
    Affine<Link, Link> p = next;
    for (int i = 1; i < depth; i++) {
      p = p.then(next);
    }
    return p.then(Affine.from(l -> Optional.of(l.value()), (l, v) -> new Link(v, l.next())));
  }

  @Setup
  public void setup() {
    chain = Link.ofLength(depth + 1);
    generated = generatedPath(depth);
    plain = plainPath(depth);
  }

  @Benchmark
  public Link generatedSet() {
    return generated.set(chain, -1);
  }

  @Benchmark
  public Link plainSet() {
    return plain.set(chain, -1);
  }

  @Benchmark
  public Affine<Link, Integer> buildGeneratedPath() {
    return generatedPath(depth);
  }

  @Benchmark
  public Optional<Integer> generatedFind() {
    return generated.find(chain);
  }
}
