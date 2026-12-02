package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import no.unit.nva.cristin.persistence.dao.TableAttributes;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = TableAttributes.TYPE_ATTRIBUTE)
@JsonSubTypes({@Type(User.class), @Type(Client.class), @Type(System.class)})
public interface Actor {}
