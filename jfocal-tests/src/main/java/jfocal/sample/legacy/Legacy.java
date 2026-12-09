package jfocal.sample.legacy;

import jfocal.Focus;
import jfocal.sample.people.Address;
import org.jspecify.annotations.NonNull;

/** Unannotated components here are assumed nullable; {@code @NonNull} opts out. */
@Focus
public record Legacy(String name, @NonNull String id, Address address, int count) {}
