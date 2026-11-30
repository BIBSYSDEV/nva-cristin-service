package no.unit.nva.clinicaltrial.persistence.dao;

import static java.util.stream.Collectors.toSet;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DaoTest {

  @Test
  void shouldRegisterEveryVersionedDaoTypeAsDeserialisableSubtype() {
    var registered = registeredSubtypes();

    var unregistered =
        permittedSubtypes(VersionedDao.class).stream().filter(type -> !registered.contains(type));

    assertThat(unregistered.toList(), is(empty()));
  }

  private static Set<Class<?>> registeredSubtypes() {
    return Arrays.stream(Dao.class.getAnnotation(JsonSubTypes.class).value())
        .map(JsonSubTypes.Type::value)
        .collect(toSet());
  }

  private static Set<Class<?>> permittedSubtypes(Class<?> type) {
    return type.isSealed()
        ? Arrays.stream(type.getPermittedSubclasses())
            .flatMap(permitted -> permittedSubtypes(permitted).stream())
            .collect(toSet())
        : Set.of(type);
  }
}
