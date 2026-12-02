package no.unit.nva.clinicaltrial.service;

import java.util.Optional;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.ClinicalTrialWithSubmissions;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.Submission;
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
    var projectIdentifier = clinicalTrial.projectIdentifier();
    var project =
        withLinkedApprovals(projectsApi.executeFetch(projectIdentifier), projectIdentifier);
    var writer = ProjectAccess.granted(project, user);
    verifyEligible(project);
    saveClinicalTrial(clinicalTrial, writer);
  }

  private void saveClinicalTrial(ClinicalTrial clinicalTrial, User writer)
      throws ConditionFailedException, ItemNotFoundException {
    var submissionToWithdraw = submissionToWithdraw(clinicalTrial);
    if (submissionToWithdraw.isPresent()) {
      repository.save(writer, clinicalTrial, submissionToWithdraw.get().withdraw());
    } else {
      repository.save(writer, clinicalTrial);
    }
  }

  private Optional<Submission> submissionToWithdraw(ClinicalTrial clinicalTrial) {
    return repository
        .findCurrentPeriod()
        .flatMap(period -> findSubmission(clinicalTrial, period))
        .filter(Submission::isSubmitted);
  }

  private Optional<Submission> findSubmission(ClinicalTrial clinicalTrial, Period period) {
    return repository.findSubmission(clinicalTrial.projectIdentifier(), period.identifier());
  }

  private NvaProject withLinkedApprovals(NvaProject project, String projectIdentifier) {
    repository
        .findProjectApprovals(projectIdentifier)
        .map(ProjectApprovals::approvals)
        .map(LinkedApproval::from)
        .ifPresent(project::setLinkedApprovals);
    return project;
  }

  public ClinicalTrialWithSubmissions find(String projectIdentifier, User user)
      throws ApiGatewayException {
    ProjectAccess.reader(projectsApi.executeFetch(projectIdentifier), user);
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
