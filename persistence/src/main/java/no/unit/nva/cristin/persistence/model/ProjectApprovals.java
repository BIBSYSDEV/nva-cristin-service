package no.unit.nva.cristin.persistence.model;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ProjectApprovals(String projectIdentifier, List<UUID> approvals, Long version)
    implements Entity {

  public ProjectApprovals {
    approvals = Objects.isNull(approvals) ? List.of() : List.copyOf(approvals);
  }
}
