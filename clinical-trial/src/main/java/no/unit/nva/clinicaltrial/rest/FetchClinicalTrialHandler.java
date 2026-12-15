package no.unit.nva.clinicaltrial.rest;

import static no.unit.nva.clinicaltrial.rest.util.RequestUtils.getProjectIdentifier;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;
import static org.apache.hc.core5.http.HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS;
import static org.apache.hc.core5.http.HttpHeaders.ETAG;

import com.amazonaws.services.lambda.runtime.Context;
import java.net.HttpURLConnection;
import java.util.Map;
import no.unit.nva.clinicaltrial.rest.model.ClinicalTrialResponse;
import no.unit.nva.clinicaltrial.service.ClinicalTrialService;
import no.unit.nva.clinicaltrial.service.ClinicalTrialWithSubmissionsAndOrganizations;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class FetchClinicalTrialHandler extends ApiGatewayHandler<Void, ClinicalTrialResponse> {

  private final transient ClinicalTrialService service;

  @JacocoGenerated
  public FetchClinicalTrialHandler() {
    this(ClinicalTrialService.defaultService(), new Environment());
  }

  public FetchClinicalTrialHandler(ClinicalTrialService service, Environment environment) {
    super(Void.class, environment);
    this.service = service;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    // no-op
  }

  @Override
  protected ClinicalTrialResponse processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    var clinicalTrial =
        service.find(getProjectIdentifier(requestInfo), fromRequestInfo(requestInfo));
    addHeaders(clinicalTrial);
    return ClinicalTrialResponse.from(clinicalTrial);
  }

  private void addHeaders(ClinicalTrialWithSubmissionsAndOrganizations clinicalTrial) {
    addAdditionalHeaders(() ->
        Map.of(
            ETAG,
            EntityTag.fromVersion(clinicalTrial.clinicalTrial().version()).headerValue(),
            ACCESS_CONTROL_EXPOSE_HEADERS,
            ETAG));
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, ClinicalTrialResponse output) {
    return HttpURLConnection.HTTP_OK;
  }
}
