package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ClientType {
  BACKEND("Backend"),
  THIRD_PARTY("ThirdParty");

  private final String value;

  ClientType(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }
}
