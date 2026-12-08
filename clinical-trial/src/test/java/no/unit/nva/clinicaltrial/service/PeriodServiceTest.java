package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.applicationAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.user;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

import java.time.Year;
import java.util.Set;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.LocalDynamoDbTable;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.Period;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PeriodServiceTest {

  private static final Long FIRST_VERSION = 1L;
  private static final String OLDEST_PERIOD_ID = randomPeriodYear();
  private static final String NEWEST_PERIOD_ID =
      Year.parse(OLDEST_PERIOD_ID).plusYears(1).toString();

  private ClinicalTrialRepository repository;
  private PeriodService service;

  @BeforeEach
  void setUp() {
    repository = LocalDynamoDbTable.init();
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
        service.list().stream().map(Period::identifier).toList(),
        contains(NEWEST_PERIOD_ID, OLDEST_PERIOD_ID));
  }

  @Test
  void shouldListPeriodsWhenCallerHasNoGrant() throws Exception {
    service.save(new Period(NEWEST_PERIOD_ID, null), applicationAdmin());

    assertThat(
        service.list().stream().map(Period::identifier).toList(), contains(NEWEST_PERIOD_ID));
  }

  @Test
  void shouldFindPeriodWhenCallerHasNoGrant() throws Exception {
    service.save(new Period(NEWEST_PERIOD_ID, null), applicationAdmin());

    assertThat(service.find(NEWEST_PERIOD_ID).identifier(), is(NEWEST_PERIOD_ID));
  }

  @Test
  void shouldThrowNotFoundWhenPeriodDoesNotExist() {
    assertThrows(NotFoundException.class, () -> service.find(NEWEST_PERIOD_ID));
  }

  @Test
  void shouldThrowBadRequestWhenPeriodIdentifierIsNotAYear() {
    var period = new Period("2026-H1", null);

    assertThrows(BadRequestException.class, () -> service.save(period, applicationAdmin()));
  }

  @ParameterizedTest
  @EnumSource(mode = EXCLUDE, names = "APPLICATION_ADMIN")
  void shouldThrowForbiddenWhenSavingAsNonApplicationAdmin(Grant grant) {
    var period = new Period(randomPeriodYear(), null);

    assertThrows(ForbiddenException.class, () -> service.save(period, user(Set.of(grant))));
  }
}
