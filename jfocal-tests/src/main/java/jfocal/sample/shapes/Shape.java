package jfocal.sample.shapes;

import jfocal.Focus;

/** Every record in this hierarchy has a {@code colour}, so {@code Shape_.colour()} is a lens. */
@Focus
public sealed interface Shape permits Circle, Square, Polygon {}
