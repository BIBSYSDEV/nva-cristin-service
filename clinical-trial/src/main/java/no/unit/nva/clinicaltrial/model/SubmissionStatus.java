package no.unit.nva.clinicaltrial.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SubmissionStatus {
  SUBMITTED("Submitted"),
  REPORTED("Reported");

  private final String value;

  SubmissionStatus(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }
}
