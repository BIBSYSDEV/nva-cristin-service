package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import no.unit.nva.identifiers.ProjectIdentifier;

public record ClinicalTrial(
    ProjectIdentifier projectIdentifier, Reportable reportable, Long version) implements Entity {

  @JsonIgnore
  public boolean isReportable() {
    return reportable == Reportable.YES;
  }
}
