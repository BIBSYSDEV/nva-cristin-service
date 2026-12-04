package no.unit.nva.clinicaltrial.rest.model;

import static no.unit.nva.clinicaltrial.rest.util.RestUtil.periodId;
import static no.unit.nva.clinicaltrial.rest.util.RestUtil.periodsId;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import java.util.List;
import no.unit.nva.cristin.persistence.model.Period;

@JsonTypeInfo(use = Id.NAME, property = "type")
@JsonTypeName("PeriodList")
public record ListPeriodsResponse(
    @JsonProperty("@context") URI context, URI id, List<PeriodResponse> periods) {

  public static ListPeriodsResponse from(List<Period> periods) {
    return new ListPeriodsResponse(
        URI.create(PROJECT_LOOKUP_CONTEXT_URL), periodsId(), responsesOf(periods));
  }

  private static List<PeriodResponse> responsesOf(List<Period> periods) {
    return periods.stream().map(ListPeriodsResponse::responseOf).toList();
  }

  private static PeriodResponse responseOf(Period period) {
    return new PeriodResponse(periodId(period.identifier()), period.identifier());
  }
}
