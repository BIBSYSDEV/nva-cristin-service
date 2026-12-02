package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record ClinicalTrial(String projectIdentifier, Reportable reportable, Long version)
    implements Entity {

  @JsonIgnore
  public boolean isReportable() {
    return reportable == Reportable.YES;
  }
}
