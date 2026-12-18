package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.norwegianOrganization;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.norwegianOrganizationPartOf;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organization;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organizationsLookingUp;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.clinicalHealthProjectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.contributorAffiliatedWith;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.eligibleProjectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.localManagerAffiliatedWith;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.managerAffiliatedWith;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectWithContributors;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrial;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrialAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomApprovalIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.unitIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.Inclusion;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ClinicalTrialServiceTest {

  private static final String SWEDEN = "SE";

  private ClinicalTrialRepository repository;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.init();
  }

  @Test
  void shouldPersistClinicalTrialWhenCallerIsProjectManager() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service = serviceReturningProjectManagedBy(user.personIdentifier());

    service.save(clinicalTrial, user);

    assertThat(
        repository.findClinicalTrial(clinicalTrial.projectIdentifier()).orElseThrow().version(),
        is(1L));
  }

  @Test
  void shouldRecordProjectManagerAsGrantWhenProjectManagerPersistsClinicalTrial() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service = serviceReturningProjectManagedBy(user.personIdentifier());

    service.save(clinicalTrial, user);

    var version =
        repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier()).getFirst();
    assertThat(version.actor(), is(user.withGrant(Grant.PROJECT_MANAGER)));
  }

  @Test
  void shouldNotPersistClinicalTrialWhenCallerIsNotGrantedAccessToProject() {
    var clinicalTrial = clinicalTrial(null);
    var service = serviceReturningProjectManagedBy(randomPersonIdentifier());

    assertThrows(ForbiddenException.class, () -> service.save(clinicalTrial, randomUser()));
    assertThat(
        repository.findClinicalTrial(clinicalTrial.projectIdentifier()), is(Optional.empty()));
  }

  @Test
  void shouldReturnClinicalTrialWhenCallerIsProjectManager() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    service.save(clinicalTrial, user);

    var found = service.find(clinicalTrial.projectIdentifier(), user);

    assertThat(found.clinicalTrial().version(), is(1L));
  }

  @Test
  void shouldReturnSubmissionsReportedForTheClinicalTrial() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var project = clinicalTrial.projectIdentifier();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    service.save(clinicalTrial, user);
    repository.save(
        user,
        new Submission(
            project, randomPeriodIdentifier(), List.of(), SubmissionStatus.SUBMITTED, null));

    var found = service.find(project, user);

    assertThat(found.submissions(), hasSize(1));
  }

  @Test
  void shouldReturnTopLevelOrganizationOfContributorAffiliation() throws Exception {
    var institution = randomInstitutionIdentifier();
    var affiliation = unitIdentifier(institution, 1);
    var topLevel = norwegianOrganization(institution);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(managerAffiliatedWith(affiliation)),
            norwegianOrganizationPartOf(affiliation, topLevel));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(topLevel));
  }

  @Test
  void shouldReturnAffiliationItselfWhenItIsTopLevelOrganization() throws Exception {
    var institution = randomInstitutionIdentifier();
    var organization = norwegianOrganization(institution);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(projectWithContributors(managerAffiliatedWith(institution)), organization);

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(organization));
  }

  @Test
  void shouldThrowBadGatewayWhenOrganizationApiAnswersWithUnknownStatus() throws Exception {
    var clinicalTrial = persistedClinicalTrial();
    var project = projectWithContributors(managerAffiliatedWith(randomInstitutionIdentifier()));
    var service =
        new ClinicalTrialService(
            _ -> project,
            new OrganizationLookup(_ -> {
              throw new IllegalStateException(randomString());
            }),
            repository);

    assertThrows(
        BadGatewayException.class,
        () -> service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin()));
  }

  @Test
  void shouldThrowBadGatewayWhenOrganizationLookupIsRejected() throws Exception {
    var clinicalTrial = persistedClinicalTrial();
    var project = projectWithContributors(managerAffiliatedWith(randomInstitutionIdentifier()));
    var service =
        new ClinicalTrialService(
            _ -> project,
            new OrganizationLookup(_ -> {
              throw new BadRequestException(randomString());
            }),
            repository);

    assertThrows(
        BadGatewayException.class,
        () -> service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin()));
  }

  @Test
  void shouldNotIncludeOrganizationUnknownToCristin() throws Exception {
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(managerAffiliatedWith(randomInstitutionIdentifier())));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), is(empty()));
  }

  @Test
  void shouldNotReportOrganizationOfProjectParticipant() throws Exception {
    var institution = randomInstitutionIdentifier();
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(contributorAffiliatedWith(institution)),
            norwegianOrganization(institution));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), is(empty()));
  }

  @Test
  void shouldReportOrganizationOfLocalProjectManager() throws Exception {
    var institution = randomInstitutionIdentifier();
    var topLevel = norwegianOrganization(institution);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(localManagerAffiliatedWith(institution)), topLevel);

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(topLevel));
  }

  @Test
  void shouldReportAnOrganizationOnceWhenContributorsShareItsInstitution() throws Exception {
    var institution = randomInstitutionIdentifier();
    var topLevel = norwegianOrganization(institution);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(
                managerAffiliatedWith(unitIdentifier(institution, 1)),
                managerAffiliatedWith(unitIdentifier(institution, 2))),
            norwegianOrganizationPartOf(unitIdentifier(institution, 1), topLevel),
            norwegianOrganizationPartOf(unitIdentifier(institution, 2), topLevel));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(topLevel));
  }

  @Test
  void shouldReturnOrganizationWhenAnotherAffiliationOfItsInstitutionIsUnknown() throws Exception {
    var institution = randomInstitutionIdentifier();
    var topLevel = norwegianOrganization(institution);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(
                managerAffiliatedWith(unitIdentifier(institution, 1)),
                managerAffiliatedWith(unitIdentifier(institution, 2))),
            norwegianOrganizationPartOf(unitIdentifier(institution, 2), topLevel));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(topLevel));
  }

  @Test
  void shouldReturnOnlyNorwegianOrganizations() throws Exception {
    var norwegian = randomInstitutionIdentifier();
    var foreign = randomInstitutionIdentifier();
    var organization = norwegianOrganization(norwegian);
    var clinicalTrial = persistedClinicalTrial();
    var service =
        serviceReturning(
            projectWithContributors(
                managerAffiliatedWith(norwegian), managerAffiliatedWith(foreign)),
            organization,
            organization(foreign, SWEDEN));

    var found = service.find(clinicalTrial.projectIdentifier(), clinicalTrialAdmin());

    assertThat(found.organizations(), contains(organization));
  }

  @ParameterizedTest
  @EnumSource(mode = EXCLUDE, names = "YES")
  void shouldWithdrawSubmittedSubmissionWhenTrialStopsBeingReportable(Reportable reportable)
      throws Exception {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    var project = reportableTrialOf(service, user);
    var inclusions = List.of(new Inclusion(randomInstitutionIdentifier(), 3));
    var period = submissionOf(project, inclusions, SubmissionStatus.SUBMITTED, user);

    service.save(new ClinicalTrial(project, reportable, 1L), user);

    var persisted = repository.findSubmission(project, period).orElseThrow();
    assertThat(persisted.status(), is(SubmissionStatus.WITHDRAWN));
    assertThat(persisted.inclusions(), is(inclusions));
  }

  @Test
  void shouldWithdrawEverySubmittedSubmissionWhenTrialStopsBeingReportable() throws Exception {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    var project = reportableTrialOf(service, user);
    var inclusions = List.of(new Inclusion(randomInstitutionIdentifier(), 3));
    var firstPeriod = submissionOf(project, inclusions, SubmissionStatus.SUBMITTED, user);
    var secondPeriod = submissionOf(project, inclusions, SubmissionStatus.SUBMITTED, user);

    service.save(new ClinicalTrial(project, Reportable.NO, 1L), user);

    assertThat(
        repository.findSubmission(project, firstPeriod).orElseThrow().status(),
        is(SubmissionStatus.WITHDRAWN));
    assertThat(
        repository.findSubmission(project, secondPeriod).orElseThrow().status(),
        is(SubmissionStatus.WITHDRAWN));
  }

  @Test
  void shouldNotWithdrawSubmissionWhenTrialStaysReportable() throws Exception {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    var project = reportableTrialOf(service, user);
    var inclusions = List.of(new Inclusion(randomInstitutionIdentifier(), 3));
    var period = submissionOf(project, inclusions, SubmissionStatus.SUBMITTED, user);

    service.save(new ClinicalTrial(project, Reportable.YES, 1L), user);

    assertThat(
        repository.findSubmission(project, period).orElseThrow().status(),
        is(SubmissionStatus.SUBMITTED));
  }

  @Test
  void shouldNotWithdrawReportedSubmissionWhenTrialStopsBeingReportable() throws Exception {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    var project = reportableTrialOf(service, user);
    var inclusions = List.of(new Inclusion(randomInstitutionIdentifier(), 3));
    var period = submissionOf(project, inclusions, SubmissionStatus.REPORTED, user);

    service.save(new ClinicalTrial(project, Reportable.NO, 1L), user);

    assertThat(
        repository.findSubmission(project, period).orElseThrow().status(),
        is(SubmissionStatus.REPORTED));
  }

  @Test
  void shouldKeepSubmissionWithdrawnWhenTrialBecomesReportableAgain() throws Exception {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());
    var clinicalTrial = clinicalTrial(Reportable.NO, null);
    var project = clinicalTrial.projectIdentifier();
    service.save(clinicalTrial, user);
    var inclusions = List.of(new Inclusion(randomInstitutionIdentifier(), 3));
    var period = submissionOf(project, inclusions, SubmissionStatus.WITHDRAWN, user);

    service.save(new ClinicalTrial(project, Reportable.YES, 1L), user);

    assertThat(
        repository.findSubmission(project, period).orElseThrow().status(),
        is(SubmissionStatus.WITHDRAWN));
  }

  @Test
  void shouldThrowNotFoundWhenProjectHasNoClinicalTrial() {
    var user = randomUser();
    var service = serviceReturningProjectManagedBy(user.personIdentifier());

    assertThrows(NotFoundException.class, () -> service.find(randomProjectIdentifier(), user));
  }

  @Test
  void shouldThrowForbiddenWhenCallerReadsProjectTheyAreNotGrantedAccessTo() {
    var service = serviceReturningProjectManagedBy(randomPersonIdentifier());

    assertThrows(
        ForbiddenException.class, () -> service.find(randomProjectIdentifier(), randomUser()));
  }

  @Test
  void shouldThrowNotFoundWhenReadingTrialOfProjectThatDoesNotExist() {
    var service =
        new ClinicalTrialService(
            _ -> {
              throw new NotFoundException(randomString());
            },
            organizationsLookingUp(),
            repository);

    assertThrows(
        NotFoundException.class, () -> service.find(randomProjectIdentifier(), randomUser()));
  }

  @Test
  void shouldThrowConflictWhenProjectIsNotEligibleForClinicalTrial() {
    var user = randomUser();
    var service =
        new ClinicalTrialService(
            _ -> projectManagedBy(user.personIdentifier()), organizationsLookingUp(), repository);

    assertThrows(ConflictException.class, () -> service.save(clinicalTrial(null), user));
  }

  @Test
  void shouldPersistClinicalTrialWhenApprovalIsLinkedInTheClinicalTrialTable() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service =
        new ClinicalTrialService(
            _ -> clinicalHealthProjectManagedBy(user.personIdentifier()),
            organizationsLookingUp(),
            repository);
    linkApproval(clinicalTrial.projectIdentifier(), user);

    service.save(clinicalTrial, user);

    assertThat(
        repository.findClinicalTrial(clinicalTrial.projectIdentifier()).orElseThrow().version(),
        is(1L));
  }

  @Test
  void shouldThrowConflictWhenProjectWithLinkedApprovalIsNotClinicalHealthProject()
      throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service =
        new ClinicalTrialService(
            _ -> projectManagedBy(user.personIdentifier()), organizationsLookingUp(), repository);
    linkApproval(clinicalTrial.projectIdentifier(), user);

    assertThrows(ConflictException.class, () -> service.save(clinicalTrial, user));
  }

  @Test
  void shouldThrowNotFoundWhenProjectDoesNotExist() {
    var service =
        new ClinicalTrialService(
            _ -> {
              throw new NotFoundException(randomString());
            },
            organizationsLookingUp(),
            repository);

    assertThrows(NotFoundException.class, () -> service.save(clinicalTrial(null), randomUser()));
  }

  private void linkApproval(ProjectIdentifier projectIdentifier, User user) throws Exception {
    repository.save(
        user, new ProjectApprovals(projectIdentifier, Set.of(randomApprovalIdentifier()), null));
  }

  private ProjectIdentifier reportableTrialOf(ClinicalTrialService service, User user)
      throws Exception {
    var clinicalTrial = clinicalTrial(Reportable.YES, null);
    service.save(clinicalTrial, user);
    return clinicalTrial.projectIdentifier();
  }

  private String submissionOf(
      ProjectIdentifier project, List<Inclusion> inclusions, SubmissionStatus status, User user)
      throws Exception {
    var period = randomPeriodIdentifier();
    repository.save(user, new Submission(project, period, inclusions, status, null));
    return period;
  }

  private ClinicalTrial persistedClinicalTrial() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    return clinicalTrial;
  }

  private ClinicalTrialService serviceReturning(NvaProject project, Organization... organizations) {
    return new ClinicalTrialService(
        _ -> project, organizationsLookingUp(organizations), repository);
  }

  private ClinicalTrialService serviceReturningProjectManagedBy(PersonIdentifier personIdentifier) {
    FetchApiClient<String, NvaProject> projectsApi =
        _ -> eligibleProjectManagedBy(personIdentifier);
    return new ClinicalTrialService(projectsApi, organizationsLookingUp(), repository);
  }
}
