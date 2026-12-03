package no.unit.nva.cristin.persistence;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrial;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomApprovalIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import java.util.Set;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.model.ApprovalIdentifier;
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

  @Test
  void shouldReplaceApprovalsWhenSavedWithStoredVersion() throws Exception {
    var projectApprovals = projectApprovals(randomApprovalIdentifier());
    repository.save(randomUser(), projectApprovals);
    var replacement = randomApprovalIdentifier();
    var stored =
        repository.findProjectApprovals(projectApprovals.projectIdentifier()).orElseThrow();

    repository.save(
        randomUser(),
        new ProjectApprovals(
            projectApprovals.projectIdentifier(), Set.of(replacement), stored.version()));

    var persisted =
        repository.findProjectApprovals(projectApprovals.projectIdentifier()).orElseThrow();
    assertThat(persisted.approvals(), is(Set.of(replacement)));
  }

  @Test
  void shouldThrowConditionFailedWhenSavedWithOutdatedVersion() throws Exception {
    var projectApprovals = projectApprovals(randomApprovalIdentifier());
    repository.save(randomUser(), projectApprovals);
    var outdated =
        new ProjectApprovals(
            projectApprovals.projectIdentifier(), Set.of(randomApprovalIdentifier()), 7L);

    assertThrows(ConditionFailedException.class, () -> repository.save(randomUser(), outdated));
  }

  @Test
  void shouldFindClinicalTrialWithSubmissionsWhenProjectAlsoHasApprovals() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    repository.save(
        randomUser(),
        new ProjectApprovals(
            clinicalTrial.projectIdentifier(), Set.of(randomApprovalIdentifier()), null));

    var found =
        repository
            .findClinicalTrialWithSubmissions(clinicalTrial.projectIdentifier())
            .orElseThrow();
    assertThat(found.clinicalTrial().projectIdentifier(), is(clinicalTrial.projectIdentifier()));
  }

  private ProjectApprovals projectApprovals(ApprovalIdentifier approval) {
    return new ProjectApprovals(randomProjectIdentifier(), Set.of(approval), null);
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
