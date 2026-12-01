package no.unit.nva.cristin.projects.model.nva;

import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import no.unit.nva.cristin.model.ApprovalIdentifier;
import no.unit.nva.cristin.model.JsonPropertyNames;

@JsonTypeInfo(use = Id.NAME, property = JsonPropertyNames.TYPE)
@JsonTypeName(LinkedApproval.APPROVAL_TYPE)
public record LinkedApproval(URI id) {

  public static final String APPROVAL_TYPE = "Approval";

  public static LinkedApproval from(ApprovalIdentifier approval) {
    return new LinkedApproval(approval.toId(DOMAIN_NAME));
  }
}
