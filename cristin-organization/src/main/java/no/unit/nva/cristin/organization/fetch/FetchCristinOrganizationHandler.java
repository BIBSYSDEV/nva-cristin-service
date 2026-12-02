package no.unit.nva.cristin.organization.fetch;

import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_INVALID_PATH_PARAMETER_FOR_ID_FOUR_NUMBERS;
import static no.unit.nva.cristin.model.JsonPropertyNames.DEPTH;
import static no.unit.nva.cristin.model.JsonPropertyNames.IDENTIFIER;
import static no.unit.nva.cristin.organization.common.HandlerUtil.getValidDepth;
import static no.unit.nva.utils.VersioningUtils.ACCEPT_HEADER_KEY_NAME;
import static no.unit.nva.utils.VersioningUtils.extractVersionFromRequestInfo;
import static nva.commons.core.attempt.Try.attempt;

import com.amazonaws.services.lambda.runtime.Context;
import java.net.HttpURLConnection;
import java.util.Map;
import no.unit.nva.client.ClientProvider;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.common.handler.CristinQueryHandler;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;

public class FetchCristinOrganizationHandler extends CristinQueryHandler<Void, Organization> {

  private final transient ClientProvider<FetchApiClient<Map<String, String>, Organization>>
      clientProvider;

  @JacocoGenerated
  @SuppressWarnings("unused")
  public FetchCristinOrganizationHandler() {
    this(new DefaultOrgFetchClientProvider(), new Environment());
  }

  /** Fetch organization constructor with params. */
  public FetchCristinOrganizationHandler(
      ClientProvider<FetchApiClient<Map<String, String>, Organization>> clientProvider,
      Environment environment) {

    super(Void.class, environment);
    this.clientProvider = clientProvider;
  }

  @Override
  protected void validateRequest(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    validateThatSuppliedParamsIsSupported(requestInfo);
  }

  @Override
  protected Organization processInput(Void input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {

    final var identifier = getValidId(requestInfo);
    final var depth = getValidDepth(requestInfo);
    var params = Map.of(DEPTH, depth, IDENTIFIER, identifier);
    var apiVersion = getApiVersion(requestInfo);

    return clientProvider.getClient(apiVersion).executeFetch(params);
  }

  @Override
  protected Integer getSuccessStatusCode(Void input, Organization output) {
    return HttpURLConnection.HTTP_OK;
  }

  private void validateThatSuppliedParamsIsSupported(RequestInfo requestInfo)
      throws BadRequestException {
    if (!requestInfo.getPathParameters().containsKey(IDENTIFIER)) {
      throw new BadRequestException(ERROR_MESSAGE_INVALID_PATH_PARAMETER_FOR_ID_FOUR_NUMBERS);
    }
  }

  private String getValidId(RequestInfo requestInfo) throws BadRequestException {
    return attempt(() -> OrganizationIdentifier.fromValue(requestInfo.getPathParameter(IDENTIFIER)))
        .map(OrganizationIdentifier::value)
        .orElseThrow(failure ->
            new BadRequestException(ERROR_MESSAGE_INVALID_PATH_PARAMETER_FOR_ID_FOUR_NUMBERS));
  }

  private String getApiVersion(RequestInfo requestInfo) {
    return extractVersionFromRequestInfo(requestInfo, ACCEPT_HEADER_KEY_NAME);
  }
}
