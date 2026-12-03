package no.unit.nva.cristin.persistence.model;

import static nva.commons.core.attempt.Try.attempt;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.net.URI;
import java.util.Objects;
import java.util.UUID;
import no.unit.nva.identifiers.UriIdentifier;
import nva.commons.core.paths.UnixPath;
import nva.commons.core.paths.UriWrapper;

public record ApprovalIdentifier(@JsonValue UUID value) {

  private static final UnixPath APPROVAL_PATH = UnixPath.of("approval");
  private static final String INVALID_APPROVAL_IDENTIFIER_EXCEPTION =
      "Provided uri is not an approval identifier: ";
  private static final String INVALID_APPROVAL_IDENTIFIER_VALUE_EXCEPTION =
      "Approval identifier must be a canonical uuid!";
  private static final String MISSING_APPROVAL_IDENTIFIER_EXCEPTION =
      "Approval identifier cannot be null!";

  public ApprovalIdentifier {
    if (Objects.isNull(value)) {
      throw new IllegalArgumentException(MISSING_APPROVAL_IDENTIFIER_EXCEPTION);
    }
  }

  @JsonCreator
  public static ApprovalIdentifier fromValue(String value) {
    return new ApprovalIdentifier(canonicalUuid(value));
  }

  public static ApprovalIdentifier fromUri(URI uri) {
    return UriIdentifier.identifierFrom(uri, APPROVAL_PATH)
        .map(ApprovalIdentifier::fromValue)
        .orElseThrow(
            () -> new IllegalArgumentException(INVALID_APPROVAL_IDENTIFIER_EXCEPTION + uri));
  }

  public URI toId(String host) {
    return UriWrapper.fromHost(host).addChild(APPROVAL_PATH).addChild(value.toString()).getUri();
  }

  private static UUID canonicalUuid(String value) {
    return attempt(() -> UUID.fromString(value))
        .toOptional()
        .filter(uuid -> uuid.toString().equals(value))
        .orElseThrow(
            () -> new IllegalArgumentException(INVALID_APPROVAL_IDENTIFIER_VALUE_EXCEPTION));
  }
}
