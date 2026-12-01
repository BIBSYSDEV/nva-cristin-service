package no.unit.nva.clinicaltrial.service;

import java.util.List;
import java.util.Set;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.ClinicalTrialWithSubmissions;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.actor.User;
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

  public void save(ClinicalTrial clinicalTrial, User user)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    var project = projectsApi.executeFetch(clinicalTrial.projectIdentifier());
    var writer = ProjectAccess.granted(project, user);
    verifyEligible(project, clinicalTrial.projectIdentifier());
    repository.save(writer, clinicalTrial);
  }

  public ClinicalTrialWithSubmissions find(String projectIdentifier, User user)
      throws ApiGatewayException {
    ProjectAccess.reader(projectsApi.executeFetch(projectIdentifier), user);
    return repository
        .findClinicalTrialWithSubmissions(projectIdentifier)
        .orElseThrow(() -> new NotFoundException(CLINICAL_TRIAL_DOES_NOT_EXIST));
  }

  private void verifyEligible(NvaProject project, String projectIdentifier)
      throws ConflictException {
    project.setLinkedApprovals(linkedApprovalsOf(projectIdentifier));
    if (!project.isClinicalTrialEligible()) {
      throw new ConflictException(PROJECT_NOT_ELIGIBLE);
    }
  }

  private List<LinkedApproval> linkedApprovalsOf(String projectIdentifier) {
    return repository
        .findProjectApprovals(projectIdentifier)
        .map(ProjectApprovals::approvals)
        .orElseGet(Set::of)
        .stream()
        .map(LinkedApproval::from)
        .toList();
  }
}
