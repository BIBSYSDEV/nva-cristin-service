package no.unit.nva.clinicaltrial.model;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static no.unit.nva.cristin.model.Constants.NONE;
import static no.unit.nva.cristin.model.JsonPropertyNames.DEPTH;
import static no.unit.nva.cristin.model.JsonPropertyNames.IDENTIFIER;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.organizationId;
import static no.unit.nva.utils.UriUtils.extractLastPathElement;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import no.unit.nva.client.FetchApiClient;
import no.unit.nva.clinicaltrial.service.OrganizationLookup;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.model.Organization;
import nva.commons.apigateway.exceptions.NotFoundException;

public final class OrganizationFixtures {

  public static final String NORWAY = "NO";

  private OrganizationFixtures() {}

  public static Organization norwegianOrganization(OrganizationIdentifier identifier) {
    return organization(identifier, NORWAY);
  }

  public static Organization norwegianOrganizationPartOf(
      OrganizationIdentifier identifier, Organization topLevel) {
    return new Organization.Builder()
        .withId(organizationId(identifier))
        .withCountry(NORWAY)
        .withPartOf(List.of(topLevel))
        .build();
  }

  public static Organization organization(OrganizationIdentifier identifier, String country) {
    return new Organization.Builder()
        .withId(organizationId(identifier))
        .withCountry(country)
        .build();
  }

  public static OrganizationLookup organizationsLookingUp(Organization... organizations) {
    return new OrganizationLookup(lookingUp(organizations));
  }

  public static FetchApiClient<Map<String, String>, Organization> lookingUp(
      Organization... organizations) {
    var byLookup =
        Stream.of(organizations).collect(toMap(OrganizationFixtures::lookupOf, identity()));
    return lookup ->
        Optional.ofNullable(byLookup.get(lookup))
            .orElseThrow(() -> new NotFoundException("Organization not found"));
  }

  private static Map<String, String> lookupOf(Organization organization) {
    return Map.of(IDENTIFIER, extractLastPathElement(organization.getId()), DEPTH, NONE);
  }
}
