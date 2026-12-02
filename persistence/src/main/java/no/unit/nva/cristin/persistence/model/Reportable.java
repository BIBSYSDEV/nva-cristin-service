package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Reportable {
  YES("Yes"),
  NO("No"),
  POSTPONED("Postponed");

  private final String value;

  Reportable(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }
}
