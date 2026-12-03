package no.unit.nva.cristin.persistence.model.actor;

import static java.util.stream.Collectors.toSet;

import com.fasterxml.jackson.annotation.JsonTypeName;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;

@JsonTypeName("User")
public record User(
    String username,
    PersonIdentifier personIdentifier,
    CustomerIdentifier customerIdentifier,
    OrganizationIdentifier organizationIdentifier,
    Set<Grant> grants)
    implements Actor {

  public User {
    grants = Objects.isNull(grants) ? Set.of() : Set.copyOf(grants);
  }

  public User withGrant(Grant grant) {
    return new User(
        username,
        personIdentifier,
        customerIdentifier,
        organizationIdentifier,
        Stream.concat(grants.stream(), Stream.of(grant)).collect(toSet()));
  }
}
