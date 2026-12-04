package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.applicationAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrialAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Year;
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
  private static final String OLDEST_PERIOD_ID = randomPeriodYear();
  private static final String NEWEST_PERIOD_ID =
      Year.parse(OLDEST_PERIOD_ID).plusYears(1).toString();

  private ClinicalTrialRepository repository;
  private PeriodService service;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.repositoryOf(LocalDynamoDbTable.create(TABLE_NAME), TABLE_NAME);
    service = new PeriodService(repository);
  }

  @Test
  void shouldPersistPeriodWhenCallerIsApplicationAdmin() throws Exception {
    var periodIdentifier = randomPeriodYear();

    service.save(new Period(periodIdentifier, null), applicationAdmin());

    assertThat(repository.findPeriod(periodIdentifier).orElseThrow().version(), is(FIRST_VERSION));
  }

  @Test
  void shouldListPeriodsNewestFirst() throws Exception {
    service.save(new Period(OLDEST_PERIOD_ID, null), applicationAdmin());
    service.save(new Period(NEWEST_PERIOD_ID, null), applicationAdmin());

    assertThat(
        service.list(applicationAdmin()).stream().map(Period::identifier).toList(),
        contains(NEWEST_PERIOD_ID, OLDEST_PERIOD_ID));
  }

  @Test
  void shouldListPeriodsWhenCallerIsClinicalTrialAdmin() throws Exception {
    service.save(new Period(NEWEST_PERIOD_ID, null), applicationAdmin());

    assertThat(
        service.list(clinicalTrialAdmin()).stream().map(Period::identifier).toList(),
        contains(NEWEST_PERIOD_ID));
  }

  @Test
  void shouldThrowForbiddenWhenListingWithoutAdminGrant() {
    assertThrows(ForbiddenException.class, () -> service.list(randomUser()));
  }

  @Test
  void shouldThrowBadRequestWhenPeriodIdentifierIsNotAYear() {
    var period = new Period("2026-H1", null);

    assertThrows(BadRequestException.class, () -> service.save(period, applicationAdmin()));
  }

  @Test
  void shouldThrowForbiddenWhenCallerIsNotApplicationAdmin() {
    var period = new Period(randomPeriodYear(), null);

    assertThrows(ForbiddenException.class, () -> service.save(period, randomUser()));
  }
}
