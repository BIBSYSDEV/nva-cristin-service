package no.unit.nva.clinicaltrial.rest.model;

import static no.unit.nva.clinicaltrial.rest.util.RestUtil.periodId;
import static no.unit.nva.cristin.model.Constants.PROJECT_LOOKUP_CONTEXT_URL;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import no.unit.nva.cristin.persistence.model.Period;

@JsonTypeInfo(use = Id.NAME, property = "type")
@JsonTypeName("Period")
public record FetchPeriodResponse(
    @JsonProperty("@context") URI context, URI id, String identifier) {

  public static FetchPeriodResponse from(Period period) {
    return new FetchPeriodResponse(
        URI.create(PROJECT_LOOKUP_CONTEXT_URL), periodId(period.identifier()), period.identifier());
  }
}
