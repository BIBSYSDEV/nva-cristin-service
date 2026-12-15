package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organization;
import static no.unit.nva.clinicaltrial.model.OrganizationFixtures.organizationsLookingUp;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.contributorAffiliatedWith;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.manager;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectManagedBy;
import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectWithContributors;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.unitIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import no.unit.nva.clinicaltrial.model.OrganizationFixtures;
import no.unit.nva.clinicaltrial.model.ProjectFixtures;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.Inclusion;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;
import no.unit.nva.cristin.persistence.model.actor.System;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SubmissionServiceTest {

  private static final String ADMIN_PROCESS = "period-administration";
  private static final String SWEDEN = "SE";

  private ClinicalTrialRepository repository;
  private String periodIdentifier;
  private ProjectIdentifier projectIdentifier;

  @BeforeEach
  void setUp() throws Exception {
    repository = LocalDynamoDbTable.init();
    periodIdentifier = randomPeriodIdentifier();
    projectIdentifier = randomProjectIdentifier();
    repository.save(new System(ADMIN_PROCESS), new Period(periodIdentifier, null));
    repository.save(randomUser(), new ClinicalTrial(projectIdentifier, Reportable.YES, null));
  }

  @Test
  void shouldPersistSubmissionAsSubmittedWhenCallerIsProjectManager() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    var service = serviceForProjectAffiliatedWith(user.personIdentifier(), institution);

    service.save(submission, user);

    var persisted = persisted(submission);
    assertThat(persisted.status(), is(SubmissionStatus.SUBMITTED));
    assertThat(persisted.inclusions(), is(submission.inclusions()));
  }

  @Test
  void shouldReplaceInclusionsWhenSubmissionIsUpdated() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var service = serviceForProjectAffiliatedWith(user.personIdentifier(), institution);
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    service.save(submission, user);

    var replaced = withInclusions(persisted(submission), List.of(new Inclusion(institution, 7)));
    service.save(replaced, user);

    assertThat(persisted(submission).inclusions(), is(replaced.inclusions()));
  }

  @Test
  void shouldNotPersistSubmissionWhenCallerIsNotGrantedAccessToProject() {
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    var service = serviceFor(randomPersonIdentifier());

    assertThrows(ForbiddenException.class, () -> service.save(submission, randomUser()));
    assertThat(
        repository.findSubmission(submission.projectIdentifier(), submission.periodIdentifier()),
        is(Optional.empty()));
  }

  @Test
  void shouldReturnSubmissionWhenCallerIsProjectManager() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    var service = serviceForProjectAffiliatedWith(user.personIdentifier(), institution);
    service.save(submission, user);

    var found = service.find(projectIdentifier, periodIdentifier, user);

    assertThat(found.version(), is(1L));
  }

  @Test
  void shouldThrowNotFoundWhenReadingSubmissionOfProjectThatDoesNotExist() {
    var service =
        new SubmissionService(
            _ -> {
              throw new NotFoundException(randomString());
            },
            organizationsLookingUp(),
            repository);

    assertThrows(
        NotFoundException.class,
        () -> service.find(projectIdentifier, periodIdentifier, randomUser()));
  }

  @Test
  void shouldThrowNotFoundWhenPeriodHasNoSubmission() {
    var user = randomUser();
    var service = serviceFor(user.personIdentifier());

    assertThrows(
        NotFoundException.class, () -> service.find(projectIdentifier, periodIdentifier, user));
  }

  @Test
  void shouldThrowForbiddenWhenCallerReadsProjectTheyAreNotGrantedAccessTo() {
    var service = serviceFor(randomPersonIdentifier());

    assertThrows(
        ForbiddenException.class,
        () -> service.find(projectIdentifier, periodIdentifier, randomUser()));
  }

  @Test
  void shouldThrowNotFoundWhenProjectHasNoClinicalTrial() {
    var user = randomUser();
    var submission =
        new Submission(
            randomProjectIdentifier(),
            periodIdentifier,
            List.of(new Inclusion(randomInstitutionIdentifier(), 3)),
            null,
            null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(NotFoundException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldThrowNotFoundWhenPeriodDoesNotExist() {
    var user = randomUser();
    var submission =
        new Submission(
            projectIdentifier,
            randomPeriodIdentifier(),
            List.of(new Inclusion(randomInstitutionIdentifier(), 3)),
            null,
            null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(NotFoundException.class, () -> service.save(submission, user));
  }

  @ParameterizedTest
  @EnumSource(mode = EXCLUDE, names = "YES")
  void shouldThrowConflictWhenClinicalTrialIsNotReportable(Reportable reportable) throws Exception {
    var user = randomUser();
    var submission = submissionOf(List.of(new Inclusion(randomInstitutionIdentifier(), 3)), null);
    var service = serviceFor(user.personIdentifier());
    reportableBecomes(reportable);

    assertThrows(ConflictException.class, () -> service.save(submission, user));
    assertThat(
        repository.findSubmission(projectIdentifier, periodIdentifier), is(Optional.empty()));
  }

  @Test
  void shouldSubmitWithdrawnSubmissionAgainWhenClinicalTrialIsReportable() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var service = serviceForProjectAffiliatedWith(user.personIdentifier(), institution);
    var inclusions = List.of(new Inclusion(institution, 3));
    repository.save(
        user,
        new Submission(
            projectIdentifier, periodIdentifier, inclusions, SubmissionStatus.WITHDRAWN, null));
    var withdrawn = repository.findSubmission(projectIdentifier, periodIdentifier).orElseThrow();

    service.save(withdrawn, user);

    assertThat(persisted(withdrawn).status(), is(SubmissionStatus.SUBMITTED));
  }

  @Test
  void shouldThrowBadRequestWhenSubmissionReportsNoInclusions() {
    var user = randomUser();
    var submission = submissionOf(List.of(), null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldThrowBadRequestWhenInclusionHasNoInstitution() {
    var user = randomUser();
    var submission = submissionOf(List.of(new Inclusion(null, 3)), null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldThrowBadRequestWhenInclusionCountIsNegative() {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, -1)), null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldThrowBadRequestWhenInstitutionIsIncludedTwice() {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission =
        submissionOf(List.of(new Inclusion(institution, 3), new Inclusion(institution, 4)), null);
    var service = serviceFor(user.personIdentifier());

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void
      shouldThrowBadRequestWhenInclusionNamesInstitutionOutsideTheProjectContributorAffiliations() {
    var user = randomUser();
    var submission = submissionOf(List.of(new Inclusion(randomInstitutionIdentifier(), 3)), null);
    var service =
        serviceForProjectAffiliatedWith(user.personIdentifier(), randomInstitutionIdentifier());

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldPersistSubmissionWhenInclusionNamesInstitutionOfAffiliatedUnit() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    var service =
        serviceForProjectAffiliatedWith(user.personIdentifier(), unitIdentifier(institution, 3));

    service.save(submission, user);

    assertThat(persisted(submission).inclusions(), is(submission.inclusions()));
  }

  @Test
  void shouldUpdateSubmissionWhenInstitutionIsAlreadySubmitted() throws Exception {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    serviceForProjectAffiliatedWith(user.personIdentifier(), institution).save(submission, user);
    var noLongerAffiliated =
        serviceForProjectAffiliatedWith(user.personIdentifier(), randomInstitutionIdentifier());

    noLongerAffiliated.save(
        withInclusions(persisted(submission), List.of(new Inclusion(institution, 7))), user);

    assertThat(persisted(submission).inclusions(), is(List.of(new Inclusion(institution, 7))));
  }

  @Test
  void shouldThrowBadRequestWhenTwoUnitsOfOneInstitutionAreIncluded() {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission =
        submissionOf(
            List.of(
                new Inclusion(unitIdentifier(institution, 1), 3),
                new Inclusion(unitIdentifier(institution, 2), 4)),
            null);
    var service = serviceForProjectAffiliatedWith(user.personIdentifier(), institution);

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  @Test
  void shouldThrowBadRequestWhenInclusionNamesInstitutionOutsideNorway() {
    var user = randomUser();
    var institution = randomInstitutionIdentifier();
    var submission = submissionOf(List.of(new Inclusion(institution, 3)), null);
    var project =
        projectWithContributors(
            manager(user.personIdentifier()), contributorAffiliatedWith(institution));
    var service =
        new SubmissionService(
            _ -> project, organizationsLookingUp(organization(institution, SWEDEN)), repository);

    assertThrows(BadRequestException.class, () -> service.save(submission, user));
  }

  private void reportableBecomes(Reportable reportable) throws Exception {
    var persisted = repository.findClinicalTrial(projectIdentifier).orElseThrow();
    repository.save(
        randomUser(), new ClinicalTrial(projectIdentifier, reportable, persisted.version()));
  }

  private Submission submissionOf(List<Inclusion> inclusions, Long version) {
    return new Submission(projectIdentifier, periodIdentifier, inclusions, null, version);
  }

  private Submission withInclusions(Submission submission, List<Inclusion> inclusions) {
    return new Submission(
        submission.projectIdentifier(),
        submission.periodIdentifier(),
        inclusions,
        submission.status(),
        submission.version());
  }

  private Submission persisted(Submission submission) {
    return repository
        .findSubmission(submission.projectIdentifier(), submission.periodIdentifier())
        .orElseThrow();
  }

  private SubmissionService serviceFor(PersonIdentifier managerPersonIdentifier) {
    return new SubmissionService(
        _ -> projectManagedBy(managerPersonIdentifier), organizationsLookingUp(), repository);
  }

  private static Organization[] norwegianOrganizations(OrganizationIdentifier... affiliations) {
    return Stream.of(affiliations)
        .map(OrganizationFixtures::norwegianOrganization)
        .toArray(Organization[]::new);
  }

  private SubmissionService serviceForProjectAffiliatedWith(
      PersonIdentifier managerPersonIdentifier, OrganizationIdentifier... affiliations) {
    var contributors =
        Stream.concat(
                Stream.of(manager(managerPersonIdentifier)),
                Stream.of(affiliations).map(ProjectFixtures::contributorAffiliatedWith))
            .toArray(NvaContributor[]::new);
    return new SubmissionService(
        _ -> projectWithContributors(contributors),
        organizationsLookingUp(norwegianOrganizations(affiliations)),
        repository);
  }
}
