package no.unit.nva.cristin.projects.model.nva;

import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.DRUGSTUDY;
import static no.unit.nva.cristin.projects.model.nva.HealthProjectType.OTHERCLIN;
import static no.unit.nva.cristin.projects.model.nva.ProjectStatus.ACTIVE;
import static no.unit.nva.model.ApprovalStatus.APPROVED;

import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import nva.commons.core.Environment;

public final class ClinicalTrialEligibility {

  private static final Set<HealthProjectType> CLINICAL_HEALTH_PROJECT_TYPES =
      Set.of(DRUGSTUDY, OTHERCLIN);

  private static final String CURRENT_PERIOD_KEY = "CURRENT_PERIOD";
  private static final Year CURRENT_PERIOD =
      Year.parse(new Environment().readEnv(CURRENT_PERIOD_KEY));

  private static final Instant PERIOD_OPENS = startOf(CURRENT_PERIOD);
  private static final Instant PERIOD_CLOSES = startOf(CURRENT_PERIOD.plusYears(1));

  private final NvaProject project;

  public ClinicalTrialEligibility(NvaProject project) {
    this.project = project;
  }

  public boolean isEligible() {
    return isActive()
        && runsDuringReportingPeriod()
        && isClinicalHealthProject()
        && (hasApprovedApproval() || hasLinkedApproval());
  }

  private boolean isActive() {
    return ACTIVE == project.getStatus();
  }

  private boolean runsDuringReportingPeriod() {
    return Objects.nonNull(project.getStartDate())
        && Objects.nonNull(project.getEndDate())
        && project.getStartDate().isBefore(PERIOD_CLOSES)
        && !project.getEndDate().isBefore(PERIOD_OPENS);
  }

  private static Instant startOf(Year year) {
    return year.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
  }

  private boolean hasLinkedApproval() {
    return Optional.ofNullable(project.getLinkedApprovals())
        .filter(linkedApprovals -> !linkedApprovals.isEmpty())
        .isPresent();
  }

  private boolean isClinicalHealthProject() {
    return Optional.ofNullable(project.getHealthProjectData())
        .map(HealthProjectData::getType)
        .filter(CLINICAL_HEALTH_PROJECT_TYPES::contains)
        .isPresent();
  }

  private boolean hasApprovedApproval() {
    return project.getApprovals().stream().anyMatch(approval -> APPROVED == approval.getStatus());
  }
}
