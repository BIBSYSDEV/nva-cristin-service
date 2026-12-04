package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonTypeName;
import java.util.Set;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;

@JsonTypeName("Client")
public record Client(
    String clientIdentifier,
    ClientType clientType,
    CustomerIdentifier customerIdentifier,
    OrganizationIdentifier organizationIdentifier)
    implements Actor {

  @Override
  public Set<Grant> grants() {
    return ClientType.BACKEND == clientType ? Set.of(Grant.BACKEND_CLIENT) : Set.of();
  }
}
