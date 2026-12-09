package no.unit.nva.cristin.projects.update;

import static java.util.stream.Collectors.toSet;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_INVALID_PROJECT_IDENTIFIER;
import static no.unit.nva.cristin.common.Utils.getValidIdentifier;
import static no.unit.nva.cristin.common.Utils.readJsonFromInput;
import static no.unit.nva.cristin.model.Constants.DEFAULT_RESPONSE_MEDIA_TYPES;
import static no.unit.nva.cristin.model.Constants.OBJECT_MAPPER;
import static no.unit.nva.cristin.model.JsonPropertyNames.LINKED_APPROVALS;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;
import static no.unit.nva.cristin.projects.update.UpdateProjectResourceAccessCheck.USER_IDENTIFIER;
import static no.unit.nva.utils.LogUtils.LOG_IDENTIFIERS;
import static no.unit.nva.utils.LogUtils.extractCristinIdentifier;
import static no.unit.nva.utils.LogUtils.extractOrgIdentifier;
import static nva.commons.apigateway.AccessRight.MANAGE_ALL_PROJECTS;
import static nva.commons.core.attempt.Try.attempt;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.HttpURLConnection;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import java.util.Set;
import no.unit.nva.access.HandlerAccessCheck;
import no.unit.nva.access.ResourceAccessCheck;
import no.unit.nva.cristin.common.client.CristinAuthenticator;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.projects.fetch.FetchCristinProjectApiClient;
import no.unit.nva.cristin.projects.model.nva.LinkedApproval;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.identifiers.ApprovalIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import no.unit.nva.validation.Validator;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.MediaType;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UpdateCristinProjectHandler extends ApiGatewayHandler<String, Void> {

  private static final Logger logger = LoggerFactory.getLogger(UpdateCristinProjectHandler.class);

  public static final String ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD =
      "No supported fields in payload, not doing anything";
  public static final String BOTH_ACCESS_RIGHT_AND_PROJECT_OWNERSHIP_ALLOWING_UPDATE =
      "User has required rights by both access right and project ownership, allowing update";
  public static final String LINKED_APPROVALS_CHANGED =
      "Linked approvals were changed by another request";

  private static final TypeReference<List<LinkedApproval>> LINKED_APPROVAL_LIST =
      new TypeReference<>() {};

  private final transient UpdateCristinProjectApiClient cristinApiClient;
  private final transient FetchCristinProjectApiClient fetchApiClient;
  private final transient ClinicalTrialRepository repository;

  @JacocoGenerated
  @SuppressWarnings("unused")
  public UpdateCristinProjectHandler() {
    this(CristinAuthenticator.getHttpClient(), new Environment());
  }

  @JacocoGenerated
  public UpdateCristinProjectHandler(HttpClient httpClient, Environment environment) {
    this(
        new UpdateCristinProjectApiClient(httpClient),
        new FetchCristinProjectApiClient(httpClient),
        ClinicalTrialRepository.defaultRepository(),
        environment);
  }

  /** Creating the handler instance with required parameters. */
  public UpdateCristinProjectHandler(
      UpdateCristinProjectApiClient cristinApiClient,
      FetchCristinProjectApiClient fetchApiClient,
      ClinicalTrialRepository repository,
      Environment environment) {
    super(String.class, environment);
    this.cristinApiClient = cristinApiClient;
    this.fetchApiClient = fetchApiClient;
    this.repository = repository;
  }

  @Override
  protected Void processInput(String input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {
    logger.info(
        LOG_IDENTIFIERS, extractCristinIdentifier(requestInfo), extractOrgIdentifier(requestInfo));

    var objectNode = readJsonFromInput(input);
    Validator<ObjectNode> validator = new ProjectPatchValidator();
    validator.validate(objectNode);
    var cristinJson = new CristinProjectPatchJsonCreator(objectNode).create().getOutput();

    var hasCristinFields = !noSupportedValuesPresent(cristinJson);
    if (!hasCristinFields && !objectNode.has(LINKED_APPROVALS)) {
      throw new BadRequestException(ERROR_MESSAGE_NO_SUPPORTED_FIELDS_IN_PAYLOAD);
    }

    if (!objectNode.has(LINKED_APPROVALS)) {
      patchCristin(hasCristinFields, requestInfo, cristinJson);
      return null;
    }

    var caller = fromRequestInfo(requestInfo);
    var approvals = approvalIdentifiersOf(objectNode.get(LINKED_APPROVALS));
    var projectIdentifier = projectIdentifierOf(requestInfo);
    patchCristin(hasCristinFields, requestInfo, cristinJson);
    persistLinkedApprovals(projectIdentifier, approvals, caller);

    return null;
  }

  private void patchCristin(
      boolean hasCristinFields, RequestInfo requestInfo, ObjectNode cristinJson)
      throws ApiGatewayException {
    if (hasCristinFields) {
      logger.info(BOTH_ACCESS_RIGHT_AND_PROJECT_OWNERSHIP_ALLOWING_UPDATE);
      cristinApiClient.updateProjectInCristin(getValidIdentifier(requestInfo), cristinJson);
    }
  }

  private static ProjectIdentifier projectIdentifierOf(RequestInfo requestInfo)
      throws ApiGatewayException {
    var identifier = getValidIdentifier(requestInfo);
    return attempt(() -> ProjectIdentifier.fromValue(identifier))
        .orElseThrow(_ -> new BadRequestException(ERROR_MESSAGE_INVALID_PROJECT_IDENTIFIER));
  }

  private void persistLinkedApprovals(
      ProjectIdentifier projectIdentifier, Set<ApprovalIdentifier> approvals, Actor caller)
      throws ApiGatewayException {
    var persistedApprovals = findApproval(projectIdentifier);
    if (persistedApprovals.approvals().equals(approvals)) {
      return;
    }
    saveApprovals(
        new ProjectApprovals(projectIdentifier, approvals, persistedApprovals.version()), caller);
  }

  private ProjectApprovals findApproval(ProjectIdentifier projectIdentifier) {
    return repository
        .findProjectApprovals(projectIdentifier)
        .orElseGet(() -> new ProjectApprovals(projectIdentifier, Set.of(), null));
  }

  private void saveApprovals(ProjectApprovals approvals, Actor actor) throws ApiGatewayException {
    try {
      repository.save(actor, approvals);
    } catch (ConditionFailedException | ItemNotFoundException changed) {
      throw new ConflictException(LINKED_APPROVALS_CHANGED);
    }
  }

  private static Set<ApprovalIdentifier> approvalIdentifiersOf(JsonNode linkedApprovals) {
    if (linkedApprovals.isNull()) {
      return Set.of();
    }
    return OBJECT_MAPPER.convertValue(linkedApprovals, LINKED_APPROVAL_LIST).stream()
        .map(LinkedApproval::id)
        .map(ApprovalIdentifier::fromUri)
        .collect(toSet());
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
    if (canEditAllProjects(requestInfo)) {
      return;
    }

    if (missingHandlerOrResourceAccess(requestInfo)) {
      throw new ForbiddenException();
    }
  }

  private boolean canEditAllProjects(RequestInfo requestInfo) {
    return requestInfo.userIsAuthorized(MANAGE_ALL_PROJECTS);
  }

  private boolean noSupportedValuesPresent(ObjectNode cristinJson) {
    return cristinJson.isEmpty();
  }

  private boolean missingHandlerOrResourceAccess(RequestInfo requestInfo)
      throws ApiGatewayException {
    return !hasHandlerAccess(requestInfo) || !hasResourceAccess(requestInfo);
  }

  private boolean hasHandlerAccess(RequestInfo requestInfo) throws ApiGatewayException {
    HandlerAccessCheck handlerAccessCheck = new UpdateProjectHandlerAccessCheck();
    handlerAccessCheck.verifyAccess(requestInfo);

    return handlerAccessCheck.isVerified();
  }

  protected boolean hasResourceAccess(RequestInfo requestInfo) throws ApiGatewayException {
    var projectFromUpstream =
        fetchApiClient.queryOneCristinProjectUsingIdIntoNvaProject(getValidIdentifier(requestInfo));

    ResourceAccessCheck<NvaProject> resourceAccessCheck = new UpdateProjectResourceAccessCheck();
    resourceAccessCheck.verifyAccess(
        projectFromUpstream, Map.of(USER_IDENTIFIER, extractCristinIdentifier(requestInfo)));

    return resourceAccessCheck.isVerified();
  }
}
