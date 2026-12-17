package no.unit.nva.utils;

import nva.commons.apigateway.RequestInfo;

public class LogUtils {

  public static final String LOG_IDENTIFIERS =
      "Client has Cristin identifier {} from organization {}";
  private static final String NOT_PRESENT = "not present";
  private static final String REQUEST_RECEIVED_FROM_CLIENT =
      "Request received: operation=%s, entity=%s, clientId=%s, institution=%s";
  private static final String REQUEST_RECEIVED_FROM_PERSON =
      "Request received: operation=%s, entity=%s, personIdentifier=%s, institution=%s";

  private enum Entity {
    INTERNAL_BACKEND,
    THIRD_PARTY,
    USER
  }

  /**
   * Creates the line to log when a request reaches a handler. Requests from users are identified by
   * the person identifier, requests from machine clients by the client id. Only values from the
   * token are included, never values from the request path or body.
   */
  public static String requestReceived(Class<?> handler, RequestInfo requestInfo) {
    return isMachineClient(requestInfo)
        ? requestReceivedFromClient(handler, requestInfo)
        : requestReceivedFromUser(handler, requestInfo);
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

  private static boolean isMachineClient(RequestInfo requestInfo) {
    return requestInfo.clientIsInternalBackend() || requestInfo.clientIsThirdParty();
  }

  private static String requestReceivedFromUser(Class<?> handler, RequestInfo requestInfo) {
    return String.format(
        REQUEST_RECEIVED_FROM_PERSON,
        handler.getSimpleName(),
        Entity.USER,
        extractCristinIdentifier(requestInfo),
        extractOrgIdentifier(requestInfo));
  }

  private static String requestReceivedFromClient(Class<?> handler, RequestInfo requestInfo) {
    return String.format(
        REQUEST_RECEIVED_FROM_CLIENT,
        handler.getSimpleName(),
        extractMachineClientEntity(requestInfo),
        extractClientId(requestInfo),
        extractOrgIdentifier(requestInfo));
  }

  /**
   * Extracts the entity of a machine client: internal backend or third party. A machine client that
   * is both is treated as internal backend.
   */
  private static Entity extractMachineClientEntity(RequestInfo requestInfo) {
    return requestInfo.clientIsInternalBackend() ? Entity.INTERNAL_BACKEND : Entity.THIRD_PARTY;
  }
}
