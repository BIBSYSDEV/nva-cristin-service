package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_BAD_GATEWAY;
import static java.net.HttpURLConnection.HTTP_CONFLICT;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomCustomer;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static nva.commons.apigateway.AccessRight.MANAGE_ALL_PROJECTS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import com.amazonaws.services.lambda.runtime.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.Map;
import no.unit.nva.clinicaltrial.service.PeriodService;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.stubs.FakeContext;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.core.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zalando.problem.Problem;

class SavePeriodHandlerTest {

  private static final String TABLE_NAME = "clinical-trial";
  private static final String PERIOD_IDENTIFIER = "periodIdentifier";

  private ClinicalTrialRepository repository;
  private ByteArrayOutputStream output;
  private SavePeriodHandler handler;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.repositoryOf(LocalDynamoDbTable.create(TABLE_NAME), TABLE_NAME);
    output = new ByteArrayOutputStream();
    handler = new SavePeriodHandler(new PeriodService(repository), new Environment());
  }

  @Test
  void shouldReturnCreatedWhenApplicationAdminCreatesPeriod() throws Exception {
    handler.handleRequest(applicationAdminRequest(randomPeriodYear()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Void.class).getStatusCode(), is(HTTP_CREATED));
  }

  @Test
  void shouldReturnConflictWhenPeriodAlreadyExists() throws Exception {
    var periodIdentifier = randomPeriodYear();
    handler.handleRequest(
        applicationAdminRequest(periodIdentifier), new ByteArrayOutputStream(), context());

    handler.handleRequest(applicationAdminRequest(periodIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(), is(HTTP_CONFLICT));
  }

  @Test
  void shouldReturnForbiddenWhenCallerIsNotApplicationAdmin() throws Exception {
    handler.handleRequest(requestWithoutAccessRight(randomPeriodYear()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_FORBIDDEN));
  }

  @Test
  void shouldReturnBadGatewayWhenServiceIsUnreachable() throws Exception {
    var handlerWithFailingService = new SavePeriodHandler(failingService(), new Environment());

    handlerWithFailingService.handleRequest(
        applicationAdminRequest(randomPeriodYear()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_GATEWAY));
  }

  private PeriodService failingService() {
    return new PeriodService(repository) {
      @Override
      public void save(Period period, User user) throws ApiGatewayException {
        throw new BadGatewayException(randomString());
      }
    };
  }

  private InputStream applicationAdminRequest(String periodIdentifier) throws Exception {
    var customer = randomCustomer();
    return requestBuilder(periodIdentifier, customer)
        .withAccessRights(customer, MANAGE_ALL_PROJECTS)
        .build();
  }

  private InputStream requestWithoutAccessRight(String periodIdentifier) throws Exception {
    return requestBuilder(periodIdentifier, randomCustomer()).build();
  }

  private HandlerRequestBuilder<Void> requestBuilder(String periodIdentifier, URI customer)
      throws Exception {
    return new HandlerRequestBuilder<Void>(dtoObjectMapper)
        .withPathParameters(Map.of(PERIOD_IDENTIFIER, periodIdentifier))
        .withUserName(randomString())
        .withPersonCristinId(personId(randomPersonIdentifier()))
        .withCurrentCustomer(customer);
  }

  private Context context() {
    return new FakeContext();
  }
}
