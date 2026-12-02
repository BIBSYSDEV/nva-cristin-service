package no.unit.nva.cristin.persistence.model;

import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.testutils.RandomDataGenerator.randomString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApprovalIdentifierTest {

  private static final String HOST = "api.nva.unit.no";
  private static final String APPROVAL_URI_FORMAT = "https://" + HOST + "/approval/%s";

  @Test
  void shouldReadIdentifierFromApprovalUri() {
    var value = UUID.randomUUID();

    var identifier = ApprovalIdentifier.fromUri(approvalUri(value));

    assertThat(identifier.value(), is(value));
  }

  @Test
  void shouldRenderIdentifierBackToApprovalUri() {
    var uri = approvalUri(UUID.randomUUID());

    assertThat(ApprovalIdentifier.fromUri(uri).toId(HOST), is(uri));
  }

  @Test
  void shouldThrowWhenUriIsNotUnderApprovalPath() {
    var uri = URI.create("https://" + HOST + "/cristin/approval/" + UUID.randomUUID());

    assertThrows(IllegalArgumentException.class, () -> ApprovalIdentifier.fromUri(uri));
  }

  @Test
  void shouldThrowWhenApprovalUriDoesNotEndInUuid() {
    var uri = URI.create("https://" + HOST + "/approval/" + randomString());

    assertThrows(IllegalArgumentException.class, () -> ApprovalIdentifier.fromUri(uri));
  }

  @Test
  void shouldSerializeAsBareUuid() throws Exception {
    var value = UUID.randomUUID();

    var json = dtoObjectMapper.writeValueAsString(new ApprovalIdentifier(value));

    assertThat(json, is("\"" + value + "\""));
  }

  @Test
  void shouldDeserializeFromBareUuid() throws Exception {
    var value = UUID.randomUUID();

    var identifier = dtoObjectMapper.readValue("\"" + value + "\"", ApprovalIdentifier.class);

    assertThat(identifier.value(), is(value));
  }

  private static URI approvalUri(UUID value) {
    return URI.create(String.format(APPROVAL_URI_FORMAT, value));
  }
}
