package no.unit.nva.cristin.persistence.model.actor;

import com.fasterxml.jackson.annotation.JsonTypeName;

@JsonTypeName("System")
public record System(String process) implements Actor {}
