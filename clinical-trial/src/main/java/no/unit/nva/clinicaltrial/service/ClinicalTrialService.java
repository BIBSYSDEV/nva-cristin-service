package no.unit.nva.clinicaltrial.service;

import java.util.List;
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
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.identifiers.ProjectIdentifier;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.JacocoGenerated;

public class ClinicalTrialService {

  private static final String CLINICAL_TRIAL_DOES_NOT_EXIST = "Clinical trial does not exist";
  private static final String PROJECT_NOT_ELIGIBLE = "Project is not eligible for a clinical trial";

  private final transient FetchApiClient<String, NvaProject> projectsApi;
  private final transient OrganizationLookup organizationLookup;
  private final transient ClinicalTrialRepository repository;

  public ClinicalTrialService(
      FetchApiClient<String, NvaProject> projectsApi,
      OrganizationLookup organizationLookup,
      ClinicalTrialRepository repository) {
    this.projectsApi = projectsApi;
    this.organizationLookup = organizationLookup;
    this.repository = repository;
  }

  @JacocoGenerated
  public static ClinicalTrialService defaultService() {
    return new ClinicalTrialService(
        new FetchCristinProjectApiClient()::queryOneCristinProjectUsingIdIntoNvaProject,
        new OrganizationLookup(new FetchCristinOrgClient20230526()),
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
        reported.clinicalTrial(),
        reported.submissions(),
        organizationLookup.findOrganizationsToIncludeInClinicalTrial(project));
  }

  private static void verifyEligible(NvaProject project) throws ConflictException {
    if (!project.isClinicalTrialEligible()) {
      throw new ConflictException(PROJECT_NOT_ELIGIBLE);
    }
  }
}
