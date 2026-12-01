package no.unit.nva.cristin.persistence.model;

import no.unit.nva.identifiers.OrganizationIdentifier;

public record Inclusion(OrganizationIdentifier organization, Integer count) {}
