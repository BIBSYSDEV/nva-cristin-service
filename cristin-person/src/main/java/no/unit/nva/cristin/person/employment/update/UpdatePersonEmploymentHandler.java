package no.unit.nva.cristin.person.employment.update;

import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD;
import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;
import static no.unit.nva.cristin.common.Utils.extractCristinInstitutionIdentifier;
import static no.unit.nva.cristin.common.Utils.extractInstitution;
import static no.unit.nva.cristin.common.Utils.getValidEmploymentId;
import static no.unit.nva.cristin.common.Utils.getValidPersonId;
import static no.unit.nva.cristin.common.Utils.readJsonFromInput;
import static no.unit.nva.cristin.model.Constants.DEFAULT_RESPONSE_MEDIA_TYPES;
import static no.unit.nva.cristin.model.JsonPropertyNames.ORGANIZATION;
import static no.unit.nva.utils.LogUtils.LOG_IDENTIFIERS;
import static no.unit.nva.utils.LogUtils.extractCristinIdentifier;
import static no.unit.nva.utils.LogUtils.extractOrgIdentifier;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.List;
import no.unit.nva.cristin.common.client.CristinAuthenticator;
import no.unit.nva.cristin.person.employment.query.QueryPersonEmploymentClient;
import no.unit.nva.cristin.person.model.nva.Employment;
import no.unit.nva.utils.AccessUtils;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.MediaType;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.apigateway.exceptions.NotFoundException;
import nva.commons.core.Environment;
import nva.commons.core.paths.UriWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UpdatePersonEmploymentHandler extends ApiGatewayHandler<String, Void> {

  public static final String EMPLOYMENT_NOT_FOUND = "Employment not found";
  private static final Logger logger = LoggerFactory.getLogger(UpdatePersonEmploymentHandler.class);

  private final transient UpdatePersonEmploymentClient apiClient;
  private final transient QueryPersonEmploymentClient queryClient;

  @SuppressWarnings("unused")
  public UpdatePersonEmploymentHandler() {
    this(
        new UpdatePersonEmploymentClient(CristinAuthenticator.getHttpClient()),
        new QueryPersonEmploymentClient(CristinAuthenticator.getHttpClient()),
        new Environment());
  }

  public UpdatePersonEmploymentHandler(
      UpdatePersonEmploymentClient apiClient,
      QueryPersonEmploymentClient queryClient,
      Environment environment) {
    super(String.class, environment);
    this.apiClient = apiClient;
    this.queryClient = queryClient;
  }

  @Override
  protected Void processInput(String input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    var objectNode = readJsonFromInput(input);
    var isThirdParty = AccessUtils.isRestrictedToOwnInstitution(requestInfo);
    if (isThirdParty) {
      UpdatePersonEmploymentValidator.validateNullFieldsForThirdParty(objectNode);
    }
    UpdatePersonEmploymentValidator.validate(objectNode);
    var cristinJson = new UpdateCristinEmploymentJsonCreator(objectNode).create().getOutput();

    if (cristinJson.isEmpty()) {
      throw new BadRequestException(ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD);
    }

    var personId = getValidPersonId(requestInfo);
    var employmentId = getValidEmploymentId(requestInfo);

    if (isThirdParty) {
      validateThirdPartyUpdate(objectNode, personId, employmentId, requestInfo);
    }

    logger.info(
        LOG_IDENTIFIERS, extractCristinIdentifier(requestInfo), extractOrgIdentifier(requestInfo));

    return apiClient.updatePersonEmploymentInCristin(
        personId, employmentId, cristinJson, extractCristinInstitutionIdentifier(requestInfo));
  }

  @Override
  protected Integer getSuccessStatusCode(String input, Void output) {
    return HttpURLConnection.HTTP_NO_CONTENT;
  }

  @Override
  protected List<MediaType> listSupportedMediaTypes() {
    return DEFAULT_RESPONSE_MEDIA_TYPES;
  }

  @Override
  protected void validateRequest(String input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    validateHasAccessRights(requestInfo);
  }

  private void validateHasAccessRights(RequestInfo requestInfo) throws ForbiddenException {
    if (!AccessUtils.requesterIsUserAdministrator(requestInfo)
        && !requestInfo.clientIsThirdParty()) {
      throw new ForbiddenException();
    }
  }

  /**
   * Third parties can only update employments at their own institution, and can not move an
   * employment to another institution. That they can not remove data is checked before the general
   * validation, so they get the third-party error message.
   */
  private void validateThirdPartyUpdate(
      ObjectNode input, String personId, String employmentId, RequestInfo requestInfo)
      throws ApiGatewayException {
    var ownInstitution = extractCristinInstitutionIdentifier(requestInfo);
    if (input.has(ORGANIZATION)) {
      validateIsAtInstitution(URI.create(input.get(ORGANIZATION).asText()), ownInstitution);
    }
    var employment = findEmployment(personId, employmentId);
    validateIsAtInstitution(employment.getOrganization(), ownInstitution);
  }

  /**
   * Cristin answers 400 when the person does not exist, which the query client turns into a
   * BadRequestException. Here that means the employment does not exist either.
   */
  private Employment findEmployment(String personId, String employmentId)
      throws ApiGatewayException {
    return fetchEmployments(personId).stream()
        .filter(employment -> hasIdentifier(employment, employmentId))
        .findFirst()
        .orElseThrow(() -> new NotFoundException(EMPLOYMENT_NOT_FOUND));
  }

  private List<Employment> fetchEmployments(String personId) throws ApiGatewayException {
    try {
      return queryClient.generateQueryResponse(personId).getHits();
    } catch (BadRequestException _) {
      throw new NotFoundException(EMPLOYMENT_NOT_FOUND);
    }
  }

  private static boolean hasIdentifier(Employment employment, String employmentId) {
    return nonNull(employment.getId())
        && employmentId.equals(UriWrapper.fromUri(employment.getId()).getLastPathElement());
  }

  private static void validateIsAtInstitution(URI organization, String institution)
      throws ForbiddenException {
    if (isNull(organization) || !institution.equals(extractInstitution(organization))) {
      throw new ForbiddenException();
    }
  }
}
