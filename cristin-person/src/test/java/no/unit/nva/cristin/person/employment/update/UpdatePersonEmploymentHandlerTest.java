package no.unit.nva.cristin.person.employment.update;

import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD;
import static no.unit.nva.cristin.common.ErrorMessages.invalidFieldParameterMessage;
import static no.unit.nva.cristin.common.client.PatchApiClient.EMPTY_JSON;
import static no.unit.nva.cristin.model.Constants.EMPLOYMENT_ID;
import static no.unit.nva.cristin.model.Constants.OBJECT_MAPPER;
import static no.unit.nva.cristin.model.Constants.PERSON_ID;
import static no.unit.nva.cristin.model.JsonPropertyNames.ORGANIZATION;
import static no.unit.nva.cristin.model.JsonPropertyNames.START_DATE;
import static no.unit.nva.cristin.model.JsonPropertyNames.TYPE;
import static no.unit.nva.cristin.person.model.nva.JsonPropertyNames.FULL_TIME_PERCENTAGE;
import static no.unit.nva.testutils.RandomDataGenerator.randomInteger;
import static no.unit.nva.testutils.RandomDataGenerator.randomUri;
import static nva.commons.apigateway.AccessRight.MANAGE_OWN_AFFILIATION;
import static nva.commons.apigateway.MediaTypes.APPLICATION_PROBLEM_JSON;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static java.util.Objects.nonNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.util.Map;
import no.unit.nva.cristin.person.employment.query.QueryPersonEmploymentClient;
import no.unit.nva.cristin.testing.HttpResponseFaker;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.core.Environment;
import nva.commons.core.ioutils.IoUtils;
import nva.commons.core.paths.UriWrapper;
import org.apache.hc.core5.http.HttpHeaders;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatcher;

public class UpdatePersonEmploymentHandlerTest {

  private static final Map<String, String> validPath =
      Map.of(PERSON_ID, randomIntegerAsString(), EMPLOYMENT_ID, randomIntegerAsString());
  private static final String validJson =
      IoUtils.stringFromResources(Path.of("nvaApiCreateEmploymentRequest.json"));
  private static final String INVALID_URI = "https://example.org/hello";
  private static final String INVALID_VALUE = "hello";
  private static final String END_DATE = "endDate";
  private static final URI TOP_ORG_ID =
      UriWrapper.fromUri(randomUri()).addChild("185.90.0.0").getUri();

  private static final String THIRD_PARTY_SCOPE =
      "https://api.nva.unit.no/scopes/third-party/employment-upsert";
  private static final String THIRD_PARTY_CLIENT_ID = "some-third-party-client-id";
  private static final String CRISTIN_QUERY_RESPONSE_JSON = "cristinQueryEmploymentResponse.json";
  private static final String EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID = "1014";
  private static final String EMPLOYMENT_NOT_AT_INSTITUTION_OF_TOP_ORG_ID = "1016";
  private static final String EMPLOYMENT_NOT_IN_CRISTIN_RESPONSE = "9999";
  private static final URI ORGANIZATION_AT_INSTITUTION_OF_TOP_ORG_ID =
      UriWrapper.fromUri(randomUri()).addChild("185.15.0.0").getUri();
  private static final URI ORGANIZATION_NOT_AT_INSTITUTION_OF_TOP_ORG_ID =
      UriWrapper.fromUri(randomUri()).addChild("20202.0.0.0").getUri();
  private static final String END_DATE_VALUE = "2030-01-01T00:00:00Z";
  private static final String THIRD_PARTY_CAN_NOT_REMOVE_DATA =
      "Third parties can not remove data. Only endDate can be null";

  private static final String PAGE_PARAM = "page";
  private static final String PER_PAGE_PARAM = "per_page";
  private static final int CRISTIN_MAX_PAGE_SIZE = 1000;
  private static final String FIRST_PAGE = "1";
  private static final String SECOND_PAGE = "2";

  private final HttpClient httpClientMock = mock(HttpClient.class);
  private final HttpClient queryHttpClientMock = mock(HttpClient.class);
  private final Environment environment = new Environment();
  private Context context;
  private ByteArrayOutputStream output;
  private UpdatePersonEmploymentHandler handler;

  @BeforeEach
  void setUp() throws IOException, InterruptedException {
    when(httpClientMock.<String>send(any(), any()))
        .thenReturn(new HttpResponseFaker(EMPTY_JSON, 204));
    when(queryHttpClientMock.<String>send(any(), any()))
        .thenReturn(
            new HttpResponseFaker(
                IoUtils.stringFromResources(Path.of(CRISTIN_QUERY_RESPONSE_JSON)), 200));
    UpdatePersonEmploymentClient apiClient = new UpdatePersonEmploymentClient(httpClientMock);
    var queryClient = new QueryPersonEmploymentClient(queryHttpClientMock);
    context = mock(Context.class);
    output = new ByteArrayOutputStream();
    handler = new UpdatePersonEmploymentHandler(apiClient, queryClient, environment);
  }

