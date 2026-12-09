package jfocal.sample.shapes;

import jfocal.Focus;

/** A recursive sum type. */
@Focus
public sealed interface Tree {
  record Leaf(int value) implements Tree {}

  record Node(Tree left, Tree right) implements Tree {}
}
