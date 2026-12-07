package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_OK;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_BACKEND_FETCH_FAILED;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;
import static nva.commons.core.attempt.Try.attempt;

import com.amazonaws.services.lambda.runtime.Context;
import no.unit.nva.clinicaltrial.rest.model.ListPeriodsResponse;
import no.unit.nva.clinicaltrial.service.PeriodService;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class ListPeriodsHandler extends ApiGatewayHandler<Void, ListPeriodsResponse> {

  private final transient PeriodService service;

  @JacocoGenerated
  public ListPeriodsHandler() {
    this(PeriodService.defaultService(), new Environment());
  }

  public ListPeriodsHandler(PeriodService service, Environment environment) {
    super(Void.class, environment);
    this.service = service;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    // no-op
  }

  @Override
  protected ListPeriodsResponse processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    return attempt(() -> service.list(fromRequestInfo(requestInfo)))
        .map(ListPeriodsResponse::from)
        .orElseThrow(failure -> apiGatewayExceptionOf(failure.getException()));
  }

  private static ApiGatewayException apiGatewayExceptionOf(Exception exception) {
    return exception instanceof ApiGatewayException apiGatewayException
        ? apiGatewayException
        : new BadGatewayException(ERROR_MESSAGE_BACKEND_FETCH_FAILED);
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, ListPeriodsResponse output) {
    return HTTP_OK;
  }
}
