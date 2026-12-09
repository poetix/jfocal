package jfocal.sample.people;

import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public record Address(String street, @Nullable String postcode, City city) {}
