package jfocal.processor;

/** The four optic kinds, ordered from strongest to weakest. */
enum Kind {
  LENS("Lens"),
  PRISM("Prism"),
  AFFINE("Affine"),
  TRAVERSAL("Traversal");

  /** Simple name: of the core interface, of the nested path class, and the path-wrapper suffix. */
  final String simple;

  Kind(String simple) {
    this.simple = simple;
  }

  /** The core optic interface, fully qualified. */
  String iface() {
    return "jfocal." + simple;
  }

  /** The core base class for path classes of this kind. */
  String pathBase() {
    return "jfocal.path." + simple + "Path";
  }

  /** The kind of {@code this.then(edge)}: the weaker of the two. */
  Kind then(Kind edge) {
    if (this == TRAVERSAL || edge == TRAVERSAL) {
      return TRAVERSAL;
    }
    if (this == edge && (this == LENS || this == PRISM)) {
      return this;
    }
    return AFFINE;
  }

  /** The kind reached by {@code nonNull()} or {@code at(...)} from a path of this kind. */
  Kind partial() {
    return this == TRAVERSAL ? TRAVERSAL : AFFINE;
  }
}
