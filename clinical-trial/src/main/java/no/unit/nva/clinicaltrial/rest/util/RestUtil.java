package no.unit.nva.clinicaltrial.rest.util;

import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.model.Constants.HTTPS;
import static no.unit.nva.cristin.model.Constants.PROJECT_PATH_NVA;
import static no.unit.nva.utils.UriUtils.getNvaApiId;

import java.net.URI;
import no.unit.nva.identifiers.ProjectIdentifier;
import nva.commons.core.Environment;
import nva.commons.core.paths.UriWrapper;

public final class RestUtil {

  private static final String CLINICAL_TRIAL_PATH = "clinical-trial";
  private static final String PERIOD_PATH = "period";
  private static final String CLINICAL_TRIAL_BASE_PATH_KEY = "CLINICAL_TRIAL_BASE_PATH";

  private static final String CLINICAL_TRIAL_BASE_PATH =
      new Environment().readEnvOpt(CLINICAL_TRIAL_BASE_PATH_KEY).orElse(CLINICAL_TRIAL_PATH);

  private RestUtil() {}

  public static URI periodsId() {
    return clinicalTrialApiUri().addChild(PERIOD_PATH).getUri();
  }

  public static URI periodId(String periodIdentifier) {
    return clinicalTrialApiUri().addChild(PERIOD_PATH).addChild(periodIdentifier).getUri();
  }

  private static UriWrapper clinicalTrialApiUri() {
    return new UriWrapper(HTTPS, DOMAIN_NAME).addChild(CLINICAL_TRIAL_BASE_PATH);
  }

  public static URI projectId(ProjectIdentifier projectIdentifier) {
    return getNvaApiId(projectIdentifier.value(), PROJECT_PATH_NVA);
  }

  public static URI clinicalTrialId(ProjectIdentifier projectIdentifier) {
    return UriWrapper.fromUri(projectId(projectIdentifier)).addChild(CLINICAL_TRIAL_PATH).getUri();
  }

  public static URI submissionId(ProjectIdentifier projectIdentifier, String periodIdentifier) {
    return UriWrapper.fromUri(clinicalTrialId(projectIdentifier))
        .addChild(periodIdentifier)
        .getUri();
  }
}
