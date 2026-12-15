package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_CONFLICT;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_NO_CONTENT;
import static java.net.HttpURLConnection.HTTP_PRECON_FAILED;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organizationsLookingUp;
import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomCustomer;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static nva.commons.apigateway.RequestInfoConstants.BACKEND_SCOPE_AS_DEFINED_IN_IDENTITY_SERVICE;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import com.amazonaws.services.lambda.runtime.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.ClinicalTrialRequest;
import no.unit.nva.clinicaltrial.service.ClinicalTrialService;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.cristin.projects.model.nva.Approval;
import no.unit.nva.cristin.projects.model.nva.HealthProjectData;
import no.unit.nva.cristin.projects.model.nva.HealthProjectType;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Person;
import no.unit.nva.cristin.projects.model.nva.ProjectStatus;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.ApprovalStatus;
import no.unit.nva.stubs.FakeContext;
import no.unit.nva.testutils.HandlerRequestBuilder;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.core.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.zalando.problem.Problem;

class SaveClinicalTrialHandlerTest {

  private static final String PROJECT_MANAGER = "ProjectManager";
  private static final String IDENTIFIER = "identifier";
  private static final String IF_MATCH = "If-Match";
  private static final String OUTDATED_VERSION = "7";
  private static final String OPERATION_NAME = "operationName";
  private static final String CREATE_OPERATION_ID = "CreateClinicalTrial";
  private static final String UPDATE_OPERATION_ID = "UpdateClinicalTrial";

  private PersonIdentifier projectManagerIdentifier;
  private ClinicalTrialRepository repository;
  private ByteArrayOutputStream output;
  private SaveClinicalTrialHandler handler;

  @BeforeEach
  void setUp() {
    projectManagerIdentifier = randomPersonIdentifier();
    repository = LocalDynamoDbTable.init();
    var service =
        new ClinicalTrialService(_ -> projectManagedBy(), organizationsLookingUp(), repository);
    output = new ByteArrayOutputStream();
    handler = new SaveClinicalTrialHandler(service, new Environment());
  }

  @Test
  void shouldReturnCreatedWhenProjectManagerCreatesClinicalTrial() throws Exception {
    handler.handleRequest(postRequest(randomProjectIdentifier()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Void.class).getStatusCode(), is(HTTP_CREATED));
  }

