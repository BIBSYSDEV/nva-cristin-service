package no.unit.nva.clinicaltrial.rest.model;

import static no.unit.nva.clinicaltrial.rest.util.RestUtil.clinicalTrialId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.periodId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.projectId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.submissionId;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import java.util.List;
import no.unit.nva.clinicaltrial.service.ClinicalTrialWithSubmissionsAndOrganizations;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.cristin.persistence.model.Submission;

@JsonTypeInfo(use = Id.NAME, property = "type")
@JsonTypeName("ClinicalTrial")
public record ClinicalTrialResponse(
    @JsonProperty("@context") URI context,
    URI id,
    URI project,
    Reportable reportable,
    List<SubmissionSummary> submissions) {

  public static ClinicalTrialResponse from(ClinicalTrialWithSubmissionsAndOrganizations reported) {
    var clinicalTrial = reported.clinicalTrial();
    var projectIdentifier = clinicalTrial.projectIdentifier();
    return new ClinicalTrialResponse(
        URI.create(PROJECT_LOOKUP_CONTEXT_URL),
        clinicalTrialId(projectIdentifier),
        projectId(projectIdentifier),
        clinicalTrial.reportable(),
        summariesOf(reported.submissions()));
  }

  private static List<SubmissionSummary> summariesOf(List<Submission> submissions) {
    return submissions.stream().map(ClinicalTrialResponse::summaryOf).toList();
  }

  private static SubmissionSummary summaryOf(Submission submission) {
    return new SubmissionSummary(
        submissionId(submission.projectIdentifier(), submission.periodIdentifier()),
        periodId(submission.periodIdentifier()),
        submission.status());
  }
}
