package no.unit.nva.clinicaltrial.service;

import java.util.List;
import java.util.Set;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.model.Organization;

public record ClinicalTrialWithSubmissionsAndOrganizations(
    ClinicalTrial clinicalTrial, List<Submission> submissions, Set<Organization> organizations) {}
