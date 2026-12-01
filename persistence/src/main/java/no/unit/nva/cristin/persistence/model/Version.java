package no.unit.nva.cristin.persistence.model;

import java.time.Instant;
import no.unit.nva.cristin.persistence.model.actor.Actor;

public record Version<T>(T entity, Actor actor, Action action, Instant modifiedDate) {}
