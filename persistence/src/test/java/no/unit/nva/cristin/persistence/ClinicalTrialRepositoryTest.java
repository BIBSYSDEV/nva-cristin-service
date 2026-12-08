package no.unit.nva.cristin.persistence;

import static no.unit.nva.cristin.persistence.LocalDynamoDbTable.TABLE_NAME;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.client;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrial;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.clinicalTrialAdmin;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomClient;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodYear;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomUser;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.Action;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.Reportable;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;
import no.unit.nva.cristin.persistence.model.actor.ClientType;
import no.unit.nva.identifiers.ProjectIdentifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

class ClinicalTrialRepositoryTest {

  private static final String FIRST_PERIOD_ID = randomPeriodYear();
  private static final String SECOND_PERIOD_ID =
      Year.parse(FIRST_PERIOD_ID).plusYears(1).toString();

  private DynamoDbClient client;
  private ClinicalTrialRepository repository;

  @BeforeEach
  void setUp() {
    client = LocalDynamoDbTable.create();
    repository = LocalDynamoDbTable.init(client);
  }

  @Test
  void shouldSaveClinicalTrialWithFirstVersion() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomUser(), clinicalTrial);

    assertThat(persisted(clinicalTrial).version(), is(1L));
  }

  @Test
  void shouldReturnOptionalEmptyWhenProjectHasNoClinicalTrial() {
    assertThat(repository.findClinicalTrial(randomProjectIdentifier()), is(Optional.empty()));
  }

  @Test
  void shouldPersistClinicalTrialWithExpectedAttributeNames() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomUser(), clinicalTrial);

    assertThat(
        persistedItem(clinicalTrial.projectIdentifier()).keySet(),
        is(Set.of("PK", "SK", "type", "reportable", "version", "modifiedDate")));
  }

  @Test
  void shouldRaiseVersionWhenClinicalTrialIsUpdated() throws Exception {
    var clinicalTrial = clinicalTrial(Reportable.YES, null);
    repository.save(randomUser(), clinicalTrial);

    repository.save(randomUser(), persisted(clinicalTrial));

    assertThat(persistedItem(clinicalTrial.projectIdentifier()).get("version").n(), is("2"));
  }

  @Test
  void shouldPersistChangedReportableWhenClinicalTrialIsUpdated() throws Exception {
    var clinicalTrial = clinicalTrial(Reportable.YES, null);
    repository.save(randomUser(), clinicalTrial);
    var persisted = persisted(clinicalTrial);

    repository.save(
        randomUser(),
        new ClinicalTrial(persisted.projectIdentifier(), Reportable.NO, persisted.version()));

    assertThat(persistedItem(clinicalTrial.projectIdentifier()).get("reportable").s(), is("No"));
  }

  @Test
  void shouldPersistPostponedReportableUnderItsStoredName() throws Exception {
    var clinicalTrial = clinicalTrial(Reportable.POSTPONED, null);

    repository.save(randomUser(), clinicalTrial);

    assertThat(
        persistedItem(clinicalTrial.projectIdentifier()).get("reportable").s(), is("Postponed"));
  }

  @Test
  void shouldPersistWithdrawnSubmissionStatusUnderItsStoredName() throws Exception {
    var project = randomProjectIdentifier();
    var period = randomPeriodIdentifier();

    repository.save(
        randomUser(), new Submission(project, period, List.of(), SubmissionStatus.WITHDRAWN, null));

    assertThat(persistedSubmissionItem(project, period).get("status").s(), is("Withdrawn"));
  }

  @Test
  void shouldFindAllPersistedPeriods() throws Exception {
    repository.save(randomUser(), new Period(FIRST_PERIOD_ID, null));
    repository.save(randomUser(), new Period(SECOND_PERIOD_ID, null));

    assertThat(
        repository.listPeriods().stream().map(Period::identifier).toList(),
        containsInAnyOrder(FIRST_PERIOD_ID, SECOND_PERIOD_ID));
  }

  @Test
  void shouldThrowConditionFailedExceptionWhenCreatingClinicalTrialForProjectThatAlreadyHasOne()
      throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);

    assertThrows(
        ConditionFailedException.class, () -> repository.save(randomUser(), clinicalTrial));
  }

  @Test
  void shouldThrowConditionFailedExceptionWhenUpdatingClinicalTrialWithOutdatedVersion()
      throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    var outdated = new ClinicalTrial(clinicalTrial.projectIdentifier(), Reportable.NO, 7L);

    assertThrows(ConditionFailedException.class, () -> repository.save(randomUser(), outdated));
  }

  @Test
  void shouldThrowItemNotFoundExceptionWhenUpdatingNonExistingClinicalTrial() {
    var clinicalTrial = clinicalTrial(Reportable.YES, 1L);

    assertThrows(ItemNotFoundException.class, () -> repository.save(randomUser(), clinicalTrial));
  }

  @Test
  void shouldFindClinicalTrialWithItsSubmissionsInOneRead() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    var project = clinicalTrial.projectIdentifier();
    repository.save(randomUser(), clinicalTrial);
    repository.save(randomUser(), submissionOf(project, randomPeriodIdentifier()));
    repository.save(randomUser(), submissionOf(project, randomPeriodIdentifier()));
    repository.save(
        randomUser(), submissionOf(randomProjectIdentifier(), randomPeriodIdentifier()));

    var reported = repository.findClinicalTrialWithSubmissions(project).orElseThrow();
    assertThat(reported.clinicalTrial().reportable(), is(clinicalTrial.reportable()));
    assertThat(reported.submissions(), hasSize(2));
  }

  @Test
  void shouldReturnEmptyListOfVersionsWhenProjectHasNoClinicalTrial() {
    assertThat(repository.findClinicalTrialVersions(randomProjectIdentifier()), is(List.of()));
  }

  @Test
  void shouldPersistVersionWithExpectedAttributeNames() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomUser(), clinicalTrial);

    var item = persistedVersion(clinicalTrial.projectIdentifier());
    assertThat(
        item.keySet(),
        is(Set.of("PK", "SK", "type", "entityType", "entity", "actor", "action", "modifiedDate")));
    assertThat(
        item.get("actor").m().keySet(),
        is(
            Set.of(
                "type",
                "username",
                "personIdentifier",
                "customerIdentifier",
                "organizationIdentifier",
                "grants")));
  }

  @Test
  void shouldReadClientActorBackFromStoredVersion() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    var client = randomClient();

    repository.save(client, clinicalTrial);

    var version =
        repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier()).getFirst();
    assertThat(version.actor(), is(client));
  }

  @Test
  void shouldStoreActorTypeAsTheActorTypeName() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomClient(), clinicalTrial);

    var item = persistedVersion(clinicalTrial.projectIdentifier());
    assertThat(item.get("actor").m().get("type").s(), is("Client"));
  }

  @Test
  void shouldPersistClientActorWithExpectedAttributeNames() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomClient(), clinicalTrial);

    var item = persistedVersion(clinicalTrial.projectIdentifier());
    assertThat(
        item.get("actor").m().keySet(),
        is(
            Set.of(
                "type",
                "clientIdentifier",
                "clientType",
                "customerIdentifier",
                "organizationIdentifier")));
  }

  @Test
  void shouldStoreClientTypeAsItsCamelCaseName() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(client(ClientType.THIRD_PARTY), clinicalTrial);

    var item = persistedVersion(clinicalTrial.projectIdentifier());
    assertThat(item.get("actor").m().get("clientType").s(), is("ThirdParty"));
  }

  @Test
  void shouldReturnVersionWithCallerAndEntityWhenClinicalTrialIsSaved() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    var user = clinicalTrialAdmin();

    repository.save(user, clinicalTrial);

    var version =
        repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier()).getFirst();
    assertThat(version.actor(), is(user));
    assertThat(version.entity().projectIdentifier(), is(clinicalTrial.projectIdentifier()));
  }

  @Test
  void shouldRecordCreateAsActionOfFirstVersionAndUpdateOfNext() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    repository.save(randomUser(), persisted(clinicalTrial));

    var versions = repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier());

    assertThat(versions.getFirst().action(), is(Action.UPDATE));
    assertThat(versions.getLast().action(), is(Action.CREATE));
  }

  @Test
  void shouldReturnVersionsNewestFirstWhenClinicalTrialIsSavedTwice() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    repository.save(randomUser(), persisted(clinicalTrial));

    var versions = repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier());

    assertThat(versions.getFirst().entity().version(), is(2L));
    assertThat(versions.getLast().entity().version(), is(1L));
  }

  private ClinicalTrial persisted(ClinicalTrial clinicalTrial) {
    return repository.findClinicalTrial(clinicalTrial.projectIdentifier()).orElseThrow();
  }

  private Map<String, AttributeValue> persistedSubmissionItem(
      ProjectIdentifier projectIdentifier, String periodIdentifier) {
    return client
        .getItem(
            GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(
                    Map.of(
                        "PK", string("PROJECT#" + projectIdentifier.value()),
                        "SK", string("SUBMISSION#" + periodIdentifier)))
                .build())
        .item();
  }

  private Map<String, AttributeValue> persistedItem(ProjectIdentifier projectIdentifier) {
    return client
        .getItem(
            GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(
                    Map.of(
                        "PK", string("PROJECT#" + projectIdentifier.value()),
                        "SK", string("CLINICAL_TRIAL")))
                .build())
        .item();
  }

  private Map<String, AttributeValue> persistedVersion(ProjectIdentifier projectIdentifier) {
    return versionRows(projectIdentifier).getFirst();
  }

  private List<Map<String, AttributeValue>> versionRows(ProjectIdentifier projectIdentifier) {
    return rowsOf("HISTORY#PROJECT#" + projectIdentifier.value() + "#CLINICAL_TRIAL");
  }

  private List<Map<String, AttributeValue>> rowsOf(String partitionKey) {
    return client
        .query(
            QueryRequest.builder()
                .tableName(TABLE_NAME)
                .keyConditionExpression("PK = :partitionKey")
                .expressionAttributeValues(Map.of(":partitionKey", string(partitionKey)))
                .build())
        .items();
  }

  @Test
  void shouldKeyVersionRowByVersionNumber() throws Exception {
    var clinicalTrial = clinicalTrial(null);

    repository.save(randomUser(), clinicalTrial);

    assertThat(
        persistedVersion(clinicalTrial.projectIdentifier()).get("SK").s(),
        is("0000000000000000001"));
  }

  @Test
  void shouldKeepVersionRowsOutOfEntityPartition() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);

    repository.save(randomUser(), persisted(clinicalTrial));

    assertThat(rowsOf("PROJECT#" + clinicalTrial.projectIdentifier().value()), hasSize(1));
    assertThat(versionRows(clinicalTrial.projectIdentifier()), hasSize(2));
  }

  @Test
  void shouldOrderVersionsByVersionNumber() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    repository.save(randomUser(), persisted(clinicalTrial));

    repository.save(randomUser(), persisted(clinicalTrial));

    var versions = repository.findClinicalTrialVersions(clinicalTrial.projectIdentifier());
    assertThat(
        versions.stream().map(version -> version.entity().version()).toList(),
        is(List.of(3L, 2L, 1L)));
  }

  @Test
  void shouldReportStoredVersionWhenUpdateFindsAnotherVersion() throws Exception {
    var clinicalTrial = clinicalTrial(null);
    repository.save(randomUser(), clinicalTrial);
    var outdated = new ClinicalTrial(clinicalTrial.projectIdentifier(), Reportable.NO, 7L);

    var failure =
        assertThrows(ConditionFailedException.class, () -> repository.save(randomUser(), outdated));

    assertThat(failure.storedVersion(), is(1L));
  }

  private Submission submissionOf(ProjectIdentifier projectIdentifier, String periodIdentifier) {
    return new Submission(
        projectIdentifier, periodIdentifier, List.of(), SubmissionStatus.SUBMITTED, null);
  }

  private AttributeValue string(String value) {
    return AttributeValue.builder().s(value).build();
  }
}
