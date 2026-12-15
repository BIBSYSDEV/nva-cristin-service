package no.unit.nva.clinicaltrial.service;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static nva.commons.core.attempt.Try.attempt;

import java.net.URI;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.OrganizationIdentifier;
import no.unit.nva.model.Organization;

public final class ProjectAffiliations {

  private ProjectAffiliations() {}

  public static Collection<OrganizationIdentifier> oneForEachInstitution(NvaProject project) {
    return project.getContributors().stream()
        .filter(Objects::nonNull)
        .map(NvaContributor::roles)
        .flatMap(List::stream)
        .filter(Objects::nonNull)
        .map(Role::affiliation)
        .filter(Objects::nonNull)
        .map(Organization::getId)
        .filter(Objects::nonNull)
        .map(ProjectAffiliations::organizationIdentifierOf)
        .flatMap(Optional::stream)
        .collect(
            toMap(
                OrganizationIdentifier::institutionNumber,
                identity(),
                (affiliation, _) -> affiliation,
                LinkedHashMap::new))
        .values();
  }

  private static Optional<OrganizationIdentifier> organizationIdentifierOf(URI affiliation) {
    return attempt(() -> OrganizationIdentifier.fromUri(affiliation)).toOptional();
  }
}
