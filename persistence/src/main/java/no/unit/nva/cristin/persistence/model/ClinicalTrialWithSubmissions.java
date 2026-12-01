package no.unit.nva.cristin.persistence.model;

import java.util.List;

public record ClinicalTrialWithSubmissions(
    ClinicalTrial clinicalTrial, List<Submission> submissions) {}
