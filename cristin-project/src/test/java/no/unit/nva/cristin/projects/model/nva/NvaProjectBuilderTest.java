package no.unit.nva.cristin.projects.model.nva;

import static no.unit.nva.cristin.model.Constants.OBJECT_MAPPER;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;
import static no.unit.nva.cristin.projects.RandomProjectDataGenerator.randomNamesMap;
import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.DRUGSTUDY;
import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.OTHERCLIN;
import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.OTHERSTUDY;
import static no.unit.nva.cristin.projects.model.nva.NvaProject.PROJECT_CONTEXT;
import static no.unit.nva.model.ApprovalStatus.APPLIED;
import static no.unit.nva.model.ApprovalStatus.APPROVED;
import static no.unit.nva.testutils.RandomDataGenerator.randomElement;
import static no.unit.nva.testutils.RandomDataGenerator.randomInstant;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static no.unit.nva.testutils.RandomDataGenerator.randomUri;
import static nva.commons.core.attempt.Try.attempt;
import static nva.commons.core.ioutils.IoUtils.stringFromResources;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import no.unit.nva.cristin.projects.model.cristin.CristinFundingSource;
import no.unit.nva.cristin.projects.model.cristin.CristinProject;
import no.unit.nva.model.ApprovalStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

public class NvaProjectBuilderTest {

  private static final String API_RESPONSE_ONE_NVA_PROJECT_JSON =
      "nvaApiGetResponseOneNvaProject.json";
  private static final String cristinGetProject =
      stringFromResources(Path.of("cristinGetProjectResponse.json"));
  public static final String URI_ENCODED_FUNDING_SOURCE_URI =
      "https://api.dev.nva.aws.unit.no/cristin/funding-sources/EC%2FFP7";
  public static final String FUNDING_SOURCE_CODE = "EC/FP7";
  private static final Instant WITHIN_REPORTING_PERIOD = Instant.parse("2026-03-01T00:00:00Z");
  private static final Instant LATER_WITHIN_REPORTING_PERIOD =
      Instant.parse("2026-11-30T00:00:00Z");
  private static final Instant BEFORE_REPORTING_PERIOD = Instant.parse("2024-01-01T00:00:00Z");
  private static final Instant ENDED_BEFORE_REPORTING_PERIOD =
      Instant.parse("2025-06-30T00:00:00Z");
  private static final Instant STARTS_AFTER_REPORTING_PERIOD =
      Instant.parse("2027-02-01T00:00:00Z");
  private static final Instant AFTER_REPORTING_PERIOD = Instant.parse("2028-01-01T00:00:00Z");

  @Test
  void shouldReturnNvaProjectWhenCallingNvaProjectBuilderMethodWithValidCristinProject()
      throws Exception {
    var expected = stringFromResources(Path.of(API_RESPONSE_ONE_NVA_PROJECT_JSON));
    var cristinProject =
        attempt(() -> OBJECT_MAPPER.readValue(cristinGetProject, CristinProject.class)).get();
    var nvaProject = new NvaProjectBuilder().apply(cristinProject);
    nvaProject.setContext(PROJECT_LOOKUP_CONTEXT_URL);
    var actual = attempt(() -> OBJECT_MAPPER.writeValueAsString(nvaProject)).get();

    assertEquals(OBJECT_MAPPER.readTree(expected), OBJECT_MAPPER.readTree(actual));
  }

  @Test
  void shouldMapAllSupportedFieldsFoundInCristinJsonToCorrectNvaJson() throws Exception {
    var cristinProject =
        attempt(() -> OBJECT_MAPPER.readValue(cristinGetProject, CristinProject.class)).get();
    var nvaProject = new NvaProjectBuilder().apply(cristinProject);
    nvaProject.setContext(PROJECT_CONTEXT);
    var expected = stringFromResources(Path.of(API_RESPONSE_ONE_NVA_PROJECT_JSON));
    var actual = OBJECT_MAPPER.valueToTree(nvaProject);

    assertThat(actual, equalTo(OBJECT_MAPPER.readTree(expected)));
  }

  @Test
  void shouldSerializeAndDeserializeNvaProjectIntoSameObject() {
    var nvaJson = stringFromResources(Path.of(API_RESPONSE_ONE_NVA_PROJECT_JSON));
    var nvaProject = attempt(() -> OBJECT_MAPPER.readValue(nvaJson, NvaProject.class)).get();
    var serialized = attempt(() -> OBJECT_MAPPER.writeValueAsString(nvaProject)).orElseThrow();
    var deserialized = attempt(() -> OBJECT_MAPPER.readValue(serialized, NvaProject.class)).get();

    assertThat(deserialized, equalTo(nvaProject));
  }

  @Test
  void shouldUrlEncodeFundingSourceWithEntities() {
    var cristinFunding = new CristinFundingSource();
    cristinFunding.setFundingSourceCode(FUNDING_SOURCE_CODE);
    var cristinProject = new CristinProject();
    addRequiredFields(cristinProject);
    cristinProject.setProjectFundingSources(List.of(cristinFunding));
    var nvaProject = new NvaProjectBuilder().apply(cristinProject);

    var actual = nvaProject.getFunding().get(0).getSource().toString();

    assertThat(actual, equalTo(URI_ENCODED_FUNDING_SOURCE_URI));
  }

