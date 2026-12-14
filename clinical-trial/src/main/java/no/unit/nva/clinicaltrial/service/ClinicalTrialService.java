package no.unit.nva.clinicaltrial.service;

import static java.util.Collections.unmodifiableSet;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_BACKEND_FETCH_FAILED;
import static no.unit.nva.cristin.model.Constants.NONE;
import static no.unit.nva.cristin.model.JsonPropertyNames.DEPTH;
import static no.unit.nva.cristin.model.JsonPropertyNames.IDENTIFIER;
import static nva.commons.core.attempt.Try.attempt;

import java.net.URI;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.organization.common.client.v20230526.FetchCristinOrgClient20230526;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.ClinicalTrialWithSubmissions;
import no.unit.nva.cristin.persistence.model.Entity;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.projects.fetch.FetchCristinProjectApiClient;
import no.unit.nva.cristin.projects.model.nva.LinkedApproval;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.JacocoGenerated;

public class ClinicalTrialService {

  private static final String CLINICAL_TRIAL_DOES_NOT_EXIST = "Clinical trial does not exist";
  private static final String NORWAY = "NO";
  private static final String PROJECT_NOT_ELIGIBLE = "Project is not eligible for a clinical trial";

  private final transient FetchApiClient<String, NvaProject> projectsApi;
  private final transient FetchApiClient<Map<String, String>, Organization> organizationsApi;
  private final transient ClinicalTrialRepository repository;

  public ClinicalTrialService(
      FetchApiClient<String, NvaProject> projectsApi,
      FetchApiClient<Map<String, String>, Organization> organizationsApi,
      ClinicalTrialRepository repository) {
    this.projectsApi = projectsApi;
    this.organizationsApi = organizationsApi;
    this.repository = repository;
  }

  @JacocoGenerated
  public static ClinicalTrialService defaultService() {
    return new ClinicalTrialService(
        new FetchCristinProjectApiClient()::queryOneCristinProjectUsingIdIntoNvaProject,
        new FetchCristinOrgClient20230526(),
        ClinicalTrialRepository.defaultRepository());
  }

  public void save(ClinicalTrial clinicalTrial, Actor actor)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    var projectIdentifier = clinicalTrial.projectIdentifier();
    var project =
        withLinkedApprovals(projectsApi.executeFetch(projectIdentifier.value()), projectIdentifier);
    var writer = ClinicalTrialAccess.writer(project, actor);
    verifyEligible(project);
    saveClinicalTrial(clinicalTrial, writer);
  }

  private void saveClinicalTrial(ClinicalTrial clinicalTrial, Actor actor)
      throws ConditionFailedException, ItemNotFoundException {
    var written = Stream.concat(Stream.of(clinicalTrial), withdrawals(clinicalTrial));
    repository.save(actor, written.toArray(Entity[]::new));
  }

  // TODO: withdraw the submission of the open period once a period carries a status
  private Stream<Submission> withdrawals(ClinicalTrial clinicalTrial) {
    if (clinicalTrial.isReportable()) {
      return Stream.empty();
    }
    return repository.findClinicalTrialWithSubmissions(clinicalTrial.projectIdentifier()).stream()
        .map(ClinicalTrialWithSubmissions::submissions)
        .flatMap(List::stream)
        .filter(Submission::isSubmitted)
        .map(Submission::withdraw);
  }

  private NvaProject withLinkedApprovals(NvaProject project, ProjectIdentifier projectIdentifier) {
    repository
        .findProjectApprovals(projectIdentifier)
        .map(ProjectApprovals::approvals)
        .map(LinkedApproval::from)
        .ifPresent(project::setLinkedApprovals);
    return project;
  }

  public ClinicalTrialWithSubmissionsAndOrganizations find(
      ProjectIdentifier projectIdentifier, Actor actor) throws ApiGatewayException {
    var project = projectsApi.executeFetch(projectIdentifier.value());
    ClinicalTrialAccess.verifyReader(project, actor);
    var reported =
        repository
            .findClinicalTrialWithSubmissions(projectIdentifier)
            .orElseThrow(() -> new NotFoundException(CLINICAL_TRIAL_DOES_NOT_EXIST));
    return new ClinicalTrialWithSubmissionsAndOrganizations(
        reported.clinicalTrial(), reported.submissions(), organizationsOf(project));
  }

  private Set<Organization> organizationsOf(NvaProject project) throws ApiGatewayException {
    var organizations = new LinkedHashSet<Organization>();
    for (var identifier : organizations(project)) {
      fetchOrganization(identifier)
          .map(ClinicalTrialService::topLevelOf)
          .filter(ClinicalTrialService::isNorwegian)
          .map(ClinicalTrialService::toOrganization)
          .ifPresent(organizations::add);
    }
    return unmodifiableSet(organizations);
  }

  private static Organization toOrganization(Organization organization) {
    return new Organization.Builder()
        .withId(organization.getId())
        .withAcronym(organization.getAcronym())
        .withLabels(organization.getLabels())
        .withCountry(organization.getCountry())
        .build();
  }

  private static Organization topLevelOf(Organization organization) {
    return partOf(organization).map(ClinicalTrialService::topLevelOf).orElse(organization);
  }

  private static Optional<Organization> partOf(Organization organization) {
    return Optional.ofNullable(organization.getPartOf()).stream()
        .flatMap(List::stream)
        .filter(Objects::nonNull)
        .findFirst();
  }

  private Optional<Organization> fetchOrganization(OrganizationIdentifier organizationIdentifier)
      throws ApiGatewayException {
    try {
      return Optional.of(organizationsApi.executeFetch(lookupOf(organizationIdentifier)));
    } catch (NotFoundException organizationIsUnknown) {
      return Optional.empty();
    } catch (ApiGatewayException organizationsAreUnavailable) {
      throw new BadGatewayException(ERROR_MESSAGE_BACKEND_FETCH_FAILED);
    }
  }

  private static Collection<OrganizationIdentifier> organizations(NvaProject project) {
    return project.getContributors().stream()
        .filter(Objects::nonNull)
        .map(NvaContributor::roles)
        .flatMap(List::stream)
        .map(Role::affiliation)
        .filter(Objects::nonNull)
        .map(Organization::getId)
        .filter(Objects::nonNull)
        .map(ClinicalTrialService::organizationIdentifierOf)
        .flatMap(Optional::stream)
        .collect(
            toMap(
                OrganizationIdentifier::institutionNumber,
                identity(),
                (affiliation, _) -> affiliation,
                LinkedHashMap::new))
        .values();
  }

  private static Optional<OrganizationIdentifier> organizationIdentifierOf(URI affiliation) {
    return attempt(() -> OrganizationIdentifier.fromUri(affiliation)).toOptional();
  }

  private static Map<String, String> lookupOf(OrganizationIdentifier organizationIdentifier) {
    return Map.of(IDENTIFIER, organizationIdentifier.value(), DEPTH, NONE);
  }

  private static boolean isNorwegian(Organization organization) {
    return NORWAY.equals(organization.getCountry());
  }

  private static void verifyEligible(NvaProject project) throws ConflictException {
    if (!project.isClinicalTrialEligible()) {
      throw new ConflictException(PROJECT_NOT_ELIGIBLE);
    }
  }
}
