package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({@Type(User.class), @Type(System.class)})
public interface Actor {

  @JsonIgnore
  String name();

  @JsonIgnore
  ActorType kind();
}
