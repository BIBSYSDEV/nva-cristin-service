package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.applicationAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Period;
import nva.commons.apigateway.exceptions.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PeriodServiceTest {

  private static final String TABLE_NAME = "clinical-trial";
  private static final Long FIRST_VERSION = 1L;

  private ClinicalTrialRepository repository;
  private PeriodService service;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.repositoryOf(LocalDynamoDbTable.create(TABLE_NAME), TABLE_NAME);
    service = new PeriodService(repository);
  }

  @Test
  void shouldPersistPeriodWhenCallerIsApplicationAdmin() throws Exception {
    var periodIdentifier = randomPeriodIdentifier();

    service.save(new Period(periodIdentifier, null), applicationAdmin());

    assertThat(repository.findPeriod(periodIdentifier).orElseThrow().version(), is(FIRST_VERSION));
  }

  @Test
  void shouldThrowForbiddenWhenCallerIsNotApplicationAdmin() {
    var period = new Period(randomPeriodIdentifier(), null);

    assertThrows(ForbiddenException.class, () -> service.save(period, randomUser()));
  }
}
