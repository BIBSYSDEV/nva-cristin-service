package no.unit.nva.cristin.persistence.model;

import java.util.List;
import java.util.Objects;
import no.unit.nva.cristin.model.ApprovalIdentifier;

public record ProjectApprovals(
    String projectIdentifier, List<ApprovalIdentifier> approvals, Long version) implements Entity {

  public ProjectApprovals {
    approvals = Objects.isNull(approvals) ? List.of() : List.copyOf(approvals);
  }
}
