package jfocal.processor;

import java.util.List;
import java.util.stream.Collectors;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

/**
 * Prints types as Java source: fully qualified, with JSpecify type-use annotations in the
 * positions the language requires ({@code java.util.@Nullable List}, not {@code @Nullable
 * java.util.List}). {@link TypeMirror#toString()} gets the latter wrong.
 *
 * <p>Only JSpecify's {@code @Nullable} and {@code @NonNull} are kept; other annotations may not
 * be type-use annotations and so cannot appear in these positions.
 */
final class TypePrinter {
  static final String NULLABLE = "org.jspecify.annotations.Nullable";
  static final String NON_NULL = "org.jspecify.annotations.NonNull";

  private final Types types;

  TypePrinter(Types types) {
    this.types = types;
  }

  /** Prints {@code t} with the annotations it carries. */
  String print(TypeMirror t) {
    return print(t, null);
  }

  /**
   * Prints {@code t} as the focus type of an optic: primitives boxed, and the top-level
   * annotation replaced by {@code @Nullable} if {@code nullable}, otherwise removed.
   */
  String focus(TypeMirror t, boolean nullable) {
    if (t.getKind().isPrimitive()) {
      return types.boxedClass((PrimitiveType) t).getQualifiedName().toString();
    }
    return print(t, nullable ? "@" + NULLABLE + " " : "");
  }

  /**
   * Prints {@code t}. If {@code top} is non-null it replaces the annotations on the outermost
   * type; nested type arguments keep theirs.
   */
  private String print(TypeMirror t, @Nullable String top) {
    return switch (t.getKind()) {
      case DECLARED -> declared((DeclaredType) t, top);
      case TYPEVAR -> annotations(t, top) + ((TypeVariable) t).asElement().getSimpleName();
      case WILDCARD -> wildcard((WildcardType) t);
      case ARRAY -> print(((ArrayType) t).getComponentType()) + "[]";
      case BOOLEAN, BYTE, SHORT, INT, LONG, CHAR, FLOAT, DOUBLE, VOID -> t.getKind().name().toLowerCase(java.util.Locale.ROOT);
      default -> t.toString();
    };
  }

  private String declared(DeclaredType d, @Nullable String top) {
    TypeElement e = (TypeElement) d.asElement();
    StringBuilder sb = new StringBuilder();
    TypeMirror enclosing = d.getEnclosingType();
    if (enclosing.getKind() == TypeKind.DECLARED) {
      // An inner (non-static) class: its qualifier may carry type arguments.
      sb.append(print(enclosing)).append('.');
    } else {
      Element outer = e.getEnclosingElement();
      if (outer instanceof TypeElement outerType) {
        sb.append(outerType.getQualifiedName()).append('.');
      } else if (outer instanceof PackageElement pkg && !pkg.isUnnamed()) {
        sb.append(pkg.getQualifiedName()).append('.');
      }
    }
    sb.append(annotations(d, top)).append(e.getSimpleName());
    List<? extends TypeMirror> args = d.getTypeArguments();
    if (!args.isEmpty()) {
      sb.append(args.stream().map(this::print).collect(Collectors.joining(", ", "<", ">")));
    }
    return sb.toString();
  }

  private String wildcard(WildcardType w) {
    TypeMirror ext = w.getExtendsBound();
    TypeMirror sup = w.getSuperBound();
    String ann = annotations(w, null);
    if (ext != null) {
      return ann + "? extends " + print(ext);
    }
    if (sup != null) {
      return ann + "? super " + print(sup);
    }
    return ann + "?";
  }

  private static String annotations(TypeMirror t, @Nullable String top) {
    if (top != null) {
      return top;
    }
    StringBuilder sb = new StringBuilder();
    for (AnnotationMirror a : t.getAnnotationMirrors()) {
      String name = ((TypeElement) a.getAnnotationType().asElement()).getQualifiedName().toString();
      if (name.equals(NULLABLE) || name.equals(NON_NULL)) {
        sb.append('@').append(name).append(' ');
      }
    }
    return sb.toString();
  }

  /** Returns {@code true} if {@code t} itself (not a type argument) is annotated {@code @Nullable}. */
  static boolean annotatedNullable(TypeMirror t) {
    return hasAnnotation(t.getAnnotationMirrors(), "Nullable");
  }

  /** Returns {@code true} if {@code t} itself is annotated {@code @NonNull}. */
  static boolean annotatedNonNull(TypeMirror t) {
    return hasAnnotation(t.getAnnotationMirrors(), "NonNull");
  }

  /**
   * Matches annotations by simple name, as NullAway does, so declaration annotations such as
   * {@code javax.annotation.Nullable} count too.
   */
  static boolean hasAnnotation(List<? extends AnnotationMirror> annotations, String simpleName) {
    for (AnnotationMirror a : annotations) {
      if (a.getAnnotationType().asElement().getSimpleName().contentEquals(simpleName)) {
        return true;
      }
    }
    return false;
  }
}
