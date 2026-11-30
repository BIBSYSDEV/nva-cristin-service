package no.unit.nva.cristin.persistence.model;

import java.util.Objects;
import java.util.Set;
import no.unit.nva.cristin.model.ApprovalIdentifier;

public record ProjectApprovals(
    String projectIdentifier, Set<ApprovalIdentifier> approvals, Long version) implements Entity {

  public ProjectApprovals {
    approvals = Objects.isNull(approvals) ? Set.of() : Set.copyOf(approvals);
  }
}
