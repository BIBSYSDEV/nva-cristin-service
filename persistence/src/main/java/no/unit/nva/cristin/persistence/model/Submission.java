package no.unit.nva.cristin.persistence.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
import java.util.Objects;
import no.unit.nva.identifiers.ProjectIdentifier;

public record Submission(
    ProjectIdentifier projectIdentifier,
    String periodIdentifier,
    List<Inclusion> inclusions,
    SubmissionStatus status,
    Long version)
    implements Entity {

  public Submission {
    inclusions = Objects.isNull(inclusions) ? List.of() : List.copyOf(inclusions);
  }

  public Submission submit() {
    return new Submission(
        projectIdentifier, periodIdentifier, inclusions, SubmissionStatus.SUBMITTED, version);
  }

  public Submission withdraw() {
    return new Submission(
        projectIdentifier, periodIdentifier, inclusions, SubmissionStatus.WITHDRAWN, version);
  }

  @JsonIgnore
  public boolean isSubmitted() {
    return status == SubmissionStatus.SUBMITTED;
  }
}
