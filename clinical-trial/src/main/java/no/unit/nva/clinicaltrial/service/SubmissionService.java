package no.unit.nva.clinicaltrial.service;

import static java.util.stream.Collectors.toSet;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_PERIOD_DOES_NOT_EXIST;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.organization.common.client.v20230526.FetchCristinOrgClient20230526;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.Inclusion;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.projects.fetch.FetchCristinProjectApiClient;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.JacocoGenerated;

public class SubmissionService {

  public static final String MISSING_INCLUSIONS =
      "Submission must report at least one organization";

  private static final String CLINICAL_TRIAL_DOES_NOT_EXIST = "Clinical trial does not exist";
  private static final String CLINICAL_TRIAL_IS_NOT_REPORTABLE =
      "Inclusions can be reported only while reportable is Yes";
  private static final String SUBMISSION_DOES_NOT_EXIST = "Submission does not exist";
  private static final String MISSING_INSTITUTION =
      "Each inclusion must name an organization by its organization identifier";
  private static final String INVALID_COUNT = "Inclusion count must be zero or greater";
  private static final String INSTITUTION_REPEATED = "Each organization may be included only once";
  private static final String INSTITUTION_OUTSIDE_PROJECT =
      "Each inclusion must name an organization the clinical trial reports for";

  private final transient FetchApiClient<String, NvaProject> projectsApi;
  private final transient OrganizationLookup organizationLookup;
  private final transient ClinicalTrialRepository repository;

  public SubmissionService(
      FetchApiClient<String, NvaProject> projectsApi,
      OrganizationLookup organizationLookup,
      ClinicalTrialRepository repository) {
    this.projectsApi = projectsApi;
    this.organizationLookup = organizationLookup;
    this.repository = repository;
  }

  @JacocoGenerated
  public static SubmissionService defaultService() {
    return new SubmissionService(
        new FetchCristinProjectApiClient()::queryOneCristinProjectUsingIdIntoNvaProject,
        new OrganizationLookup(new FetchCristinOrgClient20230526()),
        ClinicalTrialRepository.defaultRepository());
  }

  public void save(Submission submission, Actor actor)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    var project = projectsApi.executeFetch(submission.projectIdentifier().value());
    var writer = ClinicalTrialAccess.writer(project, actor);
    verifyClinicalTrialIsReportable(submission.projectIdentifier());
    verifyPeriodExists(submission.periodIdentifier());
    verifyInclusions(submission.inclusions());
    verifyOrganizationsMayBeSubmitted(submission, project);
    repository.save(writer, submission.submit());
  }

  public Submission find(ProjectIdentifier projectIdentifier, String periodIdentifier, Actor actor)
      throws ApiGatewayException {
    ClinicalTrialAccess.verifyReader(projectsApi.executeFetch(projectIdentifier.value()), actor);
    return repository
        .findSubmission(projectIdentifier, periodIdentifier)
        .orElseThrow(() -> new NotFoundException(SUBMISSION_DOES_NOT_EXIST));
  }

  private void verifyClinicalTrialIsReportable(ProjectIdentifier projectIdentifier)
      throws ApiGatewayException {
    var clinicalTrial =
        repository
            .findClinicalTrial(projectIdentifier)
            .orElseThrow(() -> new NotFoundException(CLINICAL_TRIAL_DOES_NOT_EXIST));
    if (!clinicalTrial.isReportable()) {
      throw new ConflictException(CLINICAL_TRIAL_IS_NOT_REPORTABLE);
    }
  }

  private void verifyPeriodExists(String periodIdentifier) throws NotFoundException {
    if (repository.findPeriod(periodIdentifier).isEmpty()) {
      throw new NotFoundException(ERROR_MESSAGE_PERIOD_DOES_NOT_EXIST);
    }
  }

  private static void verifyInclusions(List<Inclusion> inclusions) throws BadRequestException {
    if (inclusions.isEmpty()) {
      throw new BadRequestException(MISSING_INCLUSIONS);
    }
    if (inclusions.stream().anyMatch(SubmissionService::hasNoInstitution)) {
      throw new BadRequestException(MISSING_INSTITUTION);
    }
    if (inclusions.stream().anyMatch(SubmissionService::hasInvalidCount)) {
      throw new BadRequestException(INVALID_COUNT);
    }
    if (submittedInstitutions(inclusions).size() != inclusions.size()) {
      throw new BadRequestException(INSTITUTION_REPEATED);
    }
  }

  private void verifyOrganizationsMayBeSubmitted(Submission submission, NvaProject project)
      throws ApiGatewayException {
    if (!institutionsThatMayBeSubmitted(submission, project)
        .containsAll(submittedInstitutions(submission.inclusions()))) {
      throw new BadRequestException(INSTITUTION_OUTSIDE_PROJECT);
    }
  }

  private Set<String> institutionsThatMayBeSubmitted(Submission submission, NvaProject project)
      throws ApiGatewayException {
    return Stream.concat(
            projectInstitutions(project).stream(),
            alreadySubmittedInstitutions(submission).stream())
        .collect(toSet());
  }

  private Set<String> alreadySubmittedInstitutions(Submission submission) {
    return repository
        .findSubmission(submission.projectIdentifier(), submission.periodIdentifier())
        .map(Submission::inclusions)
        .map(SubmissionService::submittedInstitutions)
        .orElseGet(Set::of);
  }

  private Set<String> projectInstitutions(NvaProject project) throws ApiGatewayException {
    return organizationLookup.findOrganizationsToIncludeInClinicalTrial(project).stream()
        .map(Organization::getId)
        .map(OrganizationIdentifier::fromUri)
        .map(OrganizationIdentifier::institutionNumber)
        .collect(toSet());
  }

  private static Set<String> submittedInstitutions(List<Inclusion> inclusions) {
    return inclusions.stream()
        .map(Inclusion::organization)
        .map(OrganizationIdentifier::institutionNumber)
        .collect(toSet());
  }

  private static boolean hasNoInstitution(Inclusion inclusion) {
    return Objects.isNull(inclusion.organization());
  }

  private static boolean hasInvalidCount(Inclusion inclusion) {
    return Objects.isNull(inclusion.count()) || inclusion.count() < 0;
  }
}
