package no.unit.nva.clinicaltrial.rest.model;

import java.util.List;

public record SubmissionRequest(List<InclusionRequest> inclusions) {}
