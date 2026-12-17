package no.unit.nva.utils;

import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.testutils.RandomDataGenerator.randomUri;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.RequestInfo;
import nva.commons.core.paths.UriWrapper;
import org.junit.jupiter.api.Test;

class LogUtilsTest {

  private static final String CLIENT_ID = "some-client-id";
  private static final String NOT_PRESENT = "not present";
  private static final Class<?> HANDLER = SomeHandler.class;
  private static final String SCOPES_PATH = "https://api.nva.unit.no/scopes";
  private static final String THIRD_PARTY_SCOPE = SCOPES_PATH + "/third-party/employment-upsert";
  private static final String BACKEND_SCOPE = SCOPES_PATH + "/backend";
  private static final String FRONTEND_SCOPE = SCOPES_PATH + "/frontend";
  private static final URI TOP_ORG =
      UriWrapper.fromUri(randomUri()).addChild("185.90.0.0").getUri();
  private static final URI PERSON_ID = UriWrapper.fromUri(randomUri()).addChild("12345").getUri();

  @Test
  void shouldExtractClientIdFromToken() throws Exception {
    var requestInfo =
        requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper).withClientId(CLIENT_ID));

    assertThat(LogUtils.extractClientId(requestInfo)).isEqualTo(CLIENT_ID);
  }

  @Test
  void shouldReturnNotPresentWhenTokenHasNoClientId() throws Exception {
    var requestInfo = requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper));

    assertThat(LogUtils.extractClientId(requestInfo)).isEqualTo(NOT_PRESENT);
  }

  @Test
  void shouldReturnRequestReceivedLineWithOperationEntityClientIdAndInstitution() throws Exception {
    var requestInfo = thirdPartyRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .isEqualTo(
            "Request received: operation=SomeHandler, entity=THIRD_PARTY,"
                + " clientId=some-client-id, institution=185.90.0.0");
  }

  @Test
  void shouldReturnEntityThirdPartyWhenClientIsThirdParty() throws Exception {
    var requestInfo = thirdPartyRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo)).contains("entity=THIRD_PARTY");
  }

  @Test
  void shouldReturnEntityInternalBackendWhenClientIsInternalBackend() throws Exception {
    var requestInfo =
        requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper).withScope(BACKEND_SCOPE));

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo)).contains("entity=INTERNAL_BACKEND");
  }

  @Test
  void shouldReturnEntityInternalBackendWhenClientIsBothInternalBackendAndThirdParty()
      throws Exception {
    var requestInfo =
        requestInfo(
            new HandlerRequestBuilder<Void>(dtoObjectMapper)
                .withScope(THIRD_PARTY_SCOPE + "," + BACKEND_SCOPE));

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("entity=INTERNAL_BACKEND")
        .doesNotContain("entity=THIRD_PARTY");
  }

  @Test
  void shouldReturnEntityUserWhenRequesterIsUser() throws Exception {
    var requestInfo =
        requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper).withScope(FRONTEND_SCOPE));

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo)).contains("entity=USER");
  }

  @Test
  void shouldReturnOrganizationIdentifierOfTopLevelOrgCristinIdAsInstitution() throws Exception {
    var requestInfo = thirdPartyRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("institution=185.90.0.0")
        .doesNotContain(TOP_ORG.toString());
  }

  @Test
  void shouldReturnRequestReceivedLineWithOperationEntityPersonIdentifierAndInstitution()
      throws Exception {
    var requestInfo = userRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .isEqualTo(
            "Request received: operation=SomeHandler, entity=USER,"
                + " personIdentifier=12345, institution=185.90.0.0");
  }

  @Test
  void shouldReturnPersonIdentifierInsteadOfClientIdWhenRequesterIsUser() throws Exception {
    var requestInfo = userRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("personIdentifier=12345")
        .doesNotContain("clientId");
  }

  @Test
  void shouldReturnClientIdInsteadOfPersonIdentifierWhenClientIsThirdParty() throws Exception {
    var requestInfo = thirdPartyRequestInfo();

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("clientId=some-client-id")
        .doesNotContain("personIdentifier");
  }

  @Test
  void shouldReturnNotPresentWhenThirdPartyTokenHasNoClientIdAndNoTopLevelOrganization()
      throws Exception {
    var requestInfo =
        requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper).withScope(THIRD_PARTY_SCOPE));

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("clientId=not present")
        .contains("institution=not present");
  }

  @Test
  void shouldReturnNotPresentWhenUserTokenHasNoPersonIdentifier() throws Exception {
    var requestInfo =
        requestInfo(new HandlerRequestBuilder<Void>(dtoObjectMapper).withScope(FRONTEND_SCOPE));

    assertThat(LogUtils.requestReceived(HANDLER, requestInfo))
        .contains("personIdentifier=not present");
  }

  private static RequestInfo thirdPartyRequestInfo() throws Exception {
    return requestInfo(
        new HandlerRequestBuilder<Void>(dtoObjectMapper)
            .withScope(THIRD_PARTY_SCOPE)
            .withClientId(CLIENT_ID)
            .withTopLevelCristinOrgId(TOP_ORG));
  }

  private static RequestInfo userRequestInfo() throws Exception {
    return requestInfo(
        new HandlerRequestBuilder<Void>(dtoObjectMapper)
            .withScope(FRONTEND_SCOPE)
            .withPersonCristinId(PERSON_ID)
            .withTopLevelCristinOrgId(TOP_ORG));
  }

  private static RequestInfo requestInfo(HandlerRequestBuilder<Void> builder) throws Exception {
    return RequestInfo.fromRequest(builder.build());
  }

  private static final class SomeHandler {}
}
