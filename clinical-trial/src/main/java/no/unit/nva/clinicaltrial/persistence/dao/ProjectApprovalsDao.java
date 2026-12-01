package no.unit.nva.clinicaltrial.persistence.dao;

import static no.unit.nva.clinicaltrial.persistence.dao.TableAttributes.PARTITION_KEY;
import static no.unit.nva.clinicaltrial.persistence.dao.TableAttributes.SORT_KEY;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import no.unit.nva.clinicaltrial.model.ProjectApprovals;
import software.amazon.awssdk.enhanced.dynamodb.Key;

@JsonTypeName("ProjectApprovals")
public record ProjectApprovalsDao(
    @JsonProperty(PARTITION_KEY) String partitionKey,
    @JsonProperty(SORT_KEY) String sortKey,
    List<UUID> approvals,
    Long version,
    Instant modifiedDate)
    implements VersionedDao<ProjectApprovals> {

  public static final String PROJECT_APPROVALS_SORT_KEY = "APPROVALS";

  public static ProjectApprovalsDao from(
      ProjectApprovals projectApprovals, long version, Instant modifiedDate) {
    return new ProjectApprovalsDao(
        Dao.projectKeyOf(projectApprovals.projectIdentifier()),
        PROJECT_APPROVALS_SORT_KEY,
        projectApprovals.approvals(),
        version,
        modifiedDate);
  }

  public static Key keyOf(String projectIdentifier) {
    return Key.builder()
        .partitionValue(Dao.projectKeyOf(projectIdentifier))
        .sortValue(PROJECT_APPROVALS_SORT_KEY)
        .build();
  }

  @Override
  public ProjectApprovals toEntity() {
    return new ProjectApprovals(Dao.projectIdentifierOf(partitionKey), approvals, version);
  }
}
