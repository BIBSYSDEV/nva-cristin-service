package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.clinicaltrial.model.ProjectFixtures.projectManagedBy;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.applicationAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.client;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrialAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPersonIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;
import java.util.UUID;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.actor.ClientType;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.identifiers.CustomerIdentifier;
import nva.commons.apigateway.exceptions.ForbiddenException;
import org.junit.jupiter.api.Test;

class ClinicalTrialAccessTest {

  @Test
  void shouldGrantProjectManagerWhenCallerManagesProject() throws Exception {
    var user = randomUser();

    var granted = ClinicalTrialAccess.writer(projectManagedBy(user.personIdentifier()), user);

    assertThat(granted.grants(), is(Set.of(Grant.PROJECT_MANAGER)));
  }

  @Test
  void shouldKeepAdminGrantWhenCallerDoesNotManageProject() throws Exception {
    var admin = clinicalTrialAdmin();

    var granted = ClinicalTrialAccess.writer(projectManagedBy(randomPersonIdentifier()), admin);

    assertThat(granted.grants(), is(Set.of(Grant.CLINICAL_TRIAL_ADMIN)));
  }

  @Test
  void shouldLetApplicationAdminReadProjectTheyDoNotManage() {
    var project = projectManagedBy(randomPersonIdentifier());

    assertDoesNotThrow(() -> ClinicalTrialAccess.verifyReader(project, applicationAdmin()));
  }

  @Test
  void shouldLetBackendClientWriteProjectItDoesNotManage() throws Exception {
    var backendClient = client(ClientType.BACKEND);

    var granted =
        ClinicalTrialAccess.writer(projectManagedBy(randomPersonIdentifier()), backendClient);

    assertThat(granted, is(backendClient));
  }

  @Test
  void shouldLetBackendClientReadProjectItDoesNotManage() {
    var project = projectManagedBy(randomPersonIdentifier());

    assertDoesNotThrow(() -> ClinicalTrialAccess.verifyReader(project, client(ClientType.BACKEND)));
  }

  @Test
  void shouldRefuseThirdPartyClient() {
    var project = projectManagedBy(randomPersonIdentifier());
    var thirdPartyClient = client(ClientType.THIRD_PARTY);

    assertThrows(
        ForbiddenException.class, () -> ClinicalTrialAccess.writer(project, thirdPartyClient));
  }

  @Test
  void shouldRefuseReadFromThirdPartyClient() {
    var project = projectManagedBy(randomPersonIdentifier());
    var thirdPartyClient = client(ClientType.THIRD_PARTY);

    assertThrows(
        ForbiddenException.class,
        () -> ClinicalTrialAccess.verifyReader(project, thirdPartyClient));
  }

  @Test
  void shouldRefuseWriteFromApplicationAdmin() {
    var project = projectManagedBy(randomPersonIdentifier());

    assertThrows(
        ForbiddenException.class, () -> ClinicalTrialAccess.writer(project, applicationAdmin()));
  }

  @Test
  void shouldThrowForbiddenWhenCallerNeitherManagesProjectNorIsAdmin() {
    var project = projectManagedBy(randomPersonIdentifier());

    assertThrows(ForbiddenException.class, () -> ClinicalTrialAccess.writer(project, randomUser()));
  }

  @Test
  void shouldThrowForbiddenWhenProjectManagerIsUnidentifiedAndCallerHasNoPersonIdentifier() {
    var project = projectManagedBy(null);
    var caller =
        new User(
            randomString(),
            null,
            new CustomerIdentifier(UUID.randomUUID()),
            randomInstitutionIdentifier(),
            Set.of());

    assertThrows(ForbiddenException.class, () -> ClinicalTrialAccess.writer(project, caller));
  }
}
