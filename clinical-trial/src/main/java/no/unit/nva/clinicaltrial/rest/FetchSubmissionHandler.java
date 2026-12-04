package no.unit.nva.clinicaltrial.rest;

import static no.unit.nva.clinicaltrial.rest.util.RequestUtils.getPeriodIdentifier;
import static no.unit.nva.clinicaltrial.rest.util.RequestUtils.getProjectIdentifier;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;
import static org.apache.hc.core5.http.HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS;
import static org.apache.hc.core5.http.HttpHeaders.ETAG;

import com.amazonaws.services.lambda.runtime.Context;
import java.net.HttpURLConnection;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.SubmissionResponse;
import no.unit.nva.clinicaltrial.service.SubmissionService;
import no.unit.nva.cristin.persistence.model.Submission;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class FetchSubmissionHandler extends ApiGatewayHandler<Void, SubmissionResponse> {

  private final transient SubmissionService service;

  @JacocoGenerated
  public FetchSubmissionHandler() {
    this(SubmissionService.defaultService(), new Environment());
  }

  public FetchSubmissionHandler(SubmissionService service, Environment environment) {
    super(Void.class, environment);
    this.service = service;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    // no-op
  }

  @Override
  protected SubmissionResponse processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    var submission =
        service.find(
            getProjectIdentifier(requestInfo),
            getPeriodIdentifier(requestInfo),
            fromRequestInfo(requestInfo));
    addHeaders(submission);
    return SubmissionResponse.from(submission);
  }

  private void addHeaders(Submission submission) {
    addAdditionalHeaders(() ->
        Map.of(
            ETAG,
            EntityTag.fromVersion(submission.version()).headerValue(),
            ACCESS_CONTROL_EXPOSE_HEADERS,
            ETAG));
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, SubmissionResponse output) {
    return HttpURLConnection.HTTP_OK;
  }
}
