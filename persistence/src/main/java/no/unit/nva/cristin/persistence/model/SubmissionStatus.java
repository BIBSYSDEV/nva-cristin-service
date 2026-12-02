package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SubmissionStatus {
  SUBMITTED("Submitted"),
  REPORTED("Reported"),
  WITHDRAWN("Withdrawn");

  private final String value;

  SubmissionStatus(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }
}
