package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_CREATED;
import static no.unit.nva.clinicaltrial.rest.util.RequestUtils.getIdentifier;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_BACKEND_FETCH_FAILED;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;

import com.amazonaws.services.lambda.runtime.Context;
import no.unit.nva.clinicaltrial.service.PeriodService;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class SavePeriodHandler extends ApiGatewayHandler<Void, Void> {

  private static final String PERIOD_ALREADY_EXISTS = "Reporting period already exists";
  private final transient PeriodService service;

  @JacocoGenerated
  public SavePeriodHandler() {
    this(PeriodService.defaultService(), new Environment());
  }

  public SavePeriodHandler(PeriodService service, Environment environment) {
    super(Void.class, environment);
    this.service = service;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {}

  @Override
  protected Void processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    save(new Period(getIdentifier(requestInfo), null), fromRequestInfo(requestInfo));
    return null;
  }

  private void save(Period period, Actor actor) throws ApiGatewayException {
    try {
      service.save(period, actor);
    } catch (ConditionFailedException conditionFailed) {
      throw new ConflictException(PERIOD_ALREADY_EXISTS);
    } catch (ItemNotFoundException notFound) {
      throw new BadGatewayException(ERROR_MESSAGE_BACKEND_FETCH_FAILED);
    }
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, Void output) {
    return HTTP_CREATED;
  }
}
