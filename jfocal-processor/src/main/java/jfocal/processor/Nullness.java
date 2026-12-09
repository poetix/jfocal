package jfocal.processor;

import javax.lang.model.element.Element;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;

/**
 * Decides whether a record component may be null, following JSpecify.
 *
 * <ul>
 *   <li>Primitives are never null.
 *   <li>{@code @Nullable} on the type (or, as NullAway allows, on the declaration) makes it
 *       nullable; {@code @NonNull} makes it non-null.
 *   <li>A bare type variable is parametric: its nullability comes from the type argument, so no
 *       nullable path is generated for it.
 *   <li>Otherwise, inside {@code @NullMarked} code it is non-null. Outside, JSpecify calls it
 *       unspecified, and jfocal assumes nullable: a nullable path is always safe to use.
 * </ul>
 */
final class Nullness {
  private Nullness() {}

  static boolean nullable(RecordComponentElement component, TypeMirror type) {
    if (type.getKind().isPrimitive()) {
      return false;
    }
    TypeMirror declared = component.asType();
    TypeMirror accessor = component.getAccessor().getReturnType();
    if (TypePrinter.annotatedNullable(type)
        || TypePrinter.annotatedNullable(declared)
        || TypePrinter.annotatedNullable(accessor)
        || TypePrinter.hasAnnotation(component.getAnnotationMirrors(), "Nullable")) {
      return true;
    }
    if (TypePrinter.annotatedNonNull(type)
        || TypePrinter.annotatedNonNull(declared)
        || TypePrinter.annotatedNonNull(accessor)
        || TypePrinter.hasAnnotation(component.getAnnotationMirrors(), "NonNull")) {
      return false;
    }
    if (type.getKind() == TypeKind.TYPEVAR) {
      return false;
    }
    return !nullMarked(component);
  }

  /** Whether {@code element} is in {@code @NullMarked} scope: the innermost marker wins. */
  static boolean nullMarked(Element element) {
    for (Element e = element; e != null; e = e.getEnclosingElement()) {
      if (TypePrinter.hasAnnotation(e.getAnnotationMirrors(), "NullUnmarked")) {
        return false;
      }
      if (TypePrinter.hasAnnotation(e.getAnnotationMirrors(), "NullMarked")) {
        return true;
      }
    }
    return false;
  }
}
