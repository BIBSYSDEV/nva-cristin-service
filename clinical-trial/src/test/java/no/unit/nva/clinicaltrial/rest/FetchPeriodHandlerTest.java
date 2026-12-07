package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_BAD_GATEWAY;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomCustomer;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static nva.commons.apigateway.AccessRight.MANAGE_CUSTOMERS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import com.amazonaws.services.lambda.runtime.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.FetchPeriodResponse;
import no.unit.nva.clinicaltrial.service.PeriodService;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.stubs.FakeContext;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.core.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zalando.problem.Problem;

class FetchPeriodHandlerTest {

  private static final String IDENTIFIER = "identifier";
  private static final String ETAG = "ETag";
  private static final String ACCESS_CONTROL_EXPOSE_HEADERS = "Access-Control-Expose-Headers";
  private static final String PERIOD_ID = randomPeriodYear();

  private ClinicalTrialRepository repository;
  private ByteArrayOutputStream output;
  private FetchPeriodHandler handler;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.init();
    output = new ByteArrayOutputStream();
    handler = new FetchPeriodHandler(new PeriodService(repository), new Environment());
  }

  @Test
  void shouldReturnPeriod() throws Exception {
    repository.save(randomUser(), new Period(PERIOD_ID, null));

    handler.handleRequest(applicationAdminRequest(PERIOD_ID), output, context());

    var response = GatewayResponse.fromOutputStream(output, FetchPeriodResponse.class);
    assertThat(response.getStatusCode(), is(HTTP_OK));
    assertThat(response.getBodyObject(FetchPeriodResponse.class).identifier(), is(PERIOD_ID));
  }

  @Test
  void shouldReturnVersionAsEntityTag() throws Exception {
    repository.save(randomUser(), new Period(PERIOD_ID, null));

    handler.handleRequest(applicationAdminRequest(PERIOD_ID), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, FetchPeriodResponse.class).getHeaders().get(ETAG),
        is("\"1\""));
  }

  @Test
  void shouldExposeEntityTagHeader() throws Exception {
    repository.save(randomUser(), new Period(PERIOD_ID, null));

    handler.handleRequest(applicationAdminRequest(PERIOD_ID), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, FetchPeriodResponse.class)
            .getHeaders()
            .get(ACCESS_CONTROL_EXPOSE_HEADERS),
        is(ETAG));
  }

  @Test
  void shouldReturnNotFoundWhenPeriodDoesNotExist() throws Exception {
    handler.handleRequest(applicationAdminRequest(PERIOD_ID), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_NOT_FOUND));
  }

  @Test
  void shouldReturnBadGatewayWhenServiceIsUnreachable() throws Exception {
    var handlerWithFailingService = new FetchPeriodHandler(failingService(), new Environment());

    handlerWithFailingService.handleRequest(applicationAdminRequest(PERIOD_ID), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_GATEWAY));
  }

  @Test
  void shouldReturnForbiddenWhenCallerHasNoAdminGrant() throws Exception {
    handler.handleRequest(requestWithoutAccessRight(PERIOD_ID), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_FORBIDDEN));
  }

  private PeriodService failingService() {
    return new PeriodService(repository) {
      @Override
      public Period find(String periodIdentifier, Actor actor) {
        throw new IllegalStateException(randomString());
      }
    };
  }

  private InputStream applicationAdminRequest(String periodIdentifier) throws Exception {
    var customer = randomCustomer();
    return requestBuilder(periodIdentifier, customer)
        .withAccessRights(customer, MANAGE_CUSTOMERS)
        .build();
  }

  private InputStream requestWithoutAccessRight(String periodIdentifier) throws Exception {
    return requestBuilder(periodIdentifier, randomCustomer()).build();
  }

  private HandlerRequestBuilder<Void> requestBuilder(String identifier, URI customer) {
    return new HandlerRequestBuilder<Void>(dtoObjectMapper)
        .withPathParameters(Map.of(IDENTIFIER, identifier))
        .withUserName(randomString())
        .withPersonCristinId(personId(randomPersonIdentifier()))
        .withCurrentCustomer(customer);
  }

  private Context context() {
    return new FakeContext();
  }
}
