package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.clinicaltrial.model.ProjectFixtures.clinicalHealthProjectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.eligibleProjectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectManagedBy;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrial;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomApprovalIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.identifiers.PersonIdentifier;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClinicalTrialServiceTest {

  private static final String TABLE_NAME = "clinical-trial";

  private ClinicalTrialRepository repository;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.repositoryOf(LocalDynamoDbTable.create(TABLE_NAME), TABLE_NAME);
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
            repository);

    assertThrows(
        NotFoundException.class, () -> service.find(randomProjectIdentifier(), randomUser()));
  }

  @Test
  void shouldThrowConflictWhenProjectIsNotEligibleForClinicalTrial() {
    var user = randomUser();
    var service =
        new ClinicalTrialService(_ -> projectManagedBy(user.personIdentifier()), repository);

    assertThrows(ConflictException.class, () -> service.save(clinicalTrial(null), user));
  }

  @Test
  void shouldPersistClinicalTrialWhenApprovalIsLinkedInTheClinicalTrialTable() throws Exception {
    var user = randomUser();
    var clinicalTrial = clinicalTrial(null);
    var service =
        new ClinicalTrialService(
            _ -> clinicalHealthProjectManagedBy(user.personIdentifier()), repository);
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
        new ClinicalTrialService(_ -> projectManagedBy(user.personIdentifier()), repository);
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
            repository);

    assertThrows(NotFoundException.class, () -> service.save(clinicalTrial(null), randomUser()));
  }

  private void linkApproval(String projectIdentifier, User user) throws Exception {
    repository.save(
        user, new ProjectApprovals(projectIdentifier, Set.of(randomApprovalIdentifier()), null));
  }

  private ClinicalTrialService serviceReturningProjectManagedBy(PersonIdentifier personIdentifier) {
    FetchApiClient<String, NvaProject> projectsApi =
        _ -> eligibleProjectManagedBy(personIdentifier);
    return new ClinicalTrialService(projectsApi, repository);
  }
}
