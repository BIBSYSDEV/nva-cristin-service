package no.unit.nva.cristin.person.validation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import no.bekk.bekkopen.person.FodselsnummerValidator;
import nva.commons.core.Environment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NationalIdentityNumberValidatorTest {

  private static final String ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS =
      "ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS";
  private static final String SYNTHETIC_NATIONAL_IDENTITY_NUMBER = "07917630059";

  private Environment environment;

  @BeforeEach
  void setUp() {
    environment = mock(Environment.class);
  }

  @AfterEach
  void tearDown() {
    FodselsnummerValidator.ALLOW_SYNTHETIC_NUMBERS = false;
  }

  @Test
  void shouldRejectSyntheticNumberWhenEnvironmentVariableIsMissing() {
    when(environment.readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS))
        .thenReturn(Optional.empty());

    var validator = new NationalIdentityNumberValidator(environment);

    assertFalse(validator.isValid(SYNTHETIC_NATIONAL_IDENTITY_NUMBER));
  }

  @Test
  void shouldRejectSyntheticNumberWhenEnvironmentVariableIsFalse() {
    when(environment.readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS))
        .thenReturn(Optional.of("false"));

    var validator = new NationalIdentityNumberValidator(environment);

    assertFalse(validator.isValid(SYNTHETIC_NATIONAL_IDENTITY_NUMBER));
  }

  @Test
  void shouldAcceptSyntheticNumberWhenEnvironmentVariableIsTrue() {
    when(environment.readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS))
        .thenReturn(Optional.of("true"));

    var validator = new NationalIdentityNumberValidator(environment);

    assertTrue(validator.isValid(SYNTHETIC_NATIONAL_IDENTITY_NUMBER));
  }

  @Test
  void shouldResetToRejectSyntheticNumbersWhenCreatedWithoutFlagAfterFlagWasEnabled() {
    when(environment.readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS))
        .thenReturn(Optional.of("true"));
    new NationalIdentityNumberValidator(environment);

    var otherEnvironment = mock(Environment.class);
    when(otherEnvironment.readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS))
        .thenReturn(Optional.empty());
    var validator = new NationalIdentityNumberValidator(otherEnvironment);

    assertFalse(validator.isValid(SYNTHETIC_NATIONAL_IDENTITY_NUMBER));
  }
}
