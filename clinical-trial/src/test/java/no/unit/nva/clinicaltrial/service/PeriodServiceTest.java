package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.applicationAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static no.unit.nva.testutils.RandomDataGenerator.randomInteger;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Period;
import nva.commons.apigateway.exceptions.BadRequestException;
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
    var periodIdentifier = randomYear();

    service.save(new Period(periodIdentifier, null), applicationAdmin());

    assertThat(repository.findPeriod(periodIdentifier).orElseThrow().version(), is(FIRST_VERSION));
  }

  @Test
  void shouldThrowBadRequestWhenPeriodIdentifierIsNotAYear() {
    var period = new Period("2026-H1", null);

    assertThrows(BadRequestException.class, () -> service.save(period, applicationAdmin()));
  }

  @Test
  void shouldThrowForbiddenWhenCallerIsNotApplicationAdmin() {
    var period = new Period(randomYear(), null);

    assertThrows(ForbiddenException.class, () -> service.save(period, randomUser()));
  }

  private static String randomYear() {
    return String.valueOf(1900 + randomInteger(200));
  }
}