  @Test
  void shouldBeClinicalTrialEligibleWhenProjectIsDrugStudyHavingApprovedApproval() {
    var nvaProject = projectWith(DRUGSTUDY, approvalsWithStatus(APPROVED));

    assertThat(nvaProject.isClinicalTrialEligible(), is(true));
  }

  @Test
  void shouldBeClinicalTrialEligibleWhenProjectIsOtherClinicalStudyHavingApprovedApproval() {
    var nvaProject = projectWith(OTHERCLIN, approvalsWithStatus(APPROVED));

    assertThat(nvaProject.isClinicalTrialEligible(), is(true));
  }

  @Test
  void shouldBeClinicalTrialEligibleWhenProjectHasLinkedApprovalButNoApprovedApproval() {
    var nvaProject = projectWith(DRUGSTUDY, approvalsWithStatus(APPLIED));
    nvaProject.setLinkedApprovals(List.of(new LinkedApproval(randomUri())));

    assertThat(nvaProject.isClinicalTrialEligible(), is(true));
  }

  @ParameterizedTest
  @EnumSource(mode = EXCLUDE, names = "ACTIVE")
  void shouldNotBeClinicalTrialEligibleWhenProjectIsNotActive(ProjectStatus status) {
    var nvaProject = projectWith(DRUGSTUDY, approvalsWithStatus(APPROVED), status);

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenHealthProjectTypeIsNotClinical() {
    var nvaProject = projectWith(OTHERSTUDY, approvalsWithStatus(APPROVED));

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenNoApprovalHasStatusApproved() {
    var nvaProject = projectWith(DRUGSTUDY, approvalsWithStatus(APPLIED));

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldBeClinicalTrialEligibleWhenProjectRunsThroughTheWholeReportingPeriod() {
    var nvaProject = projectRunning(BEFORE_REPORTING_PERIOD, AFTER_REPORTING_PERIOD);

    assertThat(nvaProject.isClinicalTrialEligible(), is(true));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenProjectEndedBeforeReportingPeriod() {
    var nvaProject = projectRunning(BEFORE_REPORTING_PERIOD, ENDED_BEFORE_REPORTING_PERIOD);

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenProjectStartsAfterReportingPeriod() {
    var nvaProject = projectRunning(STARTS_AFTER_REPORTING_PERIOD, AFTER_REPORTING_PERIOD);

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenProjectHasNoEndDate() {
    var nvaProject = projectRunning(WITHIN_REPORTING_PERIOD, null);

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenProjectHasNoApprovals() {
    var nvaProject =
        new NvaProject.Builder().withHealthProjectData(healthProjectDataOfType(DRUGSTUDY)).build();

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  @Test
  void shouldNotBeClinicalTrialEligibleWhenProjectHasNoHealthProjectData() {
    var nvaProject = new NvaProject.Builder().withApprovals(approvalsWithStatus(APPROVED)).build();

    assertThat(nvaProject.isClinicalTrialEligible(), is(false));
  }

  private NvaProject projectWith(HealthProjectType healthProjectType, List<Approval> approvals) {
    return projectWith(healthProjectType, approvals, ProjectStatus.ACTIVE);
  }

  private NvaProject projectWith(
      HealthProjectType healthProjectType, List<Approval> approvals, ProjectStatus status) {
    return new NvaProject.Builder()
        .withHealthProjectData(healthProjectDataOfType(healthProjectType))
        .withApprovals(approvals)
        .withStatus(status)
        .withStartDate(WITHIN_REPORTING_PERIOD)
        .withEndDate(LATER_WITHIN_REPORTING_PERIOD)
        .build();
  }

  private NvaProject projectRunning(Instant startDate, Instant endDate) {
    return new NvaProject.Builder()
        .withHealthProjectData(healthProjectDataOfType(DRUGSTUDY))
        .withApprovals(approvalsWithStatus(APPROVED))
        .withStatus(ProjectStatus.ACTIVE)
        .withStartDate(startDate)
        .withEndDate(endDate)
        .build();
  }

  private HealthProjectData healthProjectDataOfType(HealthProjectType healthProjectType) {
    return new HealthProjectData(
        healthProjectType, randomNamesMap(), randomElement(ClinicalTrialPhase.values()));
  }

  private List<Approval> approvalsWithStatus(ApprovalStatus approvalStatus) {
    return List.of(
        new Approval(
            randomInstant(),
            randomElement(ApprovalAuthority.values()),
            approvalStatus,
            randomElement(ApplicationCode.values()),
            randomString(),
            randomNamesMap()));
  }

  private void addRequiredFields(CristinProject cristinProject) {
    cristinProject.setStatus(ProjectStatus.ACTIVE.getCristinStatus());
  }
}
