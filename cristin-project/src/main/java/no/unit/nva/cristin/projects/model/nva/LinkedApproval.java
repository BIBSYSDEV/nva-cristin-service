package no.unit.nva.cristin.projects.model.nva;

import static com.fasterxml.jackson.annotation.JsonTypeInfo.Id.NAME;
import static no.unit.nva.cristin.model.Constants.DOMAIN_NAME;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import java.util.List;
import java.util.Set;
import no.unit.nva.cristin.model.JsonPropertyNames;
import no.unit.nva.cristin.persistence.model.ApprovalIdentifier;

@JsonTypeInfo(use = NAME, property = JsonPropertyNames.TYPE)
@JsonTypeName(LinkedApproval.APPROVAL_TYPE)
public record LinkedApproval(URI id) {

  public static final String APPROVAL_TYPE = "Approval";

  public static List<LinkedApproval> from(Set<ApprovalIdentifier> approvals) {
    return approvals.stream()
        .map(approval -> new LinkedApproval(approval.toId(DOMAIN_NAME)))
        .toList();
  }
}
