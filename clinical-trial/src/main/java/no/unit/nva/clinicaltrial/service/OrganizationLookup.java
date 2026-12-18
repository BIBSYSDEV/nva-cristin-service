package no.unit.nva.clinicaltrial.service;

import static java.util.Collections.unmodifiableSet;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static no.unit.nva.cristin.common.ErrorMessages.ERROR_MESSAGE_BACKEND_FETCH_FAILED;
import static no.unit.nva.cristin.model.Constants.NONE;
import static no.unit.nva.cristin.model.JsonPropertyNames.DEPTH;
import static no.unit.nva.cristin.model.JsonPropertyNames.IDENTIFIER;
import static nva.commons.core.attempt.Try.attempt;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.cristin.projects.model.nva.ContributorRoleMapping;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.ApiGatewayException;
import nva.commons.apigateway.exceptions.BadGatewayException;
import nva.commons.apigateway.exceptions.NotFoundException;

public class OrganizationLookup {

  private static final String NORWAY = "NO";
  private static final Set<String> REPORTING_ROLES =
      Set.of(
          ContributorRoleMapping.MANAGER.nvaRoleName(),
          ContributorRoleMapping.LOCAL_MANAGER.nvaRoleName());

  private final transient FetchApiClient<Map<String, String>, Organization> organizationsApi;

  public OrganizationLookup(FetchApiClient<Map<String, String>, Organization> organizationsApi) {
    this.organizationsApi = organizationsApi;
  }

  public Set<Organization> findOrganizationsToIncludeInClinicalTrial(NvaProject project)
      throws ApiGatewayException {
    var organizations = new LinkedHashSet<Organization>();
    for (var organization : affiliationsByInstitution(project).values()) {
      firstResolvable(organization).ifPresent(organizations::add);
    }
    return unmodifiableSet(organizations);
  }

  private Optional<Organization> firstResolvable(List<OrganizationIdentifier> unitsOfInstitution)
      throws ApiGatewayException {
    for (var unit : unitsOfInstitution) {
      var organization =
          fetchOrganization(unit)
              .filter(OrganizationLookup::isNorwegian)
              .map(OrganizationLookup::topLevelOf)
              .map(OrganizationLookup::toOrganization);
      if (organization.isPresent()) {
        return organization;
      }
    }
    return Optional.empty();
  }

  private static Map<String, List<OrganizationIdentifier>> affiliationsByInstitution(
      NvaProject project) {
    return project.getContributors().stream()
        .filter(Objects::nonNull)
        .map(NvaContributor::roles)
        .flatMap(List::stream)
        .filter(Objects::nonNull)
        .filter(OrganizationLookup::isReportingRole)
        .map(Role::affiliation)
        .filter(Objects::nonNull)
        .map(Organization::getId)
        .filter(Objects::nonNull)
        .map(OrganizationLookup::organizationIdentifierOf)
        .flatMap(Optional::stream)
        .distinct()
        .collect(
            groupingBy(OrganizationIdentifier::institutionNumber, LinkedHashMap::new, toList()));
  }

  private static Optional<OrganizationIdentifier> organizationIdentifierOf(URI affiliation) {
    return attempt(() -> OrganizationIdentifier.fromUri(affiliation)).toOptional();
  }

  private Optional<Organization> fetchOrganization(OrganizationIdentifier organizationIdentifier)
      throws ApiGatewayException {
    try {
      return Optional.of(organizationsApi.executeFetch(lookupOf(organizationIdentifier)));
    } catch (NotFoundException organizationIsUnknown) {
      return Optional.empty();
    } catch (ApiGatewayException | RuntimeException organizationsAreUnavailable) {
      throw new BadGatewayException(ERROR_MESSAGE_BACKEND_FETCH_FAILED);
    }
  }

  private static Organization toOrganization(Organization organization) {
    return new Organization.Builder()
        .withId(organization.getId())
        .withAcronym(organization.getAcronym())
        .withLabels(organization.getLabels())
        .withCountry(organization.getCountry())
        .build();
  }

  private static Organization topLevelOf(Organization organization) {
    return partOf(organization).map(OrganizationLookup::topLevelOf).orElse(organization);
  }

  private static Optional<Organization> partOf(Organization organization) {
    return Optional.ofNullable(organization.getPartOf()).stream()
        .flatMap(List::stream)
        .filter(Objects::nonNull)
        .findFirst();
  }

  private static Map<String, String> lookupOf(OrganizationIdentifier organizationIdentifier) {
    return Map.of(IDENTIFIER, organizationIdentifier.value(), DEPTH, NONE);
  }

  private static boolean isReportingRole(Role role) {
    return Objects.nonNull(role.type()) && REPORTING_ROLES.contains(role.type());
  }

  private static boolean isNorwegian(Organization organization) {
    return NORWAY.equals(organization.getCountry());
  }
}
