package no.unit.nva.cristin.persistence.model;

import java.util.Objects;
import java.util.Set;
import no.unit.nva.identifiers.ApprovalIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;

public record ProjectApprovals(
    ProjectIdentifier projectIdentifier, Set<ApprovalIdentifier> approvals, Long version)
    implements Entity {

  public ProjectApprovals {
    approvals = Objects.isNull(approvals) ? Set.of() : Set.copyOf(approvals);
  }
}
