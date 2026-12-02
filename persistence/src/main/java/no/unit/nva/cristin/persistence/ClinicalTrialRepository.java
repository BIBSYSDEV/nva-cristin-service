package no.unit.nva.cristin.persistence;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import no.unit.nva.cristin.persistence.dao.ClinicalTrialDao;
import no.unit.nva.cristin.persistence.dao.Dao;
import no.unit.nva.cristin.persistence.dao.PeriodDao;
import no.unit.nva.cristin.persistence.dao.ProjectApprovalsDao;
import no.unit.nva.cristin.persistence.dao.SubmissionDao;
import no.unit.nva.cristin.persistence.exceptions.ConditionFailedException;
import no.unit.nva.cristin.persistence.exceptions.ItemNotFoundException;
import no.unit.nva.cristin.persistence.model.ClinicalTrial;
import no.unit.nva.cristin.persistence.model.ClinicalTrialWithSubmissions;
import no.unit.nva.cristin.persistence.model.Entity;
import no.unit.nva.cristin.persistence.model.Period;
import no.unit.nva.cristin.persistence.model.ProjectApprovals;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.Version;
import no.unit.nva.cristin.persistence.model.actor.Actor;
import nva.commons.core.Environment;
import nva.commons.core.JacocoGenerated;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

public class ClinicalTrialRepository {

  private static final String TABLE_NAME = "TABLE_NAME";

  private final transient VersionedTable table;

  public ClinicalTrialRepository(VersionedTable table) {
    this.table = table;
  }

  @JacocoGenerated
  public static ClinicalTrialRepository defaultRepository() {
    return new ClinicalTrialRepository(
        new VersionedTable(
            DynamoDbEnhancedClient.builder().dynamoDbClient(DynamoDbClient.create()).build(),
            new Environment().readEnv(TABLE_NAME)));
  }

  public void save(Actor actor, Entity entity, Entity... alsoWritten)
      throws ConditionFailedException, ItemNotFoundException {
    table.save(
        actor, Stream.concat(Stream.of(entity), Arrays.stream(alsoWritten)).toArray(Entity[]::new));
  }

  public Optional<ProjectApprovals> findProjectApprovals(String projectIdentifier) {
    return table.item(ProjectApprovalsDao.keyOf(projectIdentifier), ProjectApprovalsDao.class);
  }

  public Optional<ClinicalTrial> findClinicalTrial(String projectIdentifier) {
    return table.item(ClinicalTrialDao.keyOf(projectIdentifier), ClinicalTrialDao.class);
  }

  public Optional<ClinicalTrialWithSubmissions> findClinicalTrialWithSubmissions(
      String projectIdentifier) {
    var rows = table.partition(Dao.projectPartition(projectIdentifier));
    return rows.stream()
        .filter(ClinicalTrialDao.class::isInstance)
        .map(ClinicalTrialDao.class::cast)
        .findFirst()
        .map(ClinicalTrialDao::toEntity)
        .map(clinicalTrial -> new ClinicalTrialWithSubmissions(clinicalTrial, submissionsOf(rows)));
  }

  private static List<Submission> submissionsOf(List<Dao> daos) {
    return daos.stream()
        .filter(SubmissionDao.class::isInstance)
        .map(SubmissionDao.class::cast)
        .map(SubmissionDao::toEntity)
        .toList();
  }

  public List<Version<ClinicalTrial>> findClinicalTrialVersions(String projectIdentifier) {
    return table.versionsOf(ClinicalTrialDao.keyOf(projectIdentifier), ClinicalTrial.class);
  }

  /** Assumed there is only single open period at a time. */
  public Optional<Period> findCurrentPeriod() {
    return table.partition(PeriodDao.partition()).stream()
        .filter(PeriodDao.class::isInstance)
        .map(PeriodDao.class::cast)
        .map(PeriodDao::toEntity)
        .filter(Period::isOpen)
        .findFirst();
  }

  public Optional<Period> findPeriod(String periodIdentifier) {
    return table.item(PeriodDao.keyOf(periodIdentifier), PeriodDao.class);
  }

  public List<Version<Period>> findPeriodVersions(String periodIdentifier) {
    return table.versionsOf(PeriodDao.keyOf(periodIdentifier), Period.class);
  }

  public Optional<Submission> findSubmission(String projectIdentifier, String periodIdentifier) {
    return table.item(
        SubmissionDao.keyOf(projectIdentifier, periodIdentifier), SubmissionDao.class);
  }

  public List<Version<Submission>> findSubmissionVersions(
      String projectIdentifier, String periodIdentifier) {
    return table.versionsOf(
        SubmissionDao.keyOf(projectIdentifier, periodIdentifier), Submission.class);
  }
}
