package no.unit.nva.cristin.persistence.model.actor;

import static no.unit.nva.cristin.persistence.model.ClinicalTrialFixtures.client;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import java.util.Set;
import no.unit.nva.cristin.persistence.model.Grant;
import org.junit.jupiter.api.Test;

class ClientTest {

  @Test
  void shouldGrantBackendClientWhenClientIsInternalBackend() {
    assertThat(client(ClientType.BACKEND).grants(), is(Set.of(Grant.BACKEND_CLIENT)));
  }

  @Test
  void shouldGrantNothingWhenClientIsThirdParty() {
    assertThat(client(ClientType.THIRD_PARTY).grants(), is(empty()));
  }
}
