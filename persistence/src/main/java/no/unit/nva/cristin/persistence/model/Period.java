package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record Period(String identifier, Long version) implements Entity {

  // TODO: add status handling once period status is implemented
  @JsonIgnore
  public boolean isOpen() {
    return true;
  }
}
