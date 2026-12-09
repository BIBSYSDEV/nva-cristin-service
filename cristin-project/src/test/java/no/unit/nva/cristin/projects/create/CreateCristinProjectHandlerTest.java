package no.unit.nva.cristin.projects.create;

import static java.net.HttpURLConnection.HTTP_BAD_GATEWAY;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_CONFLICT;
import static java.net.HttpURLConnection.HTTP_CREATED;
import static java.net.HttpURLConnection.HTTP_FORBIDDEN;
import static java.util.Objects.isNull;
import static no.unit.nva.common.IdCreatedLogger.CLIENT_CREATED_RESOURCE_TEMPLATE;
import static no.unit.nva.cristin.common.ErrorMessages.LINKED_APPROVALS_NOT_VALID;
import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.model.Constants.OBJECT_MAPPER;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.organizationId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.personId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomApprovalIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.SOME_UNIT_IDENTIFIER;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomApprovals;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomContributorWithUnitAffiliation;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomContributorWithoutUnitAffiliation;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomMinimalNvaProject;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomNvaProject;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomOrganization;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomPerson;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.someOrganizationFromUnitIdentifier;
import static no.unit.nva.cristin.projects.model.nva.ClinicalTrialPhase.PHASE_ONE;
import static no.unit.nva.cristin.projects.model.nva.ClinicalTrialPhase.PHASE_THREE;
import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.DRUGSTUDY;
import static no.unit.nva.testutils.RandomDataGenerator.randomInstant;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static no.unit.nva.testutils.RandomDataGenerator.randomUri;
import static no.unit.nva.utils.UriUtils.extractLastPathElement;
import static nva.commons.apigateway.AccessRight.MANAGE_OWN_AFFILIATION;
import static nva.commons.apigateway.AccessRight.MANAGE_OWN_RESOURCES;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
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
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import no.unit.nva.common.IdCreatedLogger;
import no.unit.nva.cristin.model.CristinDateInfo;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.cristin.projects.create.CreateCristinProjectValidator.ValidatedResult;
import no.unit.nva.cristin.projects.model.cristin.CristinClinicalTrialPhaseBuilder;
import no.unit.nva.cristin.projects.model.cristin.CristinHealthProjectTypeBuilder;
import no.unit.nva.cristin.projects.model.cristin.CristinProject;
import no.unit.nva.cristin.projects.model.nva.Approval;
import no.unit.nva.cristin.projects.model.nva.ApprovalAuthority;
import no.unit.nva.cristin.projects.model.nva.HealthProjectData;
import no.unit.nva.cristin.projects.model.nva.HealthProjectType;
import no.unit.nva.cristin.projects.model.nva.LinkedApproval;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.cristin.testing.HttpResponseFaker;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.DateInfo;
import no.unit.nva.model.Organization;
import no.unit.nva.testutils.HandlerRequestBuilder;
import no.unit.nva.utils.UriUtils;
import nva.commons.apigateway.GatewayResponse;
import nva.commons.core.Environment;
import nva.commons.core.ioutils.IoUtils;
import nva.commons.logutils.LogRecorder;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.zalando.problem.Problem;

class CreateCristinProjectHandlerTest {

  public static final String NO_ACCESS = "NoAccess";
  public static final String ILLEGAL_CONTRIBUTOR_ROLE = "illegalContributorRole";
  public static final String INVALIDVALUE = "INVALIDVALUE";
  public static final String API_REQUEST_ONE_NVA_PROJECT_JSON = "nvaApiPostRequestOneProject.json";
  public static final String CLINICAL_TRIAL_PHASE_JSON_FIELD = "\"clinicalTrialPhase\": \"%s\"";
  public static final String SUPPLIED_CLINICAL_TRIAL_PHASE_IS_NOT_VALID =
      "Supplied ClinicalTrialPhase is not valid";
  public static final String HEALTH_PROJECT_TYPE_JSON_FIELD = "\"type\": \"%s\"";
  public static final String SUPPLIED_HEALTH_PROJECT_TYPE_IS_NOT_VALID =
      "Supplied HealthProjectType is not valid";
  public static final boolean IS_EXEMPT_FROM_PUBLIC_DISCLOSURE = true;
  public static final URI CRISTIN_PERSON_ID =
      URI.create("https://api.dev.nva.aws.unit.no/cristin/person/12345");
  public static final URI CRISTIN_ORG_ID =
      URI.create("https://api.dev.nva.aws.unit.no/cristin/organization/20754.0.0.0");

