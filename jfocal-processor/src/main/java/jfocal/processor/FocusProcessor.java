package jfocal.processor;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import org.jspecify.annotations.Nullable;

/**
 * Generates a companion class of optics for each type annotated {@code @jfocal.Focus}, and for
 * the permitted subtypes of annotated sealed types.
 *
 * <p>The processor depends only on {@code java.compiler}; it finds the annotation by name, so it
 * does not need {@code jfocal-core} on its own classpath.
 */
public final class FocusProcessor extends AbstractProcessor {
  static final String FOCUS = "jfocal.Focus";

  /** Types already generated, across rounds. */
  private final Set<String> generated = new HashSet<>();

  private final Map<TypeElement, Boolean> focused = new HashMap<>();

  /** Creates the processor; the compiler calls this through {@link java.util.ServiceLoader}. */
  public FocusProcessor() {}

  @Override
  public Set<String> getSupportedAnnotationTypes() {
    return Set.of(FOCUS);
  }

  @Override
  public SourceVersion getSupportedSourceVersion() {
    return SourceVersion.latestSupported();
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
    TypeElement focus = elements().getTypeElement(FOCUS);
    if (focus == null) {
      return false;
    }
    Deque<TypeElement> work = new ArrayDeque<>();
    for (Element e : round.getElementsAnnotatedWith(focus)) {
      if (e instanceof TypeElement type && check(type)) {
        work.add(type);
      } else if (!(e instanceof TypeElement)) {
        error(e, "@Focus applies to records and sealed types");
      }
    }
    while (!work.isEmpty()) {
      TypeElement type = work.poll();
      if (!generated.add(type.getQualifiedName().toString())) {
        continue;
      }
      if (isSealed(type)) {
        for (TypeMirror sub : type.getPermittedSubclasses()) {
          TypeElement subType = (TypeElement) types().asElement(sub);
          if ((isRecord(subType) || isSealed(subType))
              && elements().getTypeElement(Names.companionQualified(subType)) == null
              && check(subType)) {
            work.add(subType);
          }
        }
      }
      Model model;
      try {
        model = analyse(type);
      } catch (Unsupported u) {
        error(u.element, u.reason);
        continue;
      }
      write(model);
    }
    // Leave @Focus unclaimed so other processors can see it.
    return false;
  }

  /** Reports and returns {@code false} if {@code type} cannot have a companion. */
  private boolean check(TypeElement type) {
    if (!isRecord(type) && !isSealed(type)) {
      error(type, "@Focus applies to records and sealed types, not to " + type.getSimpleName());
      return false;
    }
    if (type.getNestingKind() == NestingKind.LOCAL || type.getNestingKind() == NestingKind.ANONYMOUS) {
      error(type, "@Focus cannot be used on a local type: its companion could not refer to it");
      return false;
    }
    for (Element e = type; e instanceof TypeElement t; e = e.getEnclosingElement()) {
      if (t.getModifiers().contains(Modifier.PRIVATE)) {
        error(type, "@Focus cannot be used on a private type, or one nested in a private type");
        return false;
      }
    }
    return true;
  }

  // ---------------------------------------------------------------- analysis

  private Model analyse(TypeElement type) {
    DeclaredType self = (DeclaredType) type.asType();
    if (isRecord(type)) {
      return new Model.Product(type, self, components(type, self));
    }
    List<Model.Variant> variants = new ArrayList<>();
    Map<String, TypeElement> names = new LinkedHashMap<>();
    for (TypeMirror sub : type.getPermittedSubclasses()) {
      TypeElement subType = (TypeElement) types().asElement(sub);
      String method = Names.variantMethod(subType);
      TypeElement clash = names.put(method, subType);
      if (clash != null) {
        throw new Unsupported(
            type,
            "permitted subtypes "
                + clash.getQualifiedName()
                + " and "
                + subType.getQualifiedName()
                + " would both get the prism method "
                + method
                + "()");
      }
      variants.add(new Model.Variant(method, instantiate(subType, self, type)));
    }
    List<Model.Leaf> leaves = new ArrayList<>();
    boolean allRecords = leaves(type, self, leaves);
    List<Model.Component> shared = allRecords ? shared(leaves) : List.of();
    for (Model.Component c : shared) {
      if (names.containsKey(c.name())) {
        throw new Unsupported(
            type,
            "the shared component "
                + c.name()
                + " has the same name as the prism for "
                + names.get(c.name()).getQualifiedName());
      }
    }
    return new Model.Sum(type, self, variants, shared, leaves);
  }

  /** The components of record {@code type} as seen from {@code as}, an instantiation of it. */
  private List<Model.Component> components(TypeElement type, DeclaredType as) {
    List<Model.Component> out = new ArrayList<>();
    for (RecordComponentElement rc : type.getRecordComponents()) {
      ExecutableElement accessor = rc.getAccessor();
      // Substitution can drop type-use annotations, so only substitute when the type is
      // instantiated differently from its own declaration (a generic leaf of a sealed type).
      TypeMirror t =
          types().isSameType(as, type.asType())
              ? rc.asType()
              : ((ExecutableType) types().asMemberOf(as, accessor)).getReturnType();
      out.add(new Model.Component(rc.getSimpleName().toString(), t, Nullness.nullable(rc, t)));
    }
    return out;
  }

