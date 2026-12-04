package no.unit.nva.cristin.person.validation;

import no.bekk.bekkopen.person.FodselsnummerValidator;
import nva.commons.core.Environment;

/**
 * Validates Norwegian national identity numbers. Synthetic numbers are only accepted when the
 * environment variable {@value #ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS} is set to {@code true}.
 *
 * <p>Note: the underlying library exposes this setting as a global (static) flag, so it is set on
 * construction and applies to the whole JVM.
 */
public class NationalIdentityNumberValidator {

  public static final String ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS =
      "ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS";

  public NationalIdentityNumberValidator(Environment environment) {
    FodselsnummerValidator.ALLOW_SYNTHETIC_NUMBERS = allowSyntheticNumbers(environment);
  }

  public boolean isValid(String nationalIdentityNumber) {
    return FodselsnummerValidator.isValid(nationalIdentityNumber);
  }

  private static boolean allowSyntheticNumbers(Environment environment) {
    return environment
        .readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS)
        .map(Boolean::parseBoolean)
        .orElse(false);
  }
}
