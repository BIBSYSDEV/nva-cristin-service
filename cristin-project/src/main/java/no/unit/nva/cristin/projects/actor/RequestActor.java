package no.unit.nva.cristin.projects.actor;

import static java.util.stream.Collectors.toSet;
import static no.unit.nva.cristin.persistence.model.Grant.APPLICATION_ADMIN;
import static no.unit.nva.cristin.persistence.model.Grant.CLINICAL_TRIAL_ADMIN;
import static nva.commons.apigateway.AccessRight.MANAGE_ALL_PROJECTS;
import static nva.commons.apigateway.AccessRight.MANAGE_CLINICAL_TRIALS_ALL;
import static nva.commons.core.attempt.Try.attempt;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.persistence.model.actor.Client;
import no.unit.nva.cristin.persistence.model.actor.ClientType;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;

public final class RequestActor {

  private static final String MISSING_CLIENT_IDENTIFIER =
      "Caller must be identified by a client identifier";
  private static final String INVALID_PERSON_IDENTIFIER =
      "Caller must be identified by a Cristin person URI";
  private static final String INVALID_CUSTOMER_IDENTIFIER =
      "Caller must act on behalf of a customer identified by a customer URI";

  private RequestActor() {}

  public static Actor fromRequestInfo(RequestInfo requestInfo) throws ApiGatewayException {
    return isMachineClient(requestInfo) ? clientFrom(requestInfo) : userFrom(requestInfo);
  }

  private static boolean isMachineClient(RequestInfo requestInfo) {
    return requestInfo.clientIsInternalBackend() || requestInfo.clientIsThirdParty();
  }

  private static Client clientFrom(RequestInfo requestInfo) throws ApiGatewayException {
    var clientType = clientTypeOf(requestInfo);
    var customerIdentifier = customerIdentifierOf(requestInfo);
    var organization = organizationOf(requestInfo);
    return requestInfo
        .getClientId()
        .map(clientId -> new Client(clientId, clientType, customerIdentifier, organization))
        .orElseThrow(() -> new BadRequestException(MISSING_CLIENT_IDENTIFIER));
  }

  private static ClientType clientTypeOf(RequestInfo requestInfo) {
    if (requestInfo.clientIsInternalBackend()) {
      return ClientType.BACKEND;
    } else if (requestInfo.clientIsThirdParty()) {
      return ClientType.THIRD_PARTY;
    }
    return null;
  }

  private static User userFrom(RequestInfo requestInfo) throws ApiGatewayException {
    return new User(
        requestInfo.getUserName(),
        personIdentifierOf(requestInfo),
        customerIdentifierOf(requestInfo),
        organizationOf(requestInfo),
        grantsOf(requestInfo));
  }

  private static PersonIdentifier personIdentifierOf(RequestInfo requestInfo)
      throws ApiGatewayException {
    var personId = requestInfo.getPersonCristinId();
    return attempt(() -> PersonIdentifier.fromUri(personId))
        .orElseThrow(_ -> new BadRequestException(INVALID_PERSON_IDENTIFIER));
  }

  private static CustomerIdentifier customerIdentifierOf(RequestInfo requestInfo)
      throws ApiGatewayException {
    var customer = requestInfo.getCurrentCustomer();
    return attempt(() -> CustomerIdentifier.fromUri(customer))
        .orElseThrow(_ -> new BadRequestException(INVALID_CUSTOMER_IDENTIFIER));
  }

  private static OrganizationIdentifier organizationOf(RequestInfo requestInfo) {
    return requestInfo
        .getTopLevelOrgCristinId()
        .flatMap(uri -> attempt(() -> OrganizationIdentifier.fromUri(uri)).toOptional())
        .orElse(null);
  }

  private static Set<Grant> grantsOf(RequestInfo requestInfo) {
    return Stream.of(
            requestInfo.userIsAuthorized(MANAGE_CLINICAL_TRIALS_ALL) ? CLINICAL_TRIAL_ADMIN : null,
            requestInfo.userIsAuthorized(MANAGE_ALL_PROJECTS) ? APPLICATION_ADMIN : null)
        .filter(Objects::nonNull)
        .collect(toSet());
  }
}
