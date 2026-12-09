package jfocal.sample.people;

import java.util.List;
import java.util.Map;
import java.util.Set;
import jfocal.Focus;
import org.jspecify.annotations.Nullable;

@Focus
public record Company(
    String name,
    Person ceo,
    List<Person> staff,
    Map<String, Address> sites,
    Set<String> tags,
    List<@Nullable Person> desks) {}
