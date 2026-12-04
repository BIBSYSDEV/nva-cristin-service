package no.unit.nva.clinicaltrial.service;

import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.ClinicalTrialWithSubmissions;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.projects.fetch.FetchCristinProjectApiClient;
import no.unit.nva.cristin.projects.model.nva.LinkedApproval;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.JacocoGenerated;

public class ClinicalTrialService {

  private static final String CLINICAL_TRIAL_DOES_NOT_EXIST = "Clinical trial does not exist";
  private static final String PROJECT_NOT_ELIGIBLE = "Project is not eligible for a clinical trial";

  private final transient FetchApiClient<String, NvaProject> projectsApi;
  private final transient ClinicalTrialRepository repository;

  public ClinicalTrialService(
      FetchApiClient<String, NvaProject> projectsApi, ClinicalTrialRepository repository) {
    this.projectsApi = projectsApi;
    this.repository = repository;
  }

  @JacocoGenerated
  public static ClinicalTrialService defaultService() {
    return new ClinicalTrialService(
        new FetchCristinProjectApiClient()::queryOneCristinProjectUsingIdIntoNvaProject,
        ClinicalTrialRepository.defaultRepository());
  }

  public void save(ClinicalTrial clinicalTrial, Actor actor)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    var projectIdentifier = clinicalTrial.projectIdentifier();
    var project =
        withLinkedApprovals(projectsApi.executeFetch(projectIdentifier), projectIdentifier);
    var writer = ClinicalTrialAccess.writer(project, actor);
    verifyEligible(project);
    repository.save(writer, clinicalTrial);
  }

  private NvaProject withLinkedApprovals(NvaProject project, String projectIdentifier) {
    repository
        .findProjectApprovals(projectIdentifier)
        .map(ProjectApprovals::approvals)
        .map(LinkedApproval::from)
        .ifPresent(project::setLinkedApprovals);
    return project;
  }

  public ClinicalTrialWithSubmissions find(String projectIdentifier, Actor actor)
      throws ApiGatewayException {
    ClinicalTrialAccess.verifyReader(projectsApi.executeFetch(projectIdentifier), actor);
    return repository
        .findClinicalTrialWithSubmissions(projectIdentifier)
        .orElseThrow(() -> new NotFoundException(CLINICAL_TRIAL_DOES_NOT_EXIST));
  }

  private static void verifyEligible(NvaProject project) throws ConflictException {
    if (!project.isClinicalTrialEligible()) {
      throw new ConflictException(PROJECT_NOT_ELIGIBLE);
    }
  }
}
