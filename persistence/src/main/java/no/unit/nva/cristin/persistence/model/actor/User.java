package no.unit.nva.cristin.persistence.model.actor;

import static java.util.stream.Collectors.toSet;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;

public record User(
    String username,
    PersonIdentifier personIdentifier,
    CustomerIdentifier customerIdentifier,
    Set<Grant> grants)
    implements Actor {

  @Override
  public String name() {
    return username;
  }

  @Override
  public ActorType kind() {
    return ActorType.USER;
  }

  public User {
    grants = Objects.isNull(grants) ? Set.of() : Set.copyOf(grants);
  }

  public User withGrant(Grant grant) {
    return new User(
        username,
        personIdentifier,
        customerIdentifier,
        Stream.concat(grants.stream(), Stream.of(grant)).collect(toSet()));
  }
}
