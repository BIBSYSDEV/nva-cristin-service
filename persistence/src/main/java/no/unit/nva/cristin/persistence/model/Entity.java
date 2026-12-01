package no.unit.nva.cristin.persistence.model;

public sealed interface Entity permits ClinicalTrial, Period, ProjectApprovals, Submission {

  Long version();
}
