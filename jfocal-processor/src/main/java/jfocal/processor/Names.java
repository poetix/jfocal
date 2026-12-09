package jfocal.processor;

import java.util.ArrayDeque;
import java.util.Deque;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;

/** Names of generated classes and methods. */
final class Names {
  private Names() {}

  /** {@code Person_} for {@code Person}; {@code Outer_Inner_} for {@code Outer.Inner}. */
  static String companionSimple(TypeElement type) {
    Deque<String> parts = new ArrayDeque<>();
    for (Element e = type; e instanceof TypeElement t; e = e.getEnclosingElement()) {
      parts.addFirst(t.getSimpleName().toString());
    }
    return String.join("_", parts) + "_";
  }

  static String packageName(TypeElement type) {
    for (Element e = type; e != null; e = e.getEnclosingElement()) {
      if (e instanceof PackageElement pkg) {
        return pkg.isUnnamed() ? "" : pkg.getQualifiedName().toString();
      }
    }
    return "";
  }

  static String companionQualified(TypeElement type) {
    String pkg = packageName(type);
    return pkg.isEmpty() ? companionSimple(type) : pkg + "." + companionSimple(type);
  }

  /** Whether the companion can be public: the type and every type enclosing it are public. */
  static boolean publicCompanion(TypeElement type) {
    for (Element e = type; e instanceof TypeElement t; e = e.getEnclosingElement()) {
      if (!t.getModifiers().contains(Modifier.PUBLIC)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The prism method for a permitted subtype: its simple name with the leading capitals lowered,
   * so {@code Circle} gives {@code circle()} and {@code URLRef} gives {@code urlRef()}. A keyword
   * gets a trailing underscore: {@code Default} gives {@code default_()}.
   */
  static String variantMethod(TypeElement type) {
    String name = type.getSimpleName().toString();
    int upper = 0;
    while (upper < name.length() && Character.isUpperCase(name.charAt(upper))) {
      upper++;
    }
    int lower = upper > 1 && upper < name.length() ? upper - 1 : upper;
    String method = name.substring(0, lower).toLowerCase(java.util.Locale.ROOT) + name.substring(lower);
    return SourceVersion.isKeyword(method) ? method + "_" : method;
  }

  /** A type-variable name for the path source that none of {@code taken} uses. */
  static String fresh(String base, java.util.Collection<String> taken) {
    String name = base;
    for (int i = 1; taken.contains(name); i++) {
      name = base + i;
    }
    return name;
  }
}
