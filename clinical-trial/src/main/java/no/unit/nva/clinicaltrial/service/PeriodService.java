package no.unit.nva.clinicaltrial.service;

import static java.util.Comparator.comparing;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_PERIOD_DOES_NOT_EXIST;
import static no.unit.nva.cristin.persistence.model.Grant.APPLICATION_ADMIN;
import static no.unit.nva.cristin.persistence.model.Grant.BACKEND_CLIENT;
import static no.unit.nva.cristin.persistence.model.Grant.CLINICAL_TRIAL_ADMIN;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.JacocoGenerated;

public class PeriodService {

  private static final String INVALID_PERIOD_IDENTIFIER =
      "Reporting period must be a four digit year";

  private static final Pattern YEAR = Pattern.compile("\\d{4}");

  private static final Set<Grant> PERIOD_READERS =
      Set.of(CLINICAL_TRIAL_ADMIN, APPLICATION_ADMIN, BACKEND_CLIENT);

  private final transient ClinicalTrialRepository repository;

  public PeriodService(ClinicalTrialRepository repository) {
    this.repository = repository;
  }

  @JacocoGenerated
  public static PeriodService defaultService() {
    return new PeriodService(ClinicalTrialRepository.defaultRepository());
  }

  public void save(Period period, Actor actor)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    verifyApplicationAdmin(actor);
    verifyPeriodIdentifier(period.identifier());
    repository.save(actor, period);
  }

  public List<Period> list(Actor actor) throws ForbiddenException {
    verifyUser(actor);
    return repository.listPeriods().stream()
        .sorted(comparing(Period::identifier).reversed())
        .toList();
  }

  public Period find(String periodIdentifier, Actor actor) throws ApiGatewayException {
    verifyUser(actor);
    return repository
        .findPeriod(periodIdentifier)
        .orElseThrow(() -> new NotFoundException(ERROR_MESSAGE_PERIOD_DOES_NOT_EXIST));
  }

  private static void verifyApplicationAdmin(Actor actor) throws ForbiddenException {
    if (!actor.grants().contains(APPLICATION_ADMIN)) {
      throw new ForbiddenException();
    }
  }

  private static void verifyUser(Actor actor) throws ForbiddenException {
    if (PERIOD_READERS.stream().noneMatch(actor.grants()::contains)) {
      throw new ForbiddenException();
    }
  }

  private static void verifyPeriodIdentifier(String identifier) throws BadRequestException {
    if (Objects.isNull(identifier) || !YEAR.matcher(identifier).matches()) {
      throw new BadRequestException(INVALID_PERIOD_IDENTIFIER);
    }
  }
}