  @Test
  void shouldReturnNoContentResponseWhenPayloadIsValid() throws IOException {
    var gatewayResponse = sendQuery(validJson);

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
  }

  @Test
  void shouldThrowForbiddenExceptionWhenClientIsNotAuthenticated() throws IOException {
    var gatewayResponse = queryWithoutRequiredAccessRights();

    assertEquals(HttpURLConnection.HTTP_FORBIDDEN, gatewayResponse.getStatusCode());
    assertEquals(
        APPLICATION_PROBLEM_JSON.toString(),
        gatewayResponse.getHeaders().get(HttpHeaders.CONTENT_TYPE));
  }

  @Test
  void shouldThrowBadRequestWhenInvalidPositionCode() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(TYPE, INVALID_URI);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(gatewayResponse.getBody(), containsString(invalidFieldParameterMessage(TYPE)));
  }

  @Test
  void shouldThrowBadRequestWhenInvalidAffiliation() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(ORGANIZATION, INVALID_URI);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(
        gatewayResponse.getBody(), containsString(invalidFieldParameterMessage(ORGANIZATION)));
  }

  @Test
  void shouldThrowBadRequestWhenInvalidDate() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(START_DATE, INVALID_VALUE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(gatewayResponse.getBody(), containsString(invalidFieldParameterMessage(START_DATE)));
  }

  @Test
  void shouldThrowBadRequestWhenNonNullableIsNull() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(START_DATE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(gatewayResponse.getBody(), containsString(invalidFieldParameterMessage(START_DATE)));
  }

  @Test
  void shouldReturnNoContentWhenEndDateIsNull() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(END_DATE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
  }

  @Test
  void shouldThrowBadRequestWhenInvalidFullTimePercentage() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(FULL_TIME_PERCENTAGE, INVALID_VALUE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(
        gatewayResponse.getBody(),
        containsString(invalidFieldParameterMessage(FULL_TIME_PERCENTAGE)));
  }

  @Test
  void shouldThrowBadRequestWhenNoSupportedValuesPresentInJson() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(INVALID_VALUE, INVALID_VALUE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(
        gatewayResponse.getBody(), containsString(ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD));
  }

  @Test
  void shouldAllowNullFullTimePercentageWhenClientIsUserAdministrator() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(FULL_TIME_PERCENTAGE);
    var gatewayResponse = sendQuery(input.toString());

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
  }

  @Test
  void shouldReturnNoContentWhenThirdPartyUpdatesEmploymentAtOwnInstitution()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);
    input.put(ORGANIZATION, ORGANIZATION_AT_INSTITUTION_OF_TOP_ORG_ID.toString());

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
    verify(httpClientMock).send(any(), any());
  }

  @Test
  void shouldReturnNoContentWhenThirdPartyRemovesEndDate() throws IOException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(END_DATE);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
  }

  @Test
  void shouldReturnBadRequestWhenThirdPartySendsNullForOtherFieldThanEndDate()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(FULL_TIME_PERCENTAGE);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(gatewayResponse.getBody(), containsString(THIRD_PARTY_CAN_NOT_REMOVE_DATA));
    verify(httpClientMock, never()).send(any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"startDate", "type", "organization"})
  void shouldReturnThirdPartyErrorWhenThirdPartySendsNullForFieldWithOwnValidation(String field)
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(field);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    assertThat(gatewayResponse.getBody(), containsString(THIRD_PARTY_CAN_NOT_REMOVE_DATA));
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnNotFoundWhenThirdPartyUpdatesEmploymentOfPersonThatDoesNotExist()
      throws IOException, InterruptedException {
    when(queryHttpClientMock.<String>send(any(), any()))
        .thenReturn(new HttpResponseFaker(EMPTY_JSON, HttpURLConnection.HTTP_BAD_REQUEST));
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_NOT_FOUND, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnForbiddenWhenThirdPartyUpdatesEmploymentAtOtherInstitution()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_NOT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_FORBIDDEN, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnForbiddenWhenThirdPartyMovesEmploymentToItsOwnInstitution()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(ORGANIZATION, ORGANIZATION_AT_INSTITUTION_OF_TOP_ORG_ID.toString());

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_NOT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_FORBIDDEN, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnNotFoundWhenThirdPartyUpdatesEmploymentThatDoesNotExist()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);

    var gatewayResponse =
        sendQueryAsThirdParty(input.toString(), EMPLOYMENT_NOT_IN_CRISTIN_RESPONSE, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_NOT_FOUND, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnForbiddenWhenThirdPartyMovesEmploymentToOtherInstitution()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(ORGANIZATION, ORGANIZATION_NOT_AT_INSTITUTION_OF_TOP_ORG_ID.toString());

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_FORBIDDEN, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnBadRequestWhenThirdPartyHasNoTopLevelOrganization()
      throws IOException, InterruptedException {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);

    var gatewayResponse =
        sendQueryAsThirdParty(input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, null);

    assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, gatewayResponse.getStatusCode());
    verify(httpClientMock, never()).send(any(), any());
  }

  @Test
  void shouldReturnNoContentWhenThirdPartyUpdatesOwnEmploymentOnLaterPageInCristin()
      throws IOException, InterruptedException {
    when(queryHttpClientMock.<String>send(argThat(isRequestForPage(FIRST_PAGE)), any()))
        .thenReturn(new HttpResponseFaker(fullPageOfEmploymentsAtOtherInstitution(), 200));
    when(queryHttpClientMock.<String>send(argThat(isRequestForPage(SECOND_PAGE)), any()))
        .thenReturn(
            new HttpResponseFaker(
                IoUtils.stringFromResources(Path.of(CRISTIN_QUERY_RESPONSE_JSON)), 200));
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, END_DATE_VALUE);

    var gatewayResponse =
        sendQueryAsThirdParty(
            input.toString(), EMPLOYMENT_AT_INSTITUTION_OF_TOP_ORG_ID, TOP_ORG_ID);

    assertEquals(HttpURLConnection.HTTP_NO_CONTENT, gatewayResponse.getStatusCode());
    verify(httpClientMock).send(any(), any());
  }

  private static ArgumentMatcher<HttpRequest> isRequestForPage(String page) {
    return request ->
        nonNull(request)
            && request.uri().getQuery().contains(PAGE_PARAM + "=" + page)
            && request.uri().getQuery().contains(PER_PAGE_PARAM + "=" + CRISTIN_MAX_PAGE_SIZE);
  }

  private static String fullPageOfEmploymentsAtOtherInstitution() {
    var employments = OBJECT_MAPPER.createArrayNode();
    for (int i = 0; i < CRISTIN_MAX_PAGE_SIZE; i++) {
      var employment = employments.addObject();
      employment.put("id", String.valueOf(100_000 + i));
      employment.putObject("affiliation").putObject("unit").put("cristin_unit_id", "20202.0.0.0");
    }
    return employments.toString();
  }

  private GatewayResponse<Void> sendQueryAsThirdParty(
      String body, String employmentId, URI topLevelOrganization) throws IOException {
    var builder =
        new HandlerRequestBuilder<String>(OBJECT_MAPPER)
            .withBody(body)
            .withScope(THIRD_PARTY_SCOPE)
            .withClientId(THIRD_PARTY_CLIENT_ID)
            .withPathParameters(
                Map.of(PERSON_ID, randomIntegerAsString(), EMPLOYMENT_ID, employmentId));
    if (topLevelOrganization != null) {
      builder.withTopLevelCristinOrgId(topLevelOrganization);
    }
    try (var input = builder.build()) {
      handler.handleRequest(input, output, context);
    }
    return GatewayResponse.fromOutputStream(output, Void.class);
  }

  private static String randomIntegerAsString() {
    return String.valueOf(randomInteger());
  }

  private GatewayResponse<Void> sendQuery(String body) throws IOException {
    try (var input = createRequest(body)) {
      handler.handleRequest(input, output, context);
    }
    return GatewayResponse.fromOutputStream(output, Void.class);
  }

  private InputStream createRequest(String body) throws JsonProcessingException {
    var customerId = randomUri();

    return new HandlerRequestBuilder<String>(OBJECT_MAPPER)
        .withBody(body)
        .withCurrentCustomer(customerId)
        .withTopLevelCristinOrgId(TOP_ORG_ID)
        .withAccessRights(customerId, MANAGE_OWN_AFFILIATION)
        .withPathParameters(validPath)
        .build();
  }

  private GatewayResponse<Void> queryWithoutRequiredAccessRights() throws IOException {
    try (var input =
        new HandlerRequestBuilder<String>(OBJECT_MAPPER)
            .withBody(EMPTY_JSON)
            .withPathParameters(validPath)
            .build()) {
      handler.handleRequest(input, output, context);
    }
    return GatewayResponse.fromOutputStream(output, Void.class);
  }
}