  @Test
  void shouldReturnCreatedWhenBackendClientCreatesClinicalTrial() throws Exception {
    var request =
        creating(
                new HandlerRequestBuilder<ClinicalTrialRequest>(dtoObjectMapper)
                    .withBody(new ClinicalTrialRequest(Reportable.YES))
                    .withPathParameters(Map.of(IDENTIFIER, randomProjectIdentifier().value()))
                    .withScope(BACKEND_SCOPE_AS_DEFINED_IN_IDENTITY_SERVICE)
                    .withClientId(randomString())
                    .withCurrentCustomer(randomCustomer()))
            .build();

    handler.handleRequest(request, output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Void.class).getStatusCode(), is(HTTP_CREATED));
  }

  @Test
  void shouldReturnBadRequestNamingValidValuesWhenReportableIsNotValid() throws Exception {
    var request =
        new HandlerRequestBuilder<String>(dtoObjectMapper)
            .withBody("{\"reportable\":\"Maybe\"}")
            .withPathParameters(Map.of(IDENTIFIER, randomProjectIdentifier().value()))
            .withUserName(randomString())
            .withPersonCristinId(personId(projectManagerIdentifier))
            .withCurrentCustomer(randomCustomer())
            .withRequestContextValue(OPERATION_NAME, CREATE_OPERATION_ID)
            .build();

    handler.handleRequest(request, output, context());

    var problem =
        GatewayResponse.fromOutputStream(output, Problem.class).getBodyObject(Problem.class);
    assertThat(problem.getStatus().getStatusCode(), is(HTTP_BAD_REQUEST));
    assertThat(problem.getDetail(), is("Reportable must be Yes, No or Postponed"));
  }

  @Test
  void shouldReturnBadRequestWhenReportableIsMissing() throws Exception {
    var request =
        creating(requestBuilder(randomProjectIdentifier().value(), projectManagerIdentifier, null))
            .build();

    handler.handleRequest(request, output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_REQUEST));
  }

  @Test
  void shouldReturnConflictWhenCreatingClinicalTrialForProjectThatAlreadyHasOne() throws Exception {
    var projectIdentifier = randomProjectIdentifier();
    handler.handleRequest(postRequest(projectIdentifier), new ByteArrayOutputStream(), context());

    handler.handleRequest(postRequest(projectIdentifier), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(), is(HTTP_CONFLICT));
  }

  @Test
  void shouldReturnNoContentWhenProjectManagerUpdatesClinicalTrialWithCurrentVersion()
      throws Exception {
    var projectIdentifier = randomProjectIdentifier();
    handler.handleRequest(postRequest(projectIdentifier), new ByteArrayOutputStream(), context());
    var version = repository.findClinicalTrial(projectIdentifier).orElseThrow().version();

    handler.handleRequest(putRequest(projectIdentifier, version.toString()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Void.class).getStatusCode(), is(HTTP_NO_CONTENT));
  }

  @Test
  void shouldReturnNotFoundWhenUpdatingClinicalTrialForProjectWithoutOne() throws Exception {
    handler.handleRequest(
        putRequest(randomProjectIdentifier(), OUTDATED_VERSION), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_NOT_FOUND));
  }

  @Test
  void shouldReturnPreconditionRequiredWhenUpdatingWithoutIfMatchHeader() throws Exception {
    var projectIdentifier = randomProjectIdentifier();
    handler.handleRequest(postRequest(projectIdentifier), new ByteArrayOutputStream(), context());

    handler.handleRequest(putRequest(projectIdentifier, null), output, context());

    assertThat(GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(), is(428));
  }

  @Test
  void shouldReturnPreconditionFailedWhenUpdatingWithOutdatedVersion() throws Exception {
    var projectIdentifier = randomProjectIdentifier();
    handler.handleRequest(postRequest(projectIdentifier), new ByteArrayOutputStream(), context());

    handler.handleRequest(putRequest(projectIdentifier, OUTDATED_VERSION), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_PRECON_FAILED));
  }

  @Test
  void shouldReturnBadRequestWhenProjectIdentifierIsNotCristinIdentifier() throws Exception {
    handler.handleRequest(postRequest(randomString()), output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_BAD_REQUEST));
  }

  @Test
  void shouldReturnForbiddenWhenCallerIsNotProjectManager() throws Exception {
    var request =
        creating(requestBuilder(randomProjectIdentifier(), randomPersonIdentifier())).build();

    handler.handleRequest(request, output, context());

    assertThat(
        GatewayResponse.fromOutputStream(output, Problem.class).getStatusCode(),
        is(HTTP_FORBIDDEN));
  }

  private InputStream postRequest(ProjectIdentifier projectIdentifier) throws Exception {
    return postRequest(projectIdentifier.value());
  }

  private InputStream postRequest(String projectIdentifier) throws Exception {
    return creating(requestBuilder(projectIdentifier, projectManagerIdentifier)).build();
  }

  private InputStream putRequest(ProjectIdentifier projectIdentifier, String version)
      throws Exception {
    return putRequest(projectIdentifier.value(), version);
  }

  private InputStream putRequest(String projectIdentifier, String version) throws Exception {
    var builder = updating(requestBuilder(projectIdentifier, projectManagerIdentifier));
    return version == null
        ? builder.build()
        : builder.withHeaders(Map.of(IF_MATCH, version)).build();
  }

  private HandlerRequestBuilder<ClinicalTrialRequest> creating(
      HandlerRequestBuilder<ClinicalTrialRequest> builder) {
    return builder.withRequestContextValue(OPERATION_NAME, CREATE_OPERATION_ID);
  }

  private HandlerRequestBuilder<ClinicalTrialRequest> updating(
      HandlerRequestBuilder<ClinicalTrialRequest> builder) {
    return builder.withRequestContextValue(OPERATION_NAME, UPDATE_OPERATION_ID);
  }

  private HandlerRequestBuilder<ClinicalTrialRequest> requestBuilder(
      ProjectIdentifier projectIdentifier, PersonIdentifier personIdentifier) throws Exception {
    return requestBuilder(projectIdentifier.value(), personIdentifier, Reportable.YES);
  }

  private HandlerRequestBuilder<ClinicalTrialRequest> requestBuilder(
      String projectIdentifier, PersonIdentifier personIdentifier) throws Exception {
    return requestBuilder(projectIdentifier, personIdentifier, Reportable.YES);
  }

  private HandlerRequestBuilder<ClinicalTrialRequest> requestBuilder(
      String projectIdentifier, PersonIdentifier personIdentifier, Reportable reportable)
      throws Exception {
    return new HandlerRequestBuilder<ClinicalTrialRequest>(dtoObjectMapper)
        .withBody(new ClinicalTrialRequest(reportable))
        .withPathParameters(Map.of(IDENTIFIER, projectIdentifier))
        .withUserName(randomString())
        .withPersonCristinId(personId(personIdentifier))
        .withCurrentCustomer(randomCustomer());
  }

  private NvaProject projectManagedBy() {
    return new NvaProject.Builder()
        .withContributors(
            List.of(
                new NvaContributor(
                    person(projectManagerIdentifier), List.of(new Role(PROJECT_MANAGER, null)))))
        .withHealthProjectData(new HealthProjectData(HealthProjectType.DRUGSTUDY, null, null))
        .withApprovals(List.of(new Approval(null, null, ApprovalStatus.APPROVED, null, null, null)))
        .withStatus(ProjectStatus.ACTIVE)
        .withStartDate(Instant.parse("2026-03-01T00:00:00Z"))
        .withEndDate(Instant.parse("2026-11-30T00:00:00Z"))
        .build();
  }

  private Person person(PersonIdentifier personIdentifier) {
    return new Person(
        personId(personIdentifier), randomString(), randomString(), randomString(), randomString());
  }

  private Context context() {
    return new FakeContext();
  }
}
