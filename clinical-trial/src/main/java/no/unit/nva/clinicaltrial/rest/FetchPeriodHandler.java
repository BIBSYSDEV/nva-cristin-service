package no.unit.nva.clinicaltrial.rest;

import static java.net.HttpURLConnection.HTTP_OK;
import static no.unit.nva.clinicaltrial.rest.util.RequestUtils.getIdentifier;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_BACKEND_FETCH_FAILED;
import static no.unit.nva.cristin.projects.actor.RequestActor.userFrom;
import static nva.commons.core.attempt.Try.attempt;
import static org.apache.hc.core5.http.HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS;
import static org.apache.hc.core5.http.HttpHeaders.ETAG;

import com.amazonaws.services.lambda.runtime.Context;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.FetchPeriodResponse;
import no.unit.nva.clinicaltrial.service.PeriodService;
import no.unit.nva.cristin.persistence.model.Period;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class FetchPeriodHandler extends ApiGatewayHandler<Void, FetchPeriodResponse> {

  private final transient PeriodService service;

  @JacocoGenerated
  public FetchPeriodHandler() {
    this(PeriodService.defaultService(), new Environment());
  }

  public FetchPeriodHandler(PeriodService service, Environment environment) {
    super(Void.class, environment);
    this.service = service;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    // no-op
  }

  @Override
  protected FetchPeriodResponse processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    var period =
        attempt(() -> service.find(getIdentifier(requestInfo), userFrom(requestInfo)))
            .orElseThrow(failure -> apiGatewayExceptionOf(failure.getException()));
    addHeaders(period);
    return FetchPeriodResponse.from(period);
  }

  private void addHeaders(Period period) {
    addAdditionalHeaders(() ->
        Map.of(
            ETAG,
            EntityTag.fromVersion(period.version()).headerValue(),
            ACCESS_CONTROL_EXPOSE_HEADERS,
            ETAG));
  }

  private static ApiGatewayException apiGatewayExceptionOf(Exception exception) {
    return exception instanceof ApiGatewayException apiGatewayException
        ? apiGatewayException
        : new BadGatewayException(ERROR_MESSAGE_BACKEND_FETCH_FAILED);
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, FetchPeriodResponse output) {
    return HTTP_OK;
  }
}
