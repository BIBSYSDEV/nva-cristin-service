package no.unit.nva.clinicaltrial.service;

import static java.util.stream.Collectors.toSet;
import static no.unit.nva.cristin.persistence.model.Grant.APPLICATION_ADMIN;
import static no.unit.nva.cristin.persistence.model.Grant.BACKEND_CLIENT;
import static no.unit.nva.cristin.persistence.model.Grant.CLINICAL_TRIAL_ADMIN;
import static no.unit.nva.cristin.persistence.model.Grant.PROJECT_MANAGER;
import static nva.commons.core.attempt.Try.attempt;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.cristin.persistence.model.Grant;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import no.unit.nva.cristin.persistence.model.actor.User;
import no.unit.nva.cristin.projects.model.nva.ContributorRoleMapping;
import no.unit.nva.cristin.projects.model.nva.NvaContributor;
import no.unit.nva.cristin.projects.model.nva.NvaProject;
import no.unit.nva.cristin.projects.model.nva.Person;
import no.unit.nva.cristin.projects.model.nva.Role;
import no.unit.nva.identifiers.PersonIdentifier;
import nva.commons.apigateway.exceptions.ForbiddenException;

public final class ClinicalTrialAccess {

  private static final String PROJECT_MANAGER_ROLE = ContributorRoleMapping.MANAGER.nvaRoleName();
  private static final Set<Grant> WRITERS =
      Set.of(PROJECT_MANAGER, CLINICAL_TRIAL_ADMIN, BACKEND_CLIENT);
  private static final Set<Grant> READERS =
      Set.of(PROJECT_MANAGER, CLINICAL_TRIAL_ADMIN, APPLICATION_ADMIN, BACKEND_CLIENT);

  private ClinicalTrialAccess() {}

  public static Actor writer(NvaProject project, Actor actor) throws ForbiddenException {
    return caller(project, actor, WRITERS);
  }

  public static void verifyReader(NvaProject project, Actor actor) throws ForbiddenException {
    caller(project, actor, READERS);
  }

  private static Actor caller(NvaProject project, Actor actor, Set<Grant> allowed)
      throws ForbiddenException {
    var caller = asProjectManager(project, actor);
    if (allowed.stream().noneMatch(caller.grants()::contains)) {
      throw new ForbiddenException();
    }
    return caller;
  }

  private static Actor asProjectManager(NvaProject project, Actor actor) {
    return actor instanceof User user && isProjectManager(project, user)
        ? user.withGrant(PROJECT_MANAGER)
        : actor;
  }

  private static boolean isProjectManager(NvaProject project, User user) {
    return Objects.nonNull(user.personIdentifier())
        && projectManagers(project).contains(user.personIdentifier());
  }

  private static Set<PersonIdentifier> projectManagers(NvaProject project) {
    return contributors(project).stream()
        .filter(Objects::nonNull)
        .filter(ClinicalTrialAccess::hasProjectManagerRole)
        .map(NvaContributor::identity)
        .filter(Objects::nonNull)
        .map(Person::getId)
        .map(ClinicalTrialAccess::personIdentifierOf)
        .flatMap(Optional::stream)
        .collect(toSet());
  }

  private static Optional<PersonIdentifier> personIdentifierOf(URI personId) {
    return attempt(() -> PersonIdentifier.fromUri(personId)).toOptional();
  }

  private static List<NvaContributor> contributors(NvaProject project) {
    return Optional.ofNullable(project.getContributors()).orElseGet(List::of);
  }

  private static boolean hasProjectManagerRole(NvaContributor contributor) {
    return roles(contributor).stream().anyMatch(role -> PROJECT_MANAGER_ROLE.equals(role.type()));
  }

  private static List<Role> roles(NvaContributor contributor) {
    return Optional.ofNullable(contributor.roles()).orElseGet(List::of);
  }
}
