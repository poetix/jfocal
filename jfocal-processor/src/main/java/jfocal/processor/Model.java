package jfocal.processor;

import java.util.List;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;

/** What the processor knows about one type that gets a companion. */
sealed interface Model {

  /** The type the companion is for. */
  TypeElement element();

  /** The type with its own type variables as arguments, such as {@code Pair<A, B>}. */
  DeclaredType self();

  /**
   * A record component, or a component shared by every record in a sealed hierarchy.
   *
   * @param name the component name
   * @param type its type, with type variables of the companion's type substituted
   * @param nullable whether the component may be null (see {@link Nullness})
   */
  record Component(String name, TypeMirror type, boolean nullable) {}

  /**
   * A permitted subtype of a sealed type.
   *
   * @param method the name of the prism method
   * @param type the subtype, instantiated with the sealed type's type variables
   */
  record Variant(String method, DeclaredType type) {
    TypeElement element() {
      return (TypeElement) type.asElement();
    }
  }

  /** A record: one lens per component. */
  record Product(TypeElement element, DeclaredType self, List<Component> components)
      implements Model {}

  /**
   * A sealed type: one prism per permitted subtype, and one lens per component shared by every
   * record in the hierarchy.
   *
   * @param leaves the records reached through the hierarchy, used to build the shared lenses
   */
  record Sum(
      TypeElement element,
      DeclaredType self,
      List<Variant> variants,
      List<Component> shared,
      List<Leaf> leaves)
      implements Model {}

  /**
   * A record at the bottom of a sealed hierarchy.
   *
   * @param type the record type, instantiated with the root sealed type's type variables
   * @param components its components, in declaration order
   */
  record Leaf(DeclaredType type, List<Component> components) {}
}
