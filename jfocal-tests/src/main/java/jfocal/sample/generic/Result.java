package jfocal.sample.generic;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public sealed interface Result<T extends @Nullable Object> {
  record Ok<T extends @Nullable Object>(T value) implements Result<T> {}

  record Err<T extends @Nullable Object>(String message) implements Result<T> {}
}
