package no.unit.nva.cristin.persistence.model;

import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.model.Constants.ORGANIZATION_PATH;
import static no.unit.nva.cristin.model.Constants.PROJECT_PATH_NVA;
import static no.unit.nva.testutils.RandomDataGenerator.randomElement;
import static no.unit.nva.testutils.RandomDataGenerator.randomInteger;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static no.unit.nva.utils.UriUtils.getNvaApiId;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import no.unit.nva.cristin.persistence.model.actor.Client;
import no.unit.nva.cristin.persistence.model.actor.ClientType;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.identifiers.ApprovalIdentifier;
import no.unit.nva.identifiers.CustomerIdentifier;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.identifiers.PersonIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;

public final class ClinicalTrialFixtures {

  private ClinicalTrialFixtures() {}

  public static URI randomCustomer() {
    return new CustomerIdentifier(UUID.randomUUID()).toId(DOMAIN_NAME);
  }

  public static URI projectId(ProjectIdentifier projectIdentifier) {
    return getNvaApiId(projectIdentifier.value(), PROJECT_PATH_NVA);
  }

  public static URI personId(PersonIdentifier personIdentifier) {
    return personIdentifier.toId(DOMAIN_NAME);
  }

  public static ClinicalTrial clinicalTrial(Long version) {
    return clinicalTrial(Reportable.YES, version);
  }

  public static ClinicalTrial clinicalTrial(Reportable reportable, Long version) {
    return new ClinicalTrial(randomProjectIdentifier(), reportable, version);
  }

  public static Submission submission(Long version) {
    return new Submission(
        randomProjectIdentifier(),
        randomPeriodIdentifier(),
        List.of(randomInclusion()),
        SubmissionStatus.SUBMITTED,
        version);
  }

  public static Client randomClient() {
    return client(randomElement(ClientType.values()));
  }

  public static Client client(ClientType clientType) {
    return new Client(
        randomString(),
        clientType,
        new CustomerIdentifier(UUID.randomUUID()),
        randomInstitutionIdentifier());
  }

  public static User randomUser() {
    return user(Set.of());
  }

  public static User applicationAdmin() {
    return user(Set.of(Grant.APPLICATION_ADMIN));
  }

  public static User clinicalTrialAdmin() {
    return user(Set.of(Grant.CLINICAL_TRIAL_ADMIN));
  }

  public static User user(Set<Grant> grants) {
    return new User(
        randomString(),
        randomPersonIdentifier(),
        new CustomerIdentifier(UUID.randomUUID()),
        randomInstitutionIdentifier(),
        grants);
  }

  public static URI organizationId(OrganizationIdentifier institutionIdentifier) {
    return getNvaApiId(institutionIdentifier.value(), ORGANIZATION_PATH);
  }

  public static OrganizationIdentifier randomInstitutionIdentifier() {
    return new OrganizationIdentifier(randomInteger() + ".0.0.0");
  }

  public static OrganizationIdentifier unitIdentifier(
      OrganizationIdentifier institutionIdentifier, int unitNumber) {
    return new OrganizationIdentifier(
        institutionIdentifier.institutionNumber() + "." + unitNumber + ".0.0");
  }

  public static ApprovalIdentifier randomApprovalIdentifier() {
    return new ApprovalIdentifier(UUID.randomUUID());
  }

  public static PersonIdentifier randomPersonIdentifier() {
    return new PersonIdentifier(randomInteger().toString());
  }

  public static String randomPeriodIdentifier() {
    return randomString();
  }

  public static String randomPeriodYear() {
    return String.valueOf(1900 + randomInteger(200));
  }

  private static Inclusion randomInclusion() {
    return new Inclusion(randomInstitutionIdentifier(), randomInteger());
  }

  public static ProjectIdentifier randomProjectIdentifier() {
    return ProjectIdentifier.fromValue(randomInteger().toString());
  }
}
