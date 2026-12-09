package no.unit.nva.cristin.persistence.dao;

import static no.unit.nva.cristin.persistence.dao.TableAttributes.PARTITION_KEY;
import static no.unit.nva.cristin.persistence.dao.TableAttributes.SORT_KEY;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.time.Instant;
import java.util.Set;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.identifiers.ApprovalIdentifier;
import no.unit.nva.identifiers.ProjectIdentifier;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@JsonTypeName("ProjectApprovals")
public record ProjectApprovalsDao(
    @JsonProperty(PARTITION_KEY) String partitionKey,
    @JsonProperty(SORT_KEY) String sortKey,
    Set<ApprovalIdentifier> approvals,
    Long version,
    Instant modifiedDate)
    implements VersionedDao<ProjectApprovals> {

  public static final String PROJECT_APPROVALS_SORT_KEY = "APPROVALS";

  public static ProjectApprovalsDao from(
      ProjectApprovals projectApprovals, long version, Instant modifiedDate) {
    return new ProjectApprovalsDao(
        Dao.projectKeyOf(projectApprovals.projectIdentifier().value()),
        PROJECT_APPROVALS_SORT_KEY,
        projectApprovals.approvals(),
        version,
        modifiedDate);
  }

  public static Key keyOf(ProjectIdentifier projectIdentifier) {
    return Key.builder()
        .partitionValue(Dao.projectKeyOf(projectIdentifier.value()))
        .sortValue(PROJECT_APPROVALS_SORT_KEY)
        .build();
  }

  @Override
  public ProjectApprovals toEntity() {
    return new ProjectApprovals(
        ProjectIdentifier.fromValue(Dao.projectIdentifierOf(partitionKey)), approvals, version);
  }
}
