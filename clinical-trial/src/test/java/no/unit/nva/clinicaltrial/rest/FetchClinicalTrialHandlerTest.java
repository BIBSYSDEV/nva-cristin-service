package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_BAD_GATEWAY;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.norwegianOrganization;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organizationsLookingUp;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.contributorAffiliatedWith;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.manager;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectWithContributors;
import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomCustomer;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.unitIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

import com.amazonaws.services.lambda.runtime.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.ClinicalTrialResponse;
import no.unit.nva.clinicaltrial.service.ClinicalTrialService;
import no.unit.nva.clinicaltrial.service.OrganizationLookup;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.stubs.FakeContext;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.core.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zalando.problem.Problem;

class FetchClinicalTrialHandlerTest {

  private static final String PROJECT_IDENTIFIER = "identifier";
  private static final String NEGATIVE_PROJECT_ID = "-5";
  private static final String ETAG = "ETag";
  private static final String ACCESS_CONTROL_EXPOSE_HEADERS = "Access-Control-Expose-Headers";

  private PersonIdentifier projectManagerIdentifier;
  private ProjectIdentifier projectIdentifier;
  private ClinicalTrialRepository repository;
  private ByteArrayOutputStream output;
  private FetchClinicalTrialHandler handler;

  @BeforeEach
  void setUp() {
    projectManagerIdentifier = randomPersonIdentifier();
    projectIdentifier = randomProjectIdentifier();
    repository = LocalDynamoDbTable.init();
    var service =
        new ClinicalTrialService(
            _ -> projectManagedBy(projectManagerIdentifier), organizationsLookingUp(), repository);
    output = new ByteArrayOutputStream();
    handler = new FetchClinicalTrialHandler(service, new Environment());
  }

  @Test
  void shouldReturnOkWhenProjectHasClinicalTrial() throws Exception {
    persistClinicalTrial();

    handler.handleRequest(request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, ClinicalTrialResponse.class).getStatusCode(),
        is(HTTP_OK));
  }

  @Test
  void shouldReturnVersionAsEntityTag() throws Exception {
    persistClinicalTrial();

    handler.handleRequest(request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, ClinicalTrialResponse.class)
            .getHeaders()
            .get(ETAG),
        is("\"1\""));
  }

  @Test
  void shouldExposeEntityTagHeader() throws Exception {
    persistClinicalTrial();

    handler.handleRequest(request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, ClinicalTrialResponse.class)
            .getHeaders()
            .get(ACCESS_CONTROL_EXPOSE_HEADERS),
        is(ETAG));
  }

  @Test
  void shouldServeOrganizationsThatMayReportInclusions() throws Exception {
    persistClinicalTrial();
    var institution = randomInstitutionIdentifier();
    var affiliation = unitIdentifier(institution, 1);
    var project =
        projectWithContributors(
            manager(projectManagerIdentifier), contributorAffiliatedWith(affiliation));
    var handlerServingOrganizations =
        new FetchClinicalTrialHandler(
            new ClinicalTrialService(
                _ -> project,
                organizationsLookingUp(norwegianOrganization(affiliation)),
                repository),
            new Environment());

    handlerServingOrganizations.handleRequest(
        request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, ClinicalTrialResponse.class)
            .getBodyObject(ClinicalTrialResponse.class)
            .organizations(),
        hasSize(1));
  }

  @Test
  void shouldReturnBadGatewayWhenOrganizationsApiIsUnavailable() throws Exception {
    persistClinicalTrial();
    var project =
        projectWithContributors(
            manager(projectManagerIdentifier),
            contributorAffiliatedWith(randomInstitutionIdentifier()));
    var handlerWithUnavailableApi =
        new FetchClinicalTrialHandler(
            new ClinicalTrialService(
                _ -> project,
                new OrganizationLookup(_ -> {
                  throw new BadGatewayException(randomString());
                }),
                repository),
            new Environment());

    handlerWithUnavailableApi.handleRequest(
        request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_GATEWAY));
  }

  @Test
  void shouldReturnNotFoundWhenProjectHasNoClinicalTrial() throws Exception {
    handler.handleRequest(request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_NOT_FOUND));
  }

  @Test
  void shouldReturnForbiddenWhenCallerIsNotGrantedAccessToProject() throws Exception {
    persistClinicalTrial();

    handler.handleRequest(request(projectIdentifier, randomPersonIdentifier()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_FORBIDDEN));
  }

  @Test
  void shouldReturnBadGatewayWhenProjectsApiIsUnavailable() throws Exception {
    var handlerWithUnavailableApi =
        new FetchClinicalTrialHandler(
            new ClinicalTrialService(
                _ -> {
                  throw new BadGatewayException(randomString());
                },
                organizationsLookingUp(),
                repository),
            new Environment());

    handlerWithUnavailableApi.handleRequest(
        request(projectIdentifier, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_GATEWAY));
  }

  @Test
  void shouldReturnBadRequestWhenProjectIdentifierIsNotCristinIdentifier() throws Exception {
    handler.handleRequest(request(randomString(), projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_REQUEST));
  }

  @Test
  void shouldReturnBadRequestWhenProjectIdentifierIsNegative() throws Exception {
    handler.handleRequest(
        request(NEGATIVE_PROJECT_ID, projectManagerIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_REQUEST));
  }

  private void persistClinicalTrial() throws Exception {
    repository.save(randomUser(), new ClinicalTrial(projectIdentifier, Reportable.YES, null));
  }

  private InputStream request(ProjectIdentifier project, PersonIdentifier personIdentifier)
      throws Exception {
    return request(project.value(), personIdentifier);
  }

  private InputStream request(String project, PersonIdentifier personIdentifier) throws Exception {
    return new HandlerRequestBuilder<Void>(dtoObjectMapper)
        .withPathParameters(Map.of(PROJECT_IDENTIFIER, project))
        .withUserName(randomString())
        .withPersonCristinId(personId(personIdentifier))
        .withCurrentCustomer(randomCustomer())
        .build();
  }

  private Context context() {
    return new FakeContext();
  }
}