  private final Environment environment = new Environment();
  private static final String CREATED_PROJECT_IDENTIFIER = "111222";
  private static final String CALLER_USERNAME = randomString();
  private static final PersonIdentifier CALLER_PERSON_IDENTIFIER = randomPersonIdentifier();
  private static final OrganizationIdentifier CALLER_ORGANIZATION = randomInstitutionIdentifier();
  private static final CustomerIdentifier CALLER_CUSTOMER =
      new CustomerIdentifier(UUID.randomUUID());

  private ClinicalTrialRepository repository;
  private Context context;
  private ByteArrayOutputStream output;
  private HttpClient mockHttpClient;
  private CreateCristinProjectHandler handler;

  @BeforeEach
  void setUp() {
    context = mock(Context.class);
    output = new ByteArrayOutputStream();
    mockHttpClient = mock(HttpClient.class);
    CreateCristinProjectApiClient apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    repository = mock(ClinicalTrialRepository.class);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);
  }

  @Test
  void shouldReturn403ForbiddenWhenRequestIsMissingRole() throws Exception {
    var randomNvaProject = randomNvaProject();
    var input =
        new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
            .withBody(randomNvaProject)
            .withRoles(NO_ACCESS)
            .build();
    handler.handleRequest(input, output, context);
    var response = GatewayResponse.fromOutputStream(output, Object.class);

    assertThat(response.getStatusCode(), equalTo(HTTP_FORBIDDEN));
  }

  @Test
  void shouldReturn400BadRequestWhenIdIsDefined() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(randomUri());

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(ValidatedResult.HasId.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenNoTitle() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    randomNvaProject.setTitle(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(ValidatedResult.NoTitle.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenInvalidStartDate() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    randomNvaProject.setStartDate(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(ValidatedResult.InvalidStartDate.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenHasNoContributors() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    randomNvaProject.setContributors(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(ValidatedResult.HasNoContributors.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenMissingFields() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    randomNvaProject.setCoordinatingInstitution(null);
    randomNvaProject.setContributors(null);
    randomNvaProject.setStartDate(null);
    randomNvaProject.setEndDate(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(
        response.getBody(),
        containsString(ValidatedResult.HasNoCoordinatingOrganization.getLabel()));
    assertThat(response.getBody(), containsString(ValidatedResult.HasNoContributors.getLabel()));
    assertThat(response.getBody(), containsString(ValidatedResult.InvalidStartDate.getLabel()));
    assertThat(response.getBody(), containsString(ValidatedResult.InvalidEndDate.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenHasNoCoordinatingOrganization() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    randomNvaProject.setCoordinatingInstitution(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(
        response.getBody(),
        containsString(ValidatedResult.HasNoCoordinatingOrganization.getLabel()));
  }

  @Test
  void shouldReturn400BadRequestWhenIllegalRoleValueInInput() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setContributors(List.of(nvaContributorWithRole(ILLEGAL_CONTRIBUTOR_ROLE)));
    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
  }

  @Test
  void shouldReturnProjectDataWithNewIdentifierWhenCreated() throws Exception {
    var expected = randomNvaProject();
    expected.setContext(NvaProject.PROJECT_CONTEXT);
    mockUpstreamUsingRequest(expected);

    var identifier = expected.getId(); // We need to put this back after request
    expected.setId(null); // Cannot create with Id
    var response = executeRequest(expected);
    expected.setId(identifier);
    removeFieldsNotSupportedByPost(expected);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
    var actual = response.getBodyObject(NvaProject.class);
    assertNotNull(actual.getId());
    assertThat(actual, equalTo(expected));
  }

  @Test
  void shouldReturnMinimalProjectDataWhenCreatedWithTitleAndStatus() throws Exception {
    var expected = randomMinimalNvaProject();
    expected.setContext(NvaProject.PROJECT_CONTEXT);
    mockUpstreamUsingRequest(expected);

    var requestProject = expected.toCristinProject().toNvaProject();
    requestProject.setId(null); // Cannot create with Id
    var response = executeRequest(requestProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
    var actual = response.getBodyObject(NvaProject.class);
    assertNotNull(actual.getId());
    assertThat(actual, equalTo(expected));
  }

  @Test
  void shouldReturnProjectDataWhenCreatingWithUnitIdentifier()
      throws IOException, InterruptedException {
    var request = nvaProjectUsingUnitIdentifiers();
    mockUpstreamUsingRequest(request);
    var response = executeRequest(request);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));

    var actual = response.getBodyObject(NvaProject.class);

    var actualOrganization = actual.getCoordinatingInstitution();
    var expectedOrganization = request.getCoordinatingInstitution();
    assertThat(actualOrganization, equalTo(expectedOrganization));
    assertThat(actualIdentifierFromOrganization(actualOrganization), equalTo(SOME_UNIT_IDENTIFIER));

    var actualAffiliation = actual.getContributors().get(0).roles().get(0).affiliation();
    var expectedAffiliation = request.getContributors().get(0).roles().get(0).affiliation();
    assertThat(actualAffiliation, equalTo(expectedAffiliation));
    assertThat(actualIdentifierFromOrganization(actualAffiliation), equalTo(SOME_UNIT_IDENTIFIER));
  }

  @Test
  void shouldCreateProjectWithoutNonRequiredFieldContributorAffiliation()
      throws IOException, InterruptedException {
    var request = nvaProjectWithoutContributorAffiliation();
    mockUpstreamUsingRequest(request);
    var response = executeRequest(request);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));

    var actual = response.getBodyObject(NvaProject.class);
    var actualAffiliation = actual.getContributors().get(0).roles().get(0).affiliation();

    assertThat(actualAffiliation, equalTo(null));
  }

  @Test
  void shouldAllowCreationOfProjectWithoutLanguage() throws IOException, InterruptedException {
    var request = randomMinimalNvaProject();
    request.setId(null); // Is not supported for input
    request.setLanguage(null);
    mockUpstreamUsingRequest(request);
    var response = executeRequest(request);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
  }

  @Test
  void shouldReturnBadRequestWhenHealthProjectDataTypePresentButInvalid() throws Exception {
    var json = getProjectPostRequestJsonSample();
    var jsonToReplace = HEALTH_PROJECT_TYPE_JSON_FIELD;

    var expected =
        json.replace(
            String.format(jsonToReplace, DRUGSTUDY.getType()),
            String.format(jsonToReplace, INVALIDVALUE));

    try (var input = getInputStreamFromString(expected)) {
      handler.handleRequest(input, output, context);
    }
    var response = GatewayResponse.fromOutputStream(output, Problem.class);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(SUPPLIED_HEALTH_PROJECT_TYPE_IS_NOT_VALID));
  }

  @Test
  void shouldReturnBadRequestWhenHealthProjectDataClinicalPhasePresentButInvalid()
      throws Exception {
    var json = getProjectPostRequestJsonSample();
    var jsonToReplace = CLINICAL_TRIAL_PHASE_JSON_FIELD;

    var expected =
        json.replace(
            String.format(jsonToReplace, PHASE_THREE.getPhase()),
            String.format(jsonToReplace, INVALIDVALUE));

    try (InputStream input = getInputStreamFromString(expected)) {
      handler.handleRequest(input, output, context);
    }
    var response = GatewayResponse.fromOutputStream(output, Problem.class);

    assertThat(response.getStatusCode(), equalTo(HttpURLConnection.HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(SUPPLIED_CLINICAL_TRIAL_PHASE_IS_NOT_VALID));
  }

  @Test
  void shouldReturnCreatedWhenHealthProjectDataHasPartialData() throws Exception {
    var randomNvaProject = randomNvaProject();
    var healthProjectData = new HealthProjectData(HealthProjectType.OTHERSTUDY, null, null);
    randomNvaProject.setHealthProjectData(healthProjectData);
    mockUpstreamUsingRequest(randomNvaProject);
    randomNvaProject.setId(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
  }

  @Test
  void shouldHaveProjectWithHealthDataAddedAndSentToUpstream() throws Exception {
    var apiClient = createApiClientAndConnectToHandler();

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    var healthProjectData = new HealthProjectData(DRUGSTUDY, null, PHASE_ONE);
    nvaProject.setHealthProjectData(healthProjectData);

    var capturedCristinProject = captureCristinProjectFromApiClient(apiClient, nvaProject);

    var cristinHealthType = capturedCristinProject.getHealthProjectType();
    var nvaHealthType = nvaProject.getHealthProjectData().getType();

    var cristinPhase = capturedCristinProject.getClinicalTrialPhase();
    var nvaPhase = nvaProject.getHealthProjectData().getClinicalTrialPhase();

    assertThat(
        cristinHealthType, equalTo(CristinHealthProjectTypeBuilder.reverseLookup(nvaHealthType)));
    assertThat(cristinPhase, equalTo(CristinClinicalTrialPhaseBuilder.reverseLookup(nvaPhase)));
  }

  @Test
  void shouldReturnBadRequestWhenLinkedApprovalHasNoId() throws Exception {
    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    nvaProject.setLinkedApprovals(List.of(new LinkedApproval(null)));

    mockUpstreamUsingRequest(nvaProject);
    var response = executeRequest(nvaProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(LINKED_APPROVALS_NOT_VALID));
  }

  @Test
  void shouldReturnBadRequestWhenLinkedApprovalIsNull() throws Exception {
    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    nvaProject.setLinkedApprovals(Collections.singletonList(null));

    mockUpstreamUsingRequest(nvaProject);
    var response = executeRequest(nvaProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_BAD_REQUEST));
    assertThat(response.getBody(), containsString(LINKED_APPROVALS_NOT_VALID));
  }

  @Test
  void shouldReturnCreatedWhenApprovalsHasPartialData() throws Exception {
    var randomNvaProject = randomNvaProject();
    var approvalWithOnlySomeFieldsPopulated = approvalWithOnlySomeFieldsPopulated();
    randomNvaProject.setApprovals(List.of(approvalWithOnlySomeFieldsPopulated));
    mockUpstreamUsingRequest(randomNvaProject);
    randomNvaProject.setId(null);

    var response = executeRequest(randomNvaProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
  }

  private Approval approvalWithOnlySomeFieldsPopulated() {
    return new Approval(
        randomInstant(),
        ApprovalAuthority.NORWEGIAN_DIRECTORATE_OF_HEALTH,
        null,
        null,
        randomString(),
        null);
  }

  @Test
  void shouldHaveApprovalsInProjectPayloadWhenSendingToUpstream() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    var expectedApprovals = randomApprovals();
    nvaProject.setApprovals(expectedApprovals);

    mockUpstreamUsingRequest(nvaProject);
    executeRequest(nvaProject);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);
    var actualApprovals = capturedCristinProject.toNvaProject().getApprovals();

    assertThat(actualApprovals, equalTo(expectedApprovals));
  }

  @Test
  void shouldHaveProjectWithExemptFromPublicDisclosureAddedAndSentToUpstream() throws Exception {
    var apiClient = createApiClientAndConnectToHandler();
    var nvaProject = randomMinimalNvaProject();
    nvaProject.setExemptFromPublicDisclosure(IS_EXEMPT_FROM_PUBLIC_DISCLOSURE);
    nvaProject.setId(null);
    var capturedCristinProject = captureCristinProjectFromApiClient(apiClient, nvaProject);

    assertThat(
        capturedCristinProject.getExemptFromPublicDisclosure(),
        equalTo(IS_EXEMPT_FROM_PUBLIC_DISCLOSURE));
  }

  @Test
  void shouldRemoveNameFieldsNotSupportedByPostToUpstream() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);

    mockUpstreamUsingRequest(nvaProject);
    executeRequest(nvaProject);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);

    var projectCategory = capturedCristinProject.getProjectCategories().get(0);
    var keyword = capturedCristinProject.getKeywords().get(0);

    assertThat(projectCategory.getName(), equalTo(null));
    assertThat(keyword.getName(), equalTo(null));
  }

  @Test
  void shouldAddCreatorDataToInput() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    mockUpstreamUsingRequest(nvaProject);
    var input = inputWithClientIdentifiers(nvaProject);
    handler.handleRequest(input, output, context);

    var captor = ArgumentCaptor.forClass(NvaProject.class);
    verify(apiClient).createProjectInCristin(captor.capture());
    var capturedNvaProject = captor.getValue();
    var creator = capturedNvaProject.getCreator();

    assertThat(creator.identity().getId(), equalTo(CRISTIN_PERSON_ID));
    assertThat(creator.roles().get(0).affiliation().getId(), equalTo(CRISTIN_ORG_ID));
  }

  @Test
  void shouldAddCreatorDataToOutputPayload() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    mockUpstreamUsingRequest(nvaProject);
    var input = inputWithClientIdentifiers(nvaProject);

    handler.handleRequest(input, output, context);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);

    var creator = capturedCristinProject.getCreator();
    var actualPerson = creator.cristinPersonId();
    var actualOrg = creator.roles().get(0).getInstitutionUnit().getCristinUnitId();

    assertThat(actualPerson, equalTo(extractLastPathElement(CRISTIN_PERSON_ID)));
    assertThat(actualOrg, equalTo(extractLastPathElement(CRISTIN_ORG_ID)));
  }

  @Test
  void shouldAddCreatorDataToOutputPayloadEvenWithMissingOrganization() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    mockUpstreamUsingRequest(nvaProject);
    var input = inputWithClientIdentifierButNoClientOrganization(nvaProject);

    handler.handleRequest(input, output, context);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);

    var creator = capturedCristinProject.getCreator();
    var actualPerson = creator.cristinPersonId();
    var actualOrg = creator.roles();

    assertThat(actualPerson, equalTo(extractLastPathElement(CRISTIN_PERSON_ID)));
    assertThat(actualOrg, equalTo(null));
  }

  @Test
  void shouldNotAddCreatorDataToOutputWhenPersonIdentifierIsMissing() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    nvaProject.setLinkedApprovals(null);
    mockUpstreamUsingRequest(nvaProject);
    var input = requestWithoutPersonIdentifier(nvaProject);

    handler.handleRequest(input, output, context);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);

    var creator = capturedCristinProject.getCreator();

    assertThat(creator, equalTo(null));
  }

  @Test
  void shouldAddContributorRolesToOutputPayload() throws Exception {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);

    var nvaProject = randomNvaProject();
    nvaProject.setId(null);
    mockUpstreamUsingRequest(nvaProject);

    var contributorOne = nvaContributorWithRole("ProjectManager");
    var contributorTwo = nvaContributorWithRole("LocalProjectManager");
    var contributorThree = nvaContributorWithRole("ProjectParticipant");
    nvaProject.setContributors(List.of(contributorOne, contributorTwo, contributorThree));

    var input = requestWithBodyAndRole(nvaProject);
    handler.handleRequest(input, output, context);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    var capturedCristinProject = OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);

    var matchingFirstRole = hasRole(capturedCristinProject, "PRO_LMANAGER");
    var matchingSecondRole = hasRole(capturedCristinProject, "PRO_MANAGER");
    var matchingThirdRole = hasRole(capturedCristinProject, "PRO_PARTICIPANT");

    assertThat(matchingFirstRole, equalTo(true));
    assertThat(matchingSecondRole, equalTo(true));
    assertThat(matchingThirdRole, equalTo(true));
  }

  @Test
  void shouldReturnForbiddenWhenMissingRequiredAccessRight() throws Exception {
    var randomNvaProject = randomNvaProject();
    var customerId = randomUri();
    var input =
        new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
            .withBody(randomNvaProject)
            .withCurrentCustomer(customerId)
            .withTopLevelCristinOrgId(organizationId(CALLER_ORGANIZATION))
            .build();
    handler.handleRequest(input, output, context);
    var response = GatewayResponse.fromOutputStream(output, Object.class);

    assertThat(response.getStatusCode(), equalTo(HTTP_FORBIDDEN));
  }

  @Test
  void shouldNotAllowUsersWithLegacyAccessRightForBackwardsCompatibility() throws Exception {
    var randomNvaProject = randomNvaProject();
    randomNvaProject.setId(null);
    mockUpstreamUsingRequest(randomNvaProject);
    var customerId = randomUri();
    var input =
        new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
            .withBody(randomNvaProject)
            .withCurrentCustomer(customerId)
            .withTopLevelCristinOrgId(organizationId(CALLER_ORGANIZATION))
            .withAccessRights(customerId, MANAGE_OWN_AFFILIATION)
            .build();
    handler.handleRequest(input, output, context);
    var response = GatewayResponse.fromOutputStream(output, Object.class);

    assertThat(response.getStatusCode(), equalTo(HTTP_FORBIDDEN));
  }

  @Test
  void shouldLogIdentifierOfTheNewlyCreatedResource() throws Exception {
    final var logRecorder = LogRecorder.forClass(IdCreatedLogger.class);

    var expected = randomMinimalNvaProject();
    expected.setContext(NvaProject.PROJECT_CONTEXT);
    var identifier = UriUtils.createNvaProjectId("111222");
    expected.setId(identifier);
    mockUpstreamUsingRequest(expected);

    var requestProject = expected.toCristinProject().toNvaProject();
    requestProject.setId(null); // Cannot create with Id
    var response = executeRequest(requestProject);

    assertThat(response.getStatusCode(), equalTo(HTTP_CREATED));
    Assertions.assertThat(logRecorder.messages())
        .contains(String.format(CLIENT_CREATED_RESOURCE_TEMPLATE, identifier));
  }

  @Test
  void shouldPersistLinkedApprovalsWhenProjectIsCreated() throws Exception {
    var approval = randomApprovalIdentifier();
    var created = projectCreatedAs(CREATED_PROJECT_IDENTIFIER);
    mockUpstreamUsingRequest(created);
    var request = created.toCristinProject().toNvaProject();
    request.setId(null);
    request.setLinkedApprovals(List.of(new LinkedApproval(approval.toId(DOMAIN_NAME))));

    executeRequest(request);

    verify(repository)
        .save(
            caller(),
            new ProjectApprovals(
                ProjectIdentifier.fromValue(CREATED_PROJECT_IDENTIFIER), Set.of(approval), null));
  }

  @Test
  void shouldReturnConflictWhenApprovalsAlreadyExistForCreatedProject() throws Exception {
    var approval = randomApprovalIdentifier();
    var created = projectCreatedAs(CREATED_PROJECT_IDENTIFIER);
    mockUpstreamUsingRequest(created);
    var request = created.toCristinProject().toNvaProject();
    request.setId(null);
    request.setLinkedApprovals(List.of(new LinkedApproval(approval.toId(DOMAIN_NAME))));
    doThrow(new ConditionFailedException(1L)).when(repository).save(any(), any());

    var response = executeRequest(request);

    assertThat(response.getStatusCode(), equalTo(HTTP_CONFLICT));
  }

  @Test
  void shouldReturnBadGatewayWhenCreatedProjectHasNoIdentifier() throws Exception {
    var approval = randomApprovalIdentifier();
    var created = projectCreatedAs(CREATED_PROJECT_IDENTIFIER);
    mockUpstreamWithoutProjectIdentifier(created);
    var request = created.toCristinProject().toNvaProject();
    request.setId(null);
    request.setLinkedApprovals(List.of(new LinkedApproval(approval.toId(DOMAIN_NAME))));

    var response = executeRequest(request);

    assertThat(response.getStatusCode(), equalTo(HTTP_BAD_GATEWAY));
  }

  @Test
  void shouldNotWriteApprovalsWhenProjectCarriesNone() throws Exception {
    var created = projectCreatedAs(CREATED_PROJECT_IDENTIFIER);
    mockUpstreamUsingRequest(created);
    var request = created.toCristinProject().toNvaProject();
    request.setId(null);

    executeRequest(request);

    verify(repository, never()).save(any(), any());
  }

  private NvaContributor nvaContributorWithRole(String roleCode) {
    var identity = randomPerson();
    var roles = List.of(new Role(roleCode, randomOrganization()));

    return new NvaContributor(identity, roles);
  }

  private boolean hasRole(CristinProject capturedCristinProject, String roleCode) {
    return capturedCristinProject.getParticipants().stream()
        .anyMatch(person -> person.roles().get(0).getRoleCode().equals(roleCode));
  }

  private InputStream inputWithClientIdentifiers(NvaProject nvaProject)
      throws JsonProcessingException {
    var customer = CALLER_CUSTOMER.toId(DOMAIN_NAME);
    return new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
        .withBody(nvaProject)
        .withUserName(CALLER_USERNAME)
        .withCurrentCustomer(customer)
        .withPersonCristinId(CRISTIN_PERSON_ID)
        .withTopLevelCristinOrgId(CRISTIN_ORG_ID)
        .withAccessRights(customer, MANAGE_OWN_RESOURCES)
        .build();
  }

  private InputStream inputWithClientIdentifierButNoClientOrganization(NvaProject nvaProject)
      throws JsonProcessingException {

    var customer = CALLER_CUSTOMER.toId(DOMAIN_NAME);
    return new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
        .withBody(nvaProject)
        .withUserName(CALLER_USERNAME)
        .withCurrentCustomer(customer)
        .withPersonCristinId(CRISTIN_PERSON_ID)
        .withAccessRights(customer, MANAGE_OWN_RESOURCES)
        .build();
  }

  private CristinProject captureCristinProjectFromApiClient(
      CreateCristinProjectApiClient apiClient, NvaProject nvaProject) throws Exception {
    mockUpstreamUsingRequest(nvaProject);
    executeRequest(nvaProject);

    var captor = ArgumentCaptor.forClass(String.class);
    verify(apiClient).post(any(), captor.capture());
    return OBJECT_MAPPER.readValue(captor.getValue(), CristinProject.class);
  }

  private CreateCristinProjectApiClient createApiClientAndConnectToHandler() {
    var apiClient = new CreateCristinProjectApiClient(mockHttpClient);
    apiClient = spy(apiClient);
    handler = new CreateCristinProjectHandler(apiClient, repository, environment);
    return apiClient;
  }

  private String actualIdentifierFromOrganization(Organization organization) {
    return extractLastPathElement(organization.getId());
  }

  private NvaProject projectCreatedAs(String identifier) {
    var created = randomMinimalNvaProject();
    created.setId(UriUtils.createNvaProjectId(identifier));
    return created;
  }

  private void mockUpstreamWithoutProjectIdentifier(NvaProject request)
      throws IOException, InterruptedException {
    var cristinProject = request.toCristinProject();
    cristinProject.setCristinProjectId(null);
    var httpResponse = new HttpResponseFaker(OBJECT_MAPPER.writeValueAsString(cristinProject), 201);
    when(mockHttpClient.send(any(), any())).thenAnswer(response -> httpResponse);
  }

  private void mockUpstreamUsingRequest(NvaProject request)
      throws IOException, InterruptedException {
    var cristinProject = request.toCristinProject();
    addMockedResponseFieldsToCristinProject(cristinProject, request);
    var httpResponse = new HttpResponseFaker(OBJECT_MAPPER.writeValueAsString(cristinProject), 201);
    when(mockHttpClient.send(any(), any())).thenAnswer(response -> httpResponse);
  }

  private void addMockedResponseFieldsToCristinProject(
      CristinProject cristinProject, NvaProject request) {
    cristinProject.setCreated(fromDateInfo(request.getCreated()));
    cristinProject.setLastModified(fromDateInfo(request.getLastModified()));
  }

  private CristinDateInfo fromDateInfo(DateInfo dateInfo) {
    if (isNull(dateInfo)) {
      return null;
    }
    return new CristinDateInfo(dateInfo.getSourceShortName(), dateInfo.getDate());
  }

  private GatewayResponse<NvaProject> executeRequest(NvaProject request) throws IOException {
    var input = requestWithBodyAndRole(request);
    handler.handleRequest(input, output, context);
    return GatewayResponse.fromOutputStream(output, NvaProject.class);
  }

  private NvaProject nvaProjectUsingUnitIdentifiers() {
    var requestBody = randomMinimalNvaProject();
    requestBody.setId(null);
    requestBody.setCoordinatingInstitution(someOrganizationFromUnitIdentifier());
    requestBody.setContributors(List.of(randomContributorWithUnitAffiliation()));
    return requestBody;
  }

  private NvaProject nvaProjectWithoutContributorAffiliation() {
    var requestBody = randomMinimalNvaProject();
    requestBody.setId(null);
    requestBody.setCoordinatingInstitution(someOrganizationFromUnitIdentifier());
    requestBody.setContributors(List.of(randomContributorWithoutUnitAffiliation()));
    return requestBody;
  }

  private InputStream requestWithBodyAndRole(NvaProject body) throws JsonProcessingException {
    var customerId = CALLER_CUSTOMER.toId(DOMAIN_NAME);
    return new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
        .withBody(body)
        .withUserName(CALLER_USERNAME)
        .withPersonCristinId(personId(CALLER_PERSON_IDENTIFIER))
        .withCurrentCustomer(customerId)
        .withTopLevelCristinOrgId(organizationId(CALLER_ORGANIZATION))
        .withAccessRights(customerId, MANAGE_OWN_RESOURCES)
        .build();
  }

  private InputStream requestWithoutPersonIdentifier(NvaProject body)
      throws JsonProcessingException {
    var customerId = CALLER_CUSTOMER.toId(DOMAIN_NAME);
    return new HandlerRequestBuilder<NvaProject>(OBJECT_MAPPER)
        .withBody(body)
        .withUserName(CALLER_USERNAME)
        .withCurrentCustomer(customerId)
        .withTopLevelCristinOrgId(organizationId(CALLER_ORGANIZATION))
        .withAccessRights(customerId, MANAGE_OWN_RESOURCES)
        .build();
  }

  private static User caller() {
    return new User(
        CALLER_USERNAME, CALLER_PERSON_IDENTIFIER, CALLER_CUSTOMER, CALLER_ORGANIZATION, Set.of());
  }

  private void removeFieldsNotSupportedByPost(NvaProject expected) {
    expected.setFundingAmount(null);
  }

  private String getProjectPostRequestJsonSample() {
    return IoUtils.stringFromResources(Path.of(API_REQUEST_ONE_NVA_PROJECT_JSON));
  }

  private static InputStream getInputStreamFromString(String expected)
      throws JsonProcessingException {
    var customerId = CALLER_CUSTOMER.toId(DOMAIN_NAME);
    return new HandlerRequestBuilder<String>(OBJECT_MAPPER)
        .withBody(expected)
        .withUserName(CALLER_USERNAME)
        .withPersonCristinId(personId(CALLER_PERSON_IDENTIFIER))
        .withCurrentCustomer(customerId)
        .withTopLevelCristinOrgId(organizationId(CALLER_ORGANIZATION))
        .withAccessRights(customerId, MANAGE_OWN_RESOURCES)
        .build();
  }
}
