package no.unit.nva.clinicaltrial.model;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.organizationId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures;
import no.unit.nva.cristin.projects.model.nva.Approval;
import no.unit.nva.cristin.projects.model.nva.HealthProjectData;
import no.unit.nva.cristin.projects.model.nva.HealthProjectType;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Person;
import no.unit.nva.cristin.projects.model.nva.ProjectStatus;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.model.ApprovalStatus;
import no.unit.nva.model.Organization;

public final class ProjectFixtures {

  private static final String PROJECT_MANAGER_ROLE = "ProjectManager";
  private static final String LOCAL_PROJECT_MANAGER_ROLE = "LocalProjectManager";
  private static final String PROJECT_PARTICIPANT_ROLE = "ProjectParticipant";
  private static final Instant WITHIN_REPORTING_PERIOD = Instant.parse("2026-03-01T00:00:00Z");
  private static final Instant LATER_WITHIN_REPORTING_PERIOD =
      Instant.parse("2026-11-30T00:00:00Z");

  private ProjectFixtures() {}

  public static NvaProject projectManagedBy(PersonIdentifier personIdentifier) {
    return projectWithManager(personIdentifier).build();
  }

  public static NvaProject eligibleProjectManagedBy(PersonIdentifier personIdentifier) {
    return projectWithManager(personIdentifier)
        .withHealthProjectData(new HealthProjectData(HealthProjectType.DRUGSTUDY, null, null))
        .withApprovals(List.of(new Approval(null, null, ApprovalStatus.APPROVED, null, null, null)))
        .withStatus(ProjectStatus.ACTIVE)
        .withStartDate(WITHIN_REPORTING_PERIOD)
        .withEndDate(LATER_WITHIN_REPORTING_PERIOD)
        .build();
  }

  public static NvaProject clinicalHealthProjectManagedBy(PersonIdentifier personIdentifier) {
    return projectWithManager(personIdentifier)
        .withHealthProjectData(new HealthProjectData(HealthProjectType.DRUGSTUDY, null, null))
        .withStatus(ProjectStatus.ACTIVE)
        .withStartDate(WITHIN_REPORTING_PERIOD)
        .withEndDate(LATER_WITHIN_REPORTING_PERIOD)
        .build();
  }

  public static NvaProject projectWithContributors(NvaContributor... contributors) {
    return new NvaProject.Builder().withContributors(List.of(contributors)).build();
  }

  public static NvaContributor contributorAffiliatedWith(
      OrganizationIdentifier organizationIdentifier) {
    return contributorWithRole(
        new Role(PROJECT_PARTICIPANT_ROLE, affiliation(organizationIdentifier)));
  }

  public static NvaContributor managerAffiliatedWith(
      OrganizationIdentifier organizationIdentifier) {
    return contributorWithRole(new Role(PROJECT_MANAGER_ROLE, affiliation(organizationIdentifier)));
  }

  public static NvaContributor localManagerAffiliatedWith(
      OrganizationIdentifier organizationIdentifier) {
    return contributorWithRole(
        new Role(LOCAL_PROJECT_MANAGER_ROLE, affiliation(organizationIdentifier)));
  }

  public static NvaContributor manager(PersonIdentifier personIdentifier) {
    return new NvaContributor(
        person(personIdentifier), List.of(new Role(PROJECT_MANAGER_ROLE, null)));
  }

  private static NvaContributor contributorWithRole(Role role) {
    return new NvaContributor(person(randomPersonIdentifier()), List.of(role));
  }

  private static Organization affiliation(OrganizationIdentifier organizationIdentifier) {
    return new Organization.Builder().withId(organizationId(organizationIdentifier)).build();
  }

  private static NvaProject.Builder projectWithManager(PersonIdentifier personIdentifier) {
    return new NvaProject.Builder().withContributors(List.of(manager(personIdentifier)));
  }

  private static Person person(PersonIdentifier personIdentifier) {
    return new Person(
        Optional.ofNullable(personIdentifier).map(ClinicalTrialFixtures::personId).orElse(null),
        randomString(),
        randomString(),
        randomString(),
        randomString());
  }
}
