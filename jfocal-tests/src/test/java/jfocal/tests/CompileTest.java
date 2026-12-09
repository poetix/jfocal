package jfocal.tests;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;
import jfocal.processor.FocusProcessor;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/** Runs javac in-process: the processor's diagnostics, and NullAway over code that uses paths. */
@NullMarked
class CompileTest {

  private static Compilation process(String name, String source) {
    return javac()
        .withProcessors(new FocusProcessor())
        .compile(JavaFileObjects.forSourceString(name, source));
  }

  private static Compilation nullAway(String body) {
    String source =
        """
        package t;

        import jfocal.sample.people.*;
        import org.jspecify.annotations.NullMarked;
        import org.jspecify.annotations.Nullable;

        @NullMarked
        class Use {
          Object run(Person p) {
            %s
          }
        }
        """
            .formatted(body);
    return javac()
        .withOptions(
            // Error Prone finds plugin checkers such as NullAway on the processor path.
            "-processorpath",
            System.getProperty("java.class.path"),
            "-XDcompilePolicy=simple",
            "--should-stop=ifError=FLOW",
            "-Xplugin:ErrorProne -XepDisableAllChecks -Xep:NullAway:ERROR"
                + " -XepOpt:NullAway:OnlyNullMarked=true -XepOpt:NullAway:JSpecifyMode=true")
        .compile(JavaFileObjects.forSourceString("t.Use", source));
  }

  // ------------------------------------------------------------ processor

  @Test
  void rejectsPlainClasses() {
    Compilation c =
        process("t.Plain", "package t; @jfocal.Focus final class Plain { int x; }");
    assertThat(c).hadErrorContaining("@Focus applies to records and sealed types");
  }

  @Test
  void rejectsPrivateTypes() {
    Compilation c =
        process(
            "t.Outer",
            "package t; class Outer { @jfocal.Focus private record P(int x) {} }");
    assertThat(c).hadErrorContaining("private type");
  }

  @Test
  void rejectsUnmappableGenericSubtypes() {
    Compilation c =
        process(
            "t.R",
            """
            package t;
            @jfocal.Focus sealed interface R<T> {
              record Weird<A, B>(A a) implements R<A> {}
            }
            """);
    assertThat(c).hadErrorContaining("each of its type parameters must be passed straight to R");
  }

  @Test
  void keywordVariantNamesAreEscaped() {
    Compilation c =
        process(
            "t.Opt",
            """
            package t;
            @jfocal.Focus sealed interface Opt {
              record Default() implements Opt {}
              record URLRef(String url) implements Opt {}
            }
            """);
    assertThat(c).succeeded();
    assertThat(c).generatedSourceFile("t.Opt_").contentsAsUtf8String().contains("default_()");
    assertThat(c).generatedSourceFile("t.Opt_").contentsAsUtf8String().contains("urlRef()");
  }

  @Test
  void reportsClashBetweenPrismAndSharedComponent() {
    Compilation c =
        process(
            "t.K",
            """
            package t;
            @jfocal.Focus sealed interface K {
              record A(int b) implements K {}
              record B(int b) implements K {}
            }
            """);
    assertThat(c).hadErrorContaining("the shared component b has the same name as the prism");
  }

  // ------------------------------------------------------------ NullAway

  @Test
  void nullAwayAcceptsSafeUse() {
    assertThat(
            nullAway(
                """
                @Nullable String nick = Person_.nickname().get(p);
                Person q = Person_.nickname().set(p, null);
                Person r = Person_.update(q).with(Person_.nickname(null), Person_.billing(null));
                return Person_.billing().nonNull().street().find(r).orElse("none").length();
                """))
        .succeeded();
  }

  @Test
  void nullAwayRejectsDereferencingNullableFocus() {
    assertThat(nullAway("return Person_.nickname().get(p).length();"))
        .hadErrorContaining("dereferenced expression");
  }

  @Test
  void nullAwayRejectsNullForNonNullComponent() {
    assertThat(nullAway("return Person_.name().set(p, null);"))
        .hadErrorContaining("@Nullable");
  }

  @Test
  void nullAwayRejectsNullBindingForNonNullComponent() {
    assertThat(nullAway("return Person_.address(null);")).hadErrorContaining("@Nullable");
  }

  private static final String COMPANY =
      """
      Company c = new Company("a", p, java.util.List.of(), java.util.Map.of(),
          java.util.Set.of(), java.util.List.of());
      """;

  @Test
  void nullableElementsMustBeNarrowedBeforeNavigating() {
    // A NullableTraversal has no component methods: javac itself refuses.
    assertThat(nullAway(COMPANY + "return Company_.desks().each().name();"))
        .hadErrorContaining("cannot find symbol");
    assertThat(nullAway(COMPANY + "return Company_.desks().each().nonNull().name();"))
        .succeeded();
  }

  @Test
  void nullAwayTracksNullabilityOfTraversalFoci() {
    assertThat(nullAway(COMPANY + "return Company_.desks().each().set(c, null);")).succeeded();
    assertThat(nullAway(COMPANY + "return Company_.staff().each().set(c, null);"))
        .hadErrorContaining("@Nullable");
  }
}
