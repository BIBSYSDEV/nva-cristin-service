package no.unit.nva.clinicaltrial.rest.model;

import java.net.URI;

public record InclusionRequest(URI organization, Integer count) {}
