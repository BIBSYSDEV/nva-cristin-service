package no.unit.nva.cristin.projects.create;

import static java.util.Objects.isNull;
import static java.util.stream.Collectors.toSet;
import static no.unit.nva.cristin.model.Constants.DEFAULT_RESPONSE_MEDIA_TYPES;
import static no.unit.nva.cristin.projects.actor.RequestActor.fromRequestInfo;
import static no.unit.nva.utils.LogUtils.LOG_IDENTIFIERS;
import static no.unit.nva.utils.LogUtils.extractCristinIdentifier;
import static no.unit.nva.utils.LogUtils.extractOrgIdentifier;
import static no.unit.nva.utils.UriUtils.extractLastPathElement;

import com.amazonaws.services.lambda.runtime.Context;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.access.HandlerAccessCheck;
import no.unit.nva.common.IdCreatedLogger;
import no.unit.nva.cristin.common.Utils;
import no.unit.nva.cristin.common.client.CristinAuthenticator;
import no.unit.nva.cristin.persistence.ClinicalTrialRepository;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ApprovalIdentifier;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.projects.model.nva.LinkedApproval;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.validation.Validator;
import nva.commons.apigateway.ApiGatewayHandler;
import nva.commons.apigateway.MediaType;
import nva.commons.apigateway.RequestInfo;
import nva.commons.apigateway.RestRequestHandler;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.apigateway.exceptions.ConflictException;
import nva.commons.apigateway.exceptions.ForbiddenException;
import nva.commons.core.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CreateCristinProjectHandler extends ApiGatewayHandler<NvaProject, NvaProject> {

  private static final Logger logger = LoggerFactory.getLogger(CreateCristinProjectHandler.class);

  public static final String PROJECT_ALREADY_HAS_LINKED_APPROVALS =
      "Linked approvals are already stored for this project";
  public static final String CREATED_PROJECT_HAS_NO_IDENTIFIER =
      "Upstream returned a project without an identifier";

  private final transient CreateCristinProjectApiClient apiClient;
  private final transient ClinicalTrialRepository repository;

  /** Create CreateCristinProjectHandler with default authenticated HttpClient. */
  @SuppressWarnings("unused")
  public CreateCristinProjectHandler() {
    this(
        new CreateCristinProjectApiClient(CristinAuthenticator.getHttpClient()),
        ClinicalTrialRepository.defaultRepository(),
        new Environment());
  }

  /**
   * Create CreateCristinProjectHandler with supplied HttpClient.
   *
   * @param apiClient HttpClient to use for access external services
   * @param environment configuration for service
   */
  public CreateCristinProjectHandler(
      CreateCristinProjectApiClient apiClient,
      ClinicalTrialRepository repository,
      Environment environment) {
    super(NvaProject.class, environment);
    this.apiClient = apiClient;
    this.repository = repository;
  }

  /**
   * Implements the main logic of the handler. Any exception thrown by this method will be handled
   * by {@link RestRequestHandler#handleExpectedException} method.
   *
   * @param input The input object to the method. Usually a deserialized json.
   * @param requestInfo Request headers and path.
   * @param context the ApiGateway context.
   * @return the Response body that is going to be serialized in json
   * @throws ApiGatewayException all exceptions are caught by writeFailure and mapped to error codes
   *     through the method {@link RestRequestHandler#getFailureStatusCode}
   */
  @Override
  protected NvaProject processInput(NvaProject input, RequestInfo requestInfo, Context context)
      throws ApiGatewayException {

    HandlerAccessCheck handlerAccessCheck = new CreateProjectHandlerAccessCheck();
    handlerAccessCheck.verifyAccess(requestInfo);

    if (!handlerAccessCheck.isVerified()) {
      throw new ForbiddenException();
    }

    logger.info(
        LOG_IDENTIFIERS, extractCristinIdentifier(requestInfo), extractOrgIdentifier(requestInfo));
    Validator<NvaProject> validator = new CreateCristinProjectValidator();
    validator.validate(input);
    addCreatorDataToInput(input, requestInfo);

    var linkedApprovals = input.getLinkedApprovals();
    if (isNull(linkedApprovals) || linkedApprovals.isEmpty()) {
      return apiClient.createProjectInCristin(input);
    }

    var actor = fromRequestInfo(requestInfo);
    var approvals = approvalIdentifiersOf(linkedApprovals);
    var created = apiClient.createProjectInCristin(input);
    saveApprovals(actor, identifierOf(created), approvals);
    created.setLinkedApprovals(linkedApprovals);

    return created;
  }

  private void saveApprovals(
      Actor actor, String projectIdentifier, Set<ApprovalIdentifier> approvals)
      throws ApiGatewayException {
    try {
      repository.save(actor, new ProjectApprovals(projectIdentifier, approvals, null));
    } catch (ConditionFailedException | ItemNotFoundException failed) {
      throw new ConflictException(PROJECT_ALREADY_HAS_LINKED_APPROVALS);
    }
  }

  private static String identifierOf(NvaProject created) throws ApiGatewayException {
    return Optional.ofNullable(extractLastPathElement(created.getId()))
        .filter(Utils::isPositiveInteger)
        .orElseThrow(() -> new BadGatewayException(CREATED_PROJECT_HAS_NO_IDENTIFIER));
  }

  private static Set<ApprovalIdentifier> approvalIdentifiersOf(
      List<LinkedApproval> linkedApprovals) {
    return linkedApprovals.stream()
        .map(LinkedApproval::id)
        .map(ApprovalIdentifier::fromUri)
        .collect(toSet());
  }

  private void addCreatorDataToInput(NvaProject input, RequestInfo requestInfo) {
    var creator = new ProjectCreatorAppender(requestInfo).getCreator();
    input.setCreator(creator);
  }

  /**
   * Define the success status code.
   *
   * @param input The request input.
   * @param output The response output
   * @return the success status code.
   */
  @Override
  protected Integer getSuccessStatusCode(NvaProject input, NvaProject output) {
    new IdCreatedLogger().logId(output);

    return HttpURLConnection.HTTP_CREATED;
  }

  @Override
  protected List<MediaType> listSupportedMediaTypes() {
    return DEFAULT_RESPONSE_MEDIA_TYPES;
  }

  @Override
  protected void validateRequest(NvaProject input, RequestInfo requestInfo, Context context) {
    // no-op
  }
}
