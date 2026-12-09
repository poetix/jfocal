package jfocal.sample.people;

import java.util.List;
import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public record Person(
    String name,
    @Nullable String nickname,
    int age,
    Address address,
    @Nullable Address billing,
    List<Address> previous) {}
