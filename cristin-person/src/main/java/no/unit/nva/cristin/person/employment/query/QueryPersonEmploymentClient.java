package no.unit.nva.cristin.person.employment.query;

import static java.util.Arrays.asList;
import static no.unit.nva.cristin.model.Constants.BASE_PATH;
import static no.unit.nva.cristin.model.Constants.CRISTIN_API_URL;
import static no.unit.nva.cristin.model.Constants.CRISTIN_PER_PAGE_PARAM;
import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.model.Constants.HTTPS;
import static no.unit.nva.cristin.model.Constants.PERSON_PATH;
import static no.unit.nva.cristin.model.Constants.PERSON_PATH_NVA;
import static no.unit.nva.cristin.model.JsonPropertyNames.PAGE;
import static no.unit.nva.cristin.person.employment.Constants.EMPLOYMENT_PATH;
import static no.unit.nva.cristin.person.employment.Constants.EMPLOYMENT_PATH_CRISTIN;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import no.unit.nva.cristin.common.Utils;
import no.unit.nva.cristin.common.client.ApiClient;
import no.unit.nva.cristin.model.SearchResponse;
import no.unit.nva.cristin.person.model.cristin.CristinPersonEmployment;
import no.unit.nva.cristin.person.model.nva.Employment;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadRequestException;
import nva.commons.core.paths.UriWrapper;

public class QueryPersonEmploymentClient extends ApiClient {

  public static final String EMPLOYMENT_QUERY_CONTEXT =
      "https://example.org/person-employment-search-context.json";
  public static final String BAD_REQUEST_FROM_UPSTREAM =
      "Upstream returned Bad Request. This might occur if "
          + "person identifier is not found in upstream";
  public static final int MAX_PAGE_SIZE = 1000;

  public QueryPersonEmploymentClient(HttpClient client) {
    super(client);
  }

  /** Fetches Cristin data from upstream into response object serialized to client. */
  public SearchResponse<Employment> generateQueryResponse(String identifier)
      throws ApiGatewayException {
    return generateQueryResponse(identifier, _ -> true);
  }

  /**
   * Fetches Cristin data from upstream into response object serialized to client, keeping only
   * employments at the given Cristin institution.
   */
  public SearchResponse<Employment> generateQueryResponse(String identifier, String institution)
      throws ApiGatewayException {
    return generateQueryResponse(
        identifier, employment -> isAtInstitution(employment, institution));
  }

  private SearchResponse<Employment> generateQueryResponse(
      String identifier, Predicate<Employment> filter) throws ApiGatewayException {
    var startRequestTime = System.currentTimeMillis();
    var idUri = generateIdUri(identifier);
    var cristinEmployments = fetchAllPages(identifier, idUri);
    var requestTime = calculateProcessingTime(startRequestTime, System.currentTimeMillis());
    var employments =
        mapEmploymentsToNvaFormat(identifier, cristinEmployments).stream().filter(filter).toList();

    return new SearchResponse<Employment>(idUri)
        .withContext(EMPLOYMENT_QUERY_CONTEXT)
        .withProcessingTime(requestTime)
        .withSize(employments.size())
        .withHits(employments);
  }

  /**
   * Cristin pages the employments of a person, so all pages are fetched. Stops at the first page
   * that is not full.
   */
  private List<CristinPersonEmployment> fetchAllPages(String identifier, URI idUri)
      throws ApiGatewayException {
    var cristinEmployments = new ArrayList<CristinPersonEmployment>();
    var page = 1;
    List<CristinPersonEmployment> currentPage;
    do {
      currentPage = fetchPage(identifier, idUri, page++);
      cristinEmployments.addAll(currentPage);
    } while (currentPage.size() >= MAX_PAGE_SIZE);
    return cristinEmployments;
  }

  private List<CristinPersonEmployment> fetchPage(String identifier, URI idUri, int page)
      throws ApiGatewayException {
    var response = fetchQueryResults(generateCristinUri(identifier, page));
    checkResponseForBadRequestIndicatingNotFoundIdentifier(response.statusCode());
    checkHttpStatusCode(idUri, response.statusCode(), response.body());
    return asList(getDeserializedResponse(response, CristinPersonEmployment[].class));
  }

  private static List<Employment> mapEmploymentsToNvaFormat(
      String identifier, List<CristinPersonEmployment> cristinEmployments) {
    return cristinEmployments.stream()
        .map(cristinEmployment -> cristinEmployment.toEmployment(identifier))
        .collect(Collectors.toList());
  }

  private static boolean isAtInstitution(Employment employment, String institution) {
    return Optional.ofNullable(employment.getOrganization())
        .map(Utils::extractInstitution)
        .map(institution::equals)
        .orElse(false);
  }

  private void checkResponseForBadRequestIndicatingNotFoundIdentifier(int statusCode)
      throws BadRequestException {
    if (statusCode == HttpURLConnection.HTTP_BAD_REQUEST) {
      throw new BadRequestException(BAD_REQUEST_FROM_UPSTREAM);
    }
  }

  private URI generateCristinUri(String personId, int page) {
    return UriWrapper.fromUri(CRISTIN_API_URL)
        .addChild(PERSON_PATH)
        .addChild(personId)
        .addChild(EMPLOYMENT_PATH_CRISTIN)
        .addQueryParameter(PAGE, String.valueOf(page))
        .addQueryParameter(CRISTIN_PER_PAGE_PARAM, String.valueOf(MAX_PAGE_SIZE))
        .getUri();
  }

  private URI generateIdUri(String personId) {
    return new UriWrapper(HTTPS, DOMAIN_NAME)
        .addChild(BASE_PATH)
        .addChild(PERSON_PATH_NVA)
        .addChild(personId)
        .addChild(EMPLOYMENT_PATH)
        .getUri();
  }
}
