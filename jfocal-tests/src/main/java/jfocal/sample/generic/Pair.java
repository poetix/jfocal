package jfocal.sample.generic;

import jfocal.Focus;

@Focus
public record Pair<A, B>(A first, B second) {}
