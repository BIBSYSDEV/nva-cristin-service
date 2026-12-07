package no.unit.nva.clinicaltrial.rest.model;

import static no.unit.nva.clinicaltrial.rest.util.RestUtil.periodId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.projectId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.submissionId;
import static no.unit.nva.cristin.model.Constants.ORGANIZATION_PATH;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;
import static no.unit.nva.utils.UriUtils.getNvaApiId;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import java.util.List;
import no.unit.nva.cristin.persistence.model.Inclusion;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;

@JsonTypeInfo(use = Id.NAME, property = "type")
@JsonTypeName("Submission")
public record SubmissionResponse(
    @JsonProperty("@context") URI context,
    URI id,
    URI project,
    URI period,
    SubmissionStatus status,
    List<InclusionResponse> inclusions) {

  public static SubmissionResponse from(Submission submission) {
    return new SubmissionResponse(
        URI.create(PROJECT_LOOKUP_CONTEXT_URL),
        submissionId(submission.projectIdentifier(), submission.periodIdentifier()),
        projectId(submission.projectIdentifier()),
        periodId(submission.periodIdentifier()),
        submission.status(),
        inclusionsOf(submission));
  }

  private static List<InclusionResponse> inclusionsOf(Submission submission) {
    return submission.inclusions().stream().map(SubmissionResponse::inclusionOf).toList();
  }

  private static InclusionResponse inclusionOf(Inclusion inclusion) {
    return new InclusionResponse(
        getNvaApiId(inclusion.organization().value(), ORGANIZATION_PATH), inclusion.count());
  }
}
