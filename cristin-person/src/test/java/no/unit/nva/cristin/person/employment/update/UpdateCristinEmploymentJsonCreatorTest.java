package no.unit.nva.cristin.person.employment.update;

import static no.unit.nva.cristin.model.Constants.OBJECT_MAPPER;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.Test;

class UpdateCristinEmploymentJsonCreatorTest {

  private static final String END_DATE = "endDate";
  private static final String CRISTIN_END_DATE = "end_date";
  private static final String SOME_END_DATE = "2030-01-01T00:00:00Z";
  private static final String SOME_END_DATE_WITH_MILLIS = "2030-01-01T00:00:00.000Z";

  @Test
  void shouldSendNullEndDateToUpstreamWhenEndDateIsNull() {
    var input = OBJECT_MAPPER.createObjectNode();
    input.putNull(END_DATE);

    var output = new UpdateCristinEmploymentJsonCreator(input).create().getOutput();

    assertThat(output.has(CRISTIN_END_DATE), equalTo(true));
    assertThat(output.get(CRISTIN_END_DATE).isNull(), equalTo(true));
  }

  @Test
  void shouldSendEndDateToUpstreamWhenEndDateIsPresent() {
    var input = OBJECT_MAPPER.createObjectNode();
    input.put(END_DATE, SOME_END_DATE);

    var output = new UpdateCristinEmploymentJsonCreator(input).create().getOutput();

    assertThat(output.get(CRISTIN_END_DATE).asText(), equalTo(SOME_END_DATE_WITH_MILLIS));
  }

  @Test
  void shouldNotSendEndDateToUpstreamWhenEndDateIsAbsent() {
    var input = OBJECT_MAPPER.createObjectNode();

    var output = new UpdateCristinEmploymentJsonCreator(input).create().getOutput();

    assertThat(output.has(CRISTIN_END_DATE), equalTo(false));
  }
}
