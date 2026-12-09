package jfocal.sample.generic;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

/** A type parameter named {@code S}, to check the path classes pick another name. */
@Focus
public record Box<S extends @Nullable Object>(S value, String label) {}
