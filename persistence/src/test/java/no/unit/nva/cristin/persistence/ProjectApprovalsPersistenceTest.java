package no.unit.nva.cristin.persistence;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomApprovalIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import java.util.List;
import java.util.Map;
import java.util.Set;
import no.unit.nva.cristin.model.ApprovalIdentifier;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;

class ProjectApprovalsPersistenceTest {

  private static final String TABLE_NAME = "clinical-trial";

  private DynamoDbClient client;
  private ClinicalTrialRepository repository;

  @BeforeEach
  void setUp() {
    client = LocalDynamoDbTable.create(TABLE_NAME);
    repository = LocalDynamoDbTable.repositoryOf(client, TABLE_NAME);
  }

  @Test
  void shouldFindPersistedProjectApprovals() throws Exception {
    var projectApprovals = projectApprovals(randomApprovalIdentifier());

    repository.save(randomUser(), projectApprovals);

    var persisted = repository.findProjectApprovals(projectApprovals.projectIdentifier());
    assertThat(persisted.orElseThrow().approvals(), is(projectApprovals.approvals()));
  }

  @Test
  void shouldPersistProjectApprovalsWithExpectedAttributeNames() throws Exception {
    var projectApprovals = projectApprovals(randomApprovalIdentifier());

    repository.save(randomUser(), projectApprovals);

    assertThat(
        persistedItem(projectApprovals).keySet(),
        is(Set.of("PK", "SK", "type", "approvals", "version", "modifiedDate")));
  }

  @Test
  void shouldPersistEmptyApprovalsWhenNoneAreLinked() throws Exception {
    var projectApprovals = new ProjectApprovals(randomProjectIdentifier(), null, null);

    repository.save(randomUser(), projectApprovals);

    var persisted = repository.findProjectApprovals(projectApprovals.projectIdentifier());
    assertThat(persisted.orElseThrow().approvals(), is(empty()));
  }

  @Test
  void shouldPersistApprovalAsBareUuidString() throws Exception {
    var approval = randomApprovalIdentifier();
    var projectApprovals = projectApprovals(approval);

    repository.save(randomUser(), projectApprovals);

    var stored = persistedItem(projectApprovals).get("approvals").l();
    assertThat(stored.getFirst().s(), is(approval.value().toString()));
  }

  private ProjectApprovals projectApprovals(ApprovalIdentifier approval) {
    return new ProjectApprovals(randomProjectIdentifier(), List.of(approval), null);
  }

  private Map<String, AttributeValue> persistedItem(ProjectApprovals projectApprovals) {
    return client
        .getItem(
            GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(
                    Map.of(
                        "PK",
                        AttributeValue.fromS("PROJECT#" + projectApprovals.projectIdentifier()),
                        "SK",
                        AttributeValue.fromS("APPROVALS")))
                .build())
        .item();
  }
}
