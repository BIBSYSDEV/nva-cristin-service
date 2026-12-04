package no.unit.nva.clinicaltrial.rest.util;

import static no.unit.nva.cristin.model.Constants.PROJECT_PATH_NVA;
import static no.unit.nva.utils.UriUtils.getNvaApiId;
import static no.unit.nva.utils.UriUtils.getNvaApiUri;

import java.net.URI;
import nva.commons.core.paths.UriWrapper;

public final class RestUtil {

  private static final String CLINICAL_TRIAL_PATH = "clinical-trial";
  private static final String PERIOD_PATH = "period";

  private RestUtil() {}

  public static URI periodsId() {
    return getNvaApiUri(PERIOD_PATH);
  }

  public static URI periodId(String periodIdentifier) {
    return getNvaApiId(periodIdentifier, PERIOD_PATH);
  }

  public static URI projectId(String projectIdentifier) {
    return getNvaApiId(projectIdentifier, PROJECT_PATH_NVA);
  }

  public static URI clinicalTrialId(String projectIdentifier) {
    return UriWrapper.fromUri(projectId(projectIdentifier)).addChild(CLINICAL_TRIAL_PATH).getUri();
  }

  public static URI submissionId(String projectIdentifier, String periodIdentifier) {
    return UriWrapper.fromUri(clinicalTrialId(projectIdentifier))
        .addChild(periodIdentifier)
        .getUri();
  }
}
