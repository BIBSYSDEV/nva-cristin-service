package no.unit.nva.utils;

import nva.commons.apigateway.RequestInfo;

public class LogUtils {

  public static final String LOG_IDENTIFIERS =
      "Client has Cristin identifier {} from organization {}";
  public static final String NOT_PRESENT = "not present";
  public static final String REQUEST_RECEIVED =
      "Request received: operation=%s, entity=%s, clientId=%s, institution=%s";

  private enum Entity {
    INTERNAL_BACKEND,
    THIRD_PARTY,
    FRONTEND
  }

  /**
   * Creates the line to log when a request reaches a handler. Only values from the token are
   * included, never values from the request path or body.
   */
  public static String requestReceived(Class<?> handler, RequestInfo requestInfo) {
    return String.format(
        REQUEST_RECEIVED,
        handler.getSimpleName(),
        extractEntity(requestInfo),
        extractClientId(requestInfo),
        extractOrgIdentifier(requestInfo));
  }

  /** Extracts organization identifier from requestInfo or else default value. */
  public static String extractOrgIdentifier(RequestInfo requestInfo) {
    try {
      return requestInfo
          .getTopLevelOrgCristinId()
          .map(UriUtils::extractLastPathElement)
          .orElse(NOT_PRESENT);
    } catch (Exception e) {
      return NOT_PRESENT;
    }
  }

  /** Extracts client id from requestInfo or else default value. */
  public static String extractClientId(RequestInfo requestInfo) {
    try {
      return requestInfo.getClientId().orElse(NOT_PRESENT);
    } catch (Exception e) {
      return NOT_PRESENT;
    }
  }

  /** Extracts cristin identifier from requestInfo or else default value. */
  public static String extractCristinIdentifier(RequestInfo requestInfo) {
    try {
      return UriUtils.extractLastPathElement(requestInfo.getPersonCristinId());
    } catch (Exception e) {
      return NOT_PRESENT;
    }
  }

  /** A client that is both internal backend and third party is treated as internal backend. */
  private static Entity extractEntity(RequestInfo requestInfo) {
    if (requestInfo.clientIsInternalBackend()) {
      return Entity.INTERNAL_BACKEND;
    }
    if (requestInfo.clientIsThirdParty()) {
      return Entity.THIRD_PARTY;
    }
    return Entity.FRONTEND;
  }
}
