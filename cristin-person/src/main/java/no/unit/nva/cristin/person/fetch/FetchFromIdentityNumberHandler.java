package no.unit.nva.cristin.person.fetch;

import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_INVALID_PAYLOAD;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_INVALID_QUERY_PARAMETER_ON_PERSON_LOOKUP;
import static no.unit.nva.cristin.common.client.CristinAuthenticator.getHttpClient;
import static no.unit.nva.utils.AccessUtils.clientIsCustomerAdministrator;
import static no.unit.nva.utils.AccessUtils.requesterIsUserAdministrator;
import static no.unit.nva.utils.LogUtils.extractClientId;
import static no.unit.nva.utils.LogUtils.extractCristinIdentifier;
import static no.unit.nva.utils.LogUtils.extractOrgIdentifier;
import static nva.commons.core.attempt.Try.attempt;

import com.amazonaws.services.lambda.runtime.Context;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import no.unit.nva.cristin.person.client.CristinPersonApiClient;
import no.unit.nva.cristin.person.model.nva.PersonLookupResult;
import no.unit.nva.cristin.person.model.nva.ThirdPartyPersonLookupResponse;
import no.unit.nva.cristin.person.model.nva.TypedValue;
import no.unit.nva.cristin.person.validation.NationalIdentityNumberValidator;
import no.unit.nva.utils.UriUtils;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@JacocoGenerated
public class FetchFromIdentityNumberHandler
    extends ApiGatewayHandler<TypedValue, PersonLookupResult> {

  private static final Logger logger =
      LoggerFactory.getLogger(FetchFromIdentityNumberHandler.class);

  private static final String NIN_TYPE = "NationalIdentificationNumber";
  private static final String NOT_AUTHORIZED_TO_USE_THIS_ENDPOINT =
      "Client is not authorized to use this endpoint";
  private static final String FOUND_THE_FOLLOWING_RESOURCE =
      "Client found the following resource: {}";
  private static final String REQUESTED_BY_GUI_USER =
      "Person lookup by NIN requested by GUI user with Cristin identifier {} from organization {}";
  private static final String REQUESTED_BY_INTERNAL_BACKEND =
      "Person lookup by NIN requested by internal backend";
  private static final String REQUESTED_BY_THIRD_PARTY =
      "Person lookup by NIN requested by third party with clientId={}, clientInstitution={}";
  private static final String THIRD_PARTY_LOOKUP_FOUND_PERSON =
      "Third-party person lookup by NIN: clientId={}, clientInstitution={}, "
          + "resolvedPersonIdentifier={}";
  private static final String THIRD_PARTY_LOOKUP_NO_MATCH =
      "Third-party person lookup by NIN: clientId={}, clientInstitution={}, no person resolved";

  private final transient CristinPersonApiClient apiClient;
  private final transient NationalIdentityNumberValidator nationalIdentityNumberValidator;

  @JacocoGenerated
  @SuppressWarnings("unused")
  public FetchFromIdentityNumberHandler() {
    this(new Environment());
  }

  @JacocoGenerated
  public FetchFromIdentityNumberHandler(Environment environment) {
    this(new CristinPersonApiClient(getHttpClient()), environment);
  }

  public FetchFromIdentityNumberHandler(CristinPersonApiClient apiClient, Environment environment) {
    super(TypedValue.class, environment);
    this.apiClient = apiClient;
    this.nationalIdentityNumberValidator = new NationalIdentityNumberValidator(environment);
  }

  @Override
  protected void validateRequest(TypedValue input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {

    // no-op
  }

  @Override
  protected PersonLookupResult processInput(
      TypedValue input, RequestInfo requestInfo, Context context) throws ApiGatewayException {

    logRequester(requestInfo);

    if (!clientIsAuthorized(requestInfo)) {
      logger.info(NOT_AUTHORIZED_TO_USE_THIS_ENDPOINT);
      throw new ForbiddenException();
    }

    validateQueryParameters(requestInfo);
    validateInput(input);

    return requestInfo.clientIsThirdParty() && !requestInfo.clientIsInternalBackend()
        ? lookUpAsThirdParty(input, requestInfo)
        : apiClient.getPersonFromNationalIdentityNumber(input.value());
  }

  /**
   * Logs who requested the lookup, so GUI users, internal backend and third parties can be told
   * apart. Only values from the token are logged.
   */
  private static void logRequester(RequestInfo requestInfo) {
    if (requestInfo.clientIsInternalBackend()) {
      logger.info(REQUESTED_BY_INTERNAL_BACKEND);
    } else if (requestInfo.clientIsThirdParty()) {
      logger.info(
          REQUESTED_BY_THIRD_PARTY,
          extractClientId(requestInfo),
          extractOrgIdentifier(requestInfo));
    } else {
      logger.info(
          REQUESTED_BY_GUI_USER,
          extractCristinIdentifier(requestInfo),
          extractOrgIdentifier(requestInfo));
    }
  }

  /**
   * Looks up a person for a third-party client and logs the outcome. Only values from the token and
   * from Cristin's response are logged, never the national identity number.
   */
  private ThirdPartyPersonLookupResponse lookUpAsThirdParty(
      TypedValue input, RequestInfo requestInfo) throws ApiGatewayException {
    var clientId = extractClientId(requestInfo);
    var institution = extractOrgIdentifier(requestInfo);
    try {
      var person = apiClient.getPersonFromNationalIdentityNumber(input.value());
      logger.info(
          THIRD_PARTY_LOOKUP_FOUND_PERSON,
          clientId,
          institution,
          UriUtils.extractLastPathElement(person.id()));
      return ThirdPartyPersonLookupResponse.fromPerson(person);
    } catch (NotFoundException notFound) {
      logger.info(THIRD_PARTY_LOOKUP_NO_MATCH, clientId, institution);
      throw notFound;
    }
  }

  @Override
  protected Integer getSuccessStatusCode(TypedValue input, PersonLookupResult output) {
    var personCristinId = attempt(() -> getPotentialPersonId(output)).orElse(fail -> null);
    logger.info(FOUND_THE_FOLLOWING_RESOURCE, personCristinId);

    return HttpURLConnection.HTTP_OK;
  }

  private static String getPotentialPersonId(PersonLookupResult output) {
    return Optional.ofNullable(output)
        .map(PersonLookupResult::getId)
        .map(URI::toString)
        .orElse(null);
  }

  private boolean clientIsAuthorized(RequestInfo requestInfo) {
    return requesterIsUserAdministrator(requestInfo)
        || clientIsCustomerAdministrator(requestInfo)
        || requestInfo.clientIsThirdParty();
  }

  private void validateQueryParameters(RequestInfo requestInfo) throws BadRequestException {
    if (!requestInfo.getQueryParameters().keySet().isEmpty()) {
      throw new BadRequestException(ERROR_MESSAGE_INVALID_QUERY_PARAMETER_ON_PERSON_LOOKUP);
    }
  }

  private void validateInput(TypedValue input) throws BadRequestException {
    if (Objects.nonNull(input)
        && NIN_TYPE.equals(input.type())
        && Objects.nonNull(input.value())
        && isValidNationalIdentificationNumber(input.value())) {

      return;
    }
    throw new BadRequestException(ERROR_MESSAGE_INVALID_PAYLOAD);
  }

  private boolean isValidNationalIdentificationNumber(String nationalIdentificationNumber) {
    return nationalIdentityNumberValidator.isValid(nationalIdentificationNumber);
  }
}
