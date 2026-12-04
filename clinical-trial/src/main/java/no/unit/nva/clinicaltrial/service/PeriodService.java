package no.unit.nva.clinicaltrial.service;

import static no.unit.nva.cristin.persistence.model.Grant.APPLICATION_ADMIN;

import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.User;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.core.JacocoGenerated;

public class PeriodService {

  private final transient ClinicalTrialRepository repository;

  public PeriodService(ClinicalTrialRepository repository) {
    this.repository = repository;
  }

  @JacocoGenerated
  public static PeriodService defaultService() {
    return new PeriodService(ClinicalTrialRepository.defaultRepository());
  }

  public void save(Period period, User user)
      throws ApiGatewayException, ConditionFailedException, ItemNotFoundException {
    verifyApplicationAdmin(user);
    repository.save(user, period);
  }

  private static void verifyApplicationAdmin(User user) throws ForbiddenException {
    if (!user.grants().contains(APPLICATION_ADMIN)) {
      throw new ForbiddenException();
    }
  }
}
