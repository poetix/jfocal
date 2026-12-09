package jfocal.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jfocal.sample.people.Address;
import jfocal.sample.people.City;
import jfocal.sample.people.Company;
import jfocal.sample.people.Person;

/** Test data: a company with {@code staff} employees, each with two previous addresses. */
final class Data {
  private Data() {}

  static Person person(int i) {
    City city = new City("City" + (i % 50), "UK");
    return new Person(
        "P" + i, null, 20 + i % 40, new Address(i + " High St", "N" + i, city), null,
        List.of(new Address("old " + i, null, city), new Address("older " + i, null, city)));
  }

  static Company company(int staff) {
    List<Person> people = new ArrayList<>(staff);
    for (int i = 0; i < staff; i++) {
      people.add(person(i));
    }
    return new Company("Acme", person(-1), List.copyOf(people), Map.of("hq", person(-2).address()), Set.of("a"), List.of());
  }
}
