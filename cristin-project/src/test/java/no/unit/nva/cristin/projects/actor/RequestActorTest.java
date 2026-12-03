package no.unit.nva.cristin.projects.actor;

import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.organizationId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import no.unit.nva.cristin.persistence.model.actor.Client;
import no.unit.nva.cristin.persistence.model.actor.ClientType;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.RequestInfo;
import org.junit.jupiter.api.Test;

class RequestActorTest {

  private static final String BACKEND_SCOPE = "https://api.nva.unit.no/scopes/backend";
  private static final String THIRD_PARTY_SCOPE =
      "https://api.nva.unit.no/scopes/third-party/project-upsert";
  private static final String CLIENT_ID = "some-client-id";
  private static final String USERNAME = randomString();
  private static final OrganizationIdentifier ORGANIZATION = randomInstitutionIdentifier();

  @Test
  void shouldBuildBackendClientWhenCallerUsesBackendScope() throws Exception {
    var customer = new CustomerIdentifier(UUID.randomUUID());
    var requestInfo = machineClient(BACKEND_SCOPE, customer);

    assertThat(
        RequestActor.fromRequestInfo(requestInfo),
        is(new Client(CLIENT_ID, ClientType.BACKEND, customer, ORGANIZATION)));
  }

  @Test
  void shouldBuildThirdPartyClientWhenCallerUsesThirdPartyScope() throws Exception {
    var customer = new CustomerIdentifier(UUID.randomUUID());
    var requestInfo = machineClient(THIRD_PARTY_SCOPE, customer);

    assertThat(
        RequestActor.fromRequestInfo(requestInfo),
        is(new Client(CLIENT_ID, ClientType.THIRD_PARTY, customer, ORGANIZATION)));
  }

  @Test
  void shouldBuildBackendClientWhenCallerUsesBothBackendAndThirdPartyScopes() throws Exception {
    var customer = new CustomerIdentifier(UUID.randomUUID());
    var requestInfo = machineClient(THIRD_PARTY_SCOPE + "," + BACKEND_SCOPE, customer);

    assertThat(
        RequestActor.fromRequestInfo(requestInfo),
        is(new Client(CLIENT_ID, ClientType.BACKEND, customer, ORGANIZATION)));
  }

  @Test
  void shouldBuildUserWhenCallerIsAPerson() throws Exception {
    var personIdentifier = randomPersonIdentifier();
    var customer = new CustomerIdentifier(UUID.randomUUID());
    var requestInfo =
        request(builder ->
            builder
                .withUserName(USERNAME)
                .withPersonCristinId(personId(personIdentifier))
                .withCurrentCustomer(customer.toId(DOMAIN_NAME))
                .withTopLevelCristinOrgId(organizationId(ORGANIZATION)));

    assertThat(
        RequestActor.fromRequestInfo(requestInfo),
        is(new User(USERNAME, personIdentifier, customer, ORGANIZATION, Set.of())));
  }

  private static RequestInfo machineClient(String scope, CustomerIdentifier customer)
      throws Exception {
    return request(builder ->
        builder
            .withScope(scope)
            .withClientId(CLIENT_ID)
            .withCurrentCustomer(customer.toId(DOMAIN_NAME))
            .withTopLevelCristinOrgId(organizationId(ORGANIZATION)));
  }

  private static RequestInfo request(UnaryOperator<HandlerRequestBuilder<Void>> customizer)
      throws Exception {
    return RequestInfo.fromRequest(
        customizer.apply(new HandlerRequestBuilder<>(dtoObjectMapper)).build());
  }
}
