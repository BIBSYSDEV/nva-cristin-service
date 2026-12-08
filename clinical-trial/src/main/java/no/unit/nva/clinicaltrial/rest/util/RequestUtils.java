package no.unit.nva.clinicaltrial.rest.util;

import static no.unit.nva.cristin.common.Utils.getValidIdentifier;
import static nva.commons.core.attempt.Try.attempt;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import no.unit.nva.identifiers.ProjectIdentifier;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;

public final class RequestUtils {

  private static final String OPERATION_NAME = "operationName";
  private static final String IDENTIFIER = "identifier";
  private static final String PERIOD_IDENTIFIER = "periodIdentifier";
  private static final String MISSING_PERIOD_IDENTIFIER =
      "Reporting period is missing from the request path";
  private static final String MISSING_IDENTIFIER = "Identifier is missing from the request path";
  private static final String INVALID_PROJECT_IDENTIFIER =
      "Project identifier must be a Cristin sequence number";

  private RequestUtils() {}

  public static Optional<String> getOperationName(RequestInfo requestInfo) {
    return Optional.ofNullable(requestInfo.getRequestContext())
        .map(requestContext -> requestContext.get(OPERATION_NAME))
        .map(JsonNode::asText);
  }

  public static ProjectIdentifier getProjectIdentifier(RequestInfo requestInfo)
      throws ApiGatewayException {
    var identifier = getValidIdentifier(requestInfo);
    return attempt(() -> ProjectIdentifier.fromValue(identifier))
        .orElseThrow(_ -> new BadRequestException(INVALID_PROJECT_IDENTIFIER));
  }

  public static String getIdentifier(RequestInfo requestInfo) throws BadRequestException {
    return attempt(() -> requestInfo.getPathParameter(IDENTIFIER))
        .orElseThrow(_ -> new BadRequestException(MISSING_IDENTIFIER));
  }

  public static String getPeriodIdentifier(RequestInfo requestInfo) throws BadRequestException {
    return attempt(() -> requestInfo.getPathParameter(PERIOD_IDENTIFIER))
        .orElseThrow(_ -> new BadRequestException(MISSING_PERIOD_IDENTIFIER));
  }
}
