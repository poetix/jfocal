package jfocal.sample.shapes;

import java.util.List;
import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public record Drawing(String title, Shape main, List<Shape> layers, @Nullable Shape background) {}
