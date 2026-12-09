package jfocal.sample.graph;

import java.util.Map;
import jfocal.Focus;

/**
 * A node whose children live in a map. The record cannot copy the map defensively (that is the
 * point), so a mutable map can make a node its own descendant.
 */
@Focus
public record Node(String name, Map<String, Node> children) {
  /** Identity-based, so a cyclic graph can be compared and printed without overflowing. */
  @Override
  public String toString() {
    return "Node(" + name + ", " + children.keySet() + ")";
  }
}
