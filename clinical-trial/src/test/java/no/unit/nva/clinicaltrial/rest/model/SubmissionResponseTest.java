package no.unit.nva.clinicaltrial.rest.model;

import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;
import static no.unit.nva.cristin.model.Constants.HTTPS;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.organizationId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.projectId;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomInstitutionIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomPeriodIdentifier;
import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.randomProjectIdentifier;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import java.net.URI;
import java.util.List;
import no.unit.nva.cristin.persistence.model.Inclusion;
import no.unit.nva.cristin.persistence.model.Submission;
import no.unit.nva.cristin.persistence.model.SubmissionStatus;
import no.unit.nva.identifiers.OrganizationIdentifier;
import nva.commons.core.paths.UriWrapper;
import org.junit.jupiter.api.Test;

class SubmissionResponseTest {

  private static final String CLINICAL_TRIAL_PATH = "clinical-trial";
  private static final String PERIOD_PATH = "period";

  @Test
  void shouldLinkToItselfAndToItsProject() {
    var submission = submission(randomInstitutionIdentifier());

    var response = SubmissionResponse.from(submission);

    assertThat(response.id(), is(submissionId(submission)));
    assertThat(response.project(), is(projectId(submission.projectIdentifier())));
  }

  @Test
  void shouldCarryPeriodStatusAndProjectContext() {
    var submission = submission(randomInstitutionIdentifier());

    var response = SubmissionResponse.from(submission);

    assertThat(response.period(), is(periodUri(submission.periodIdentifier())));
    assertThat(response.context(), is(URI.create(PROJECT_LOOKUP_CONTEXT_URL)));
  }

  @Test
  void shouldCarryItsTypeName() {
    var response = SubmissionResponse.from(submission(randomInstitutionIdentifier()));

    assertThat(dtoObjectMapper.valueToTree(response).get("type").asText(), is("Submission"));
  }

  @Test
  void shouldSerialiseStatusAsCapitalisedValue() {
    var response = SubmissionResponse.from(submission(randomInstitutionIdentifier()));

    assertThat(dtoObjectMapper.valueToTree(response).get("status").asText(), is("Submitted"));
  }

  @Test
  void shouldReportEachInclusionWithTheInstitutionUri() {
    var institution = randomInstitutionIdentifier();

    var response = SubmissionResponse.from(submission(institution));

    assertThat(response.inclusions().getFirst().organization(), is(organizationId(institution)));
    assertThat(response.inclusions().getFirst().count(), is(9));
  }

  private Submission submission(OrganizationIdentifier institution) {
    return new Submission(
        randomProjectIdentifier(),
        randomPeriodIdentifier(),
        List.of(new Inclusion(institution, 9)),
        SubmissionStatus.SUBMITTED,
        1L);
  }

  private URI periodUri(String periodIdentifier) {
    return new UriWrapper(HTTPS, DOMAIN_NAME)
        .addChild(CLINICAL_TRIAL_PATH)
        .addChild(PERIOD_PATH)
        .addChild(periodIdentifier)
        .getUri();
  }

  private URI submissionId(Submission submission) {
    return UriWrapper.fromUri(projectId(submission.projectIdentifier()))
        .addChild(CLINICAL_TRIAL_PATH)
        .addChild(submission.periodIdentifier())
        .getUri();
  }
}
