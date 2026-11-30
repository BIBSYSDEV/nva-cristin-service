package no.unit.nva.cristin.projects.model.nva;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import no.unit.nva.cristin.model.JsonPropertyNames;

@JsonTypeInfo(use = Id.NAME, property = JsonPropertyNames.TYPE)
@JsonTypeName(LinkedApproval.APPROVAL_TYPE)
public record LinkedApproval(URI id) {

  public static final String APPROVAL_TYPE = "Approval";
}
