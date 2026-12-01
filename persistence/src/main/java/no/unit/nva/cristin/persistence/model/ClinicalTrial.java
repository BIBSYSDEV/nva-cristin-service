package no.unit.nva.cristin.persistence.model;

public record ClinicalTrial(String projectIdentifier, Reportable reportable, Long version)
    implements Entity {}
