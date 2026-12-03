package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonTypeName;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;

@JsonTypeName("Client")
public record Client(
    String clientIdentifier,
    ClientType clientType,
    CustomerIdentifier customerIdentifier,
    OrganizationIdentifier organizationIdentifier)
    implements Actor {}
