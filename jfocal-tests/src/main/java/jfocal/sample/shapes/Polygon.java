package jfocal.sample.shapes;

public sealed interface Polygon extends Shape permits Triangle, Rect {}
