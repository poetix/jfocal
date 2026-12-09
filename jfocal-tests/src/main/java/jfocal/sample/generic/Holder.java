package jfocal.sample.generic;

import jfocal.Focus;
import jfocal.sample.people.Address;
import org.jspecify.annotations.Nullable;

@Focus
public record Holder(
    Pair<String, Address> pair, Result<Address> result, Box<@Nullable String> box) {}
