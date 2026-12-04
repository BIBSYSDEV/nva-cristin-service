package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_BAD_GATEWAY;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomCustomer;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static nva.commons.apigateway.AccessRight.MANAGE_ALL_PROJECTS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;

import com.amazonaws.services.lambda.runtime.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import no.unit.nva.clinicaltrial.rest.model.ListPeriodsResponse;
import no.unit.nva.clinicaltrial.rest.model.PeriodResponse;
import no.unit.nva.clinicaltrial.service.PeriodService;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.stubs.FakeContext;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.core.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zalando.problem.Problem;

class ListPeriodsHandlerTest {

  private static final String TABLE_NAME = "clinical-trial";
  private static final String PERIOD_ID = randomPeriodYear();

  private ClinicalTrialRepository repository;
  private ByteArrayOutputStream output;
  private ListPeriodsHandler handler;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.repositoryOf(LocalDynamoDbTable.create(TABLE_NAME), TABLE_NAME);
    output = new ByteArrayOutputStream();
    handler = new ListPeriodsHandler(new PeriodService(repository), new Environment());
  }

  @Test
  void shouldReturnPeriodsWhenListing() throws Exception {
    repository.save(randomUser(), new Period(PERIOD_ID, null));

    handler.handleRequest(applicationAdminRequest(), output, context());

    var response = GatewayResponse.fromOutputStream(output, ListPeriodsResponse.class);
    assertThat(response.getStatusCode(), is(HTTP_OK));
    assertThat(
        response.getBodyObject(ListPeriodsResponse.class).periods().stream()
            .map(PeriodResponse::identifier)
            .toList(),
        contains(PERIOD_ID));
  }

  @Test
  void shouldReturnBadGatewayWhenPeriodsCannotBeListed() throws Exception {
    var handlerWithFailingService = new ListPeriodsHandler(failingService(), new Environment());

    handlerWithFailingService.handleRequest(applicationAdminRequest(), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_GATEWAY));
  }

  @Test
  void shouldReturnForbiddenWhenCallerIsNotApplicationAdmin() throws Exception {
    handler.handleRequest(requestWithoutAccessRight(), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_FORBIDDEN));
  }

  private PeriodService failingService() {
    return new PeriodService(repository) {
      @Override
      public List<Period> list(User user) {
        throw new IllegalStateException(randomString());
      }
    };
  }

  private InputStream applicationAdminRequest() throws Exception {
    var customer = randomCustomer();
    return requestBuilder(customer).withAccessRights(customer, MANAGE_ALL_PROJECTS).build();
  }

  private InputStream requestWithoutAccessRight() throws Exception {
    return requestBuilder(randomCustomer()).build();
  }

  private HandlerRequestBuilder<Void> requestBuilder(URI customer) throws Exception {
    return new HandlerRequestBuilder<Void>(dtoObjectMapper)
        .withUserName(randomString())
        .withPersonCristinId(personId(randomPersonIdentifier()))
        .withCurrentCustomer(customer);
  }

  private Context context() {
    return new FakeContext();
  }
}