  /**
   * Collects the records at the bottom of {@code type}'s hierarchy. Returns {@code false} if the
   * hierarchy has any other leaf, in which case no component is shared by all cases.
   */
  private boolean leaves(TypeElement type, DeclaredType as, List<Model.Leaf> out) {
    boolean allRecords = !type.getKind().isClass() || type.getModifiers().contains(Modifier.ABSTRACT);
    for (TypeMirror sub : type.getPermittedSubclasses()) {
      TypeElement subType = (TypeElement) types().asElement(sub);
      DeclaredType subAs = instantiate(subType, as, type);
      if (isRecord(subType)) {
        out.add(new Model.Leaf(subAs, components(subType, subAs)));
      } else if (isSealed(subType)) {
        allRecords &= leaves(subType, subAs, out);
      } else {
        allRecords = false;
      }
    }
    return allRecords;
  }

  /** Components that every leaf has, with the same type and nullability. */
  private List<Model.Component> shared(List<Model.Leaf> leaves) {
    if (leaves.isEmpty()) {
      return List.of();
    }
    List<Model.Component> out = new ArrayList<>();
    for (Model.Component c : leaves.getFirst().components()) {
      boolean everywhere = true;
      for (Model.Leaf leaf : leaves) {
        Model.Component match = null;
        for (Model.Component d : leaf.components()) {
          if (d.name().equals(c.name())) {
            match = d;
          }
        }
        everywhere &=
            match != null
                && match.nullable() == c.nullable()
                && types().isSameType(match.type(), c.type());
      }
      if (everywhere) {
        out.add(c);
      }
    }
    return out;
  }

  /**
   * Instantiates {@code sub} so that it is a subtype of {@code superAs}. For {@code record Ok<T>(T
   * value) implements Result<T>} and {@code superAs = Result<X>} the result is {@code Ok<X>}.
   * Each type parameter of {@code sub} must appear directly as a type argument of its supertype.
   */
  private DeclaredType instantiate(TypeElement sub, DeclaredType superAs, TypeElement superType) {
    List<? extends TypeParameterElement> params = sub.getTypeParameters();
    if (params.isEmpty()) {
      return (DeclaredType) sub.asType();
    }
    DeclaredType supertype = null;
    for (TypeMirror st : types().directSupertypes(sub.asType())) {
      if (types().asElement(st) instanceof TypeElement e && e.equals(superType)) {
        supertype = (DeclaredType) st;
      }
    }
    TypeMirror[] args = new TypeMirror[params.size()];
    if (supertype != null) {
      List<? extends TypeMirror> supArgs = supertype.getTypeArguments();
      for (int i = 0; i < supArgs.size(); i++) {
        TypeMirror a = supArgs.get(i);
        if (a.getKind() == TypeKind.TYPEVAR) {
          int index = params.indexOf((TypeParameterElement) types().asElement(a));
          if (index >= 0) {
            args[index] = superAs.getTypeArguments().get(i);
          }
        }
      }
    }
    for (TypeMirror a : args) {
      if (a == null) {
        throw new Unsupported(
            superType,
            "cannot generate a prism for "
                + sub.getSimpleName()
                + ": each of its type parameters must be passed straight to "
                + superType.getSimpleName()
                + ", as in `record Ok<T>(T value) implements Result<T>`");
      }
    }
    return types().getDeclaredType(sub, args);
  }

  // ---------------------------------------------------------------- queries

  /** Whether {@code type} has (or will have) a companion. */
  boolean isFocused(TypeElement type) {
    Boolean known = focused.get(type);
    if (known != null) {
      return known;
    }
    focused.put(type, false); // breaks cycles
    boolean result = false;
    if (isRecord(type) || isSealed(type)) {
      if (hasFocusAnnotation(type)) {
        result = true;
      } else {
        for (TypeMirror st : types().directSupertypes(type.asType())) {
          if (types().asElement(st) instanceof TypeElement sup
              && isSealed(sup)
              && sup.getPermittedSubclasses().stream()
                  .anyMatch(p -> type.equals(types().asElement(p)))
              && isFocused(sup)) {
            result = true;
          }
        }
      }
    }
    focused.put(type, result);
    return result;
  }

  private static boolean hasFocusAnnotation(TypeElement type) {
    return type.getAnnotationMirrors().stream()
        .anyMatch(
            a ->
                ((TypeElement) a.getAnnotationType().asElement())
                    .getQualifiedName()
                    .contentEquals(FOCUS));
  }

  static boolean isRecord(TypeElement type) {
    return type.getKind() == ElementKind.RECORD;
  }

  static boolean isSealed(TypeElement type) {
    return type.getModifiers().contains(Modifier.SEALED);
  }

  // ---------------------------------------------------------------- output

  private void write(Model model) {
    TypeElement type = model.element();
    String source = new CompanionWriter(this, new TypePrinter(types()), model).write();
    try {
      JavaFileObject file =
          processingEnv.getFiler().createSourceFile(Names.companionQualified(type), type);
      try (Writer w = file.openWriter()) {
        w.write(source);
      }
    } catch (IOException e) {
      error(type, "could not write companion: " + e.getMessage());
    }
  }

  Types types() {
    return processingEnv.getTypeUtils();
  }

  Elements elements() {
    return processingEnv.getElementUtils();
  }

  private void error(@Nullable Element e, String message) {
    processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, e);
  }

  /** A type the processor cannot handle; reported against {@link #element}. */
  private static final class Unsupported extends RuntimeException {
    private static final long serialVersionUID = 1L;
    final transient Element element;
    final String reason;

    Unsupported(Element element, String reason) {
      super(reason, null, false, false);
      this.element = element;
      this.reason = reason;
    }
  }
}
