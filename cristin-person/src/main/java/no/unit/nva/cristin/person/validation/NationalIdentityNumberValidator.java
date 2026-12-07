package no.unit.nva.cristin.person.validation;

import no.bekk.bekkopen.person.FodselsnummerValidator;
import nva.commons.core.Environment;

/**
 * Validates Norwegian national identity numbers. Synthetic numbers are only accepted when the
 * environment variable {@value #ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS} is set to {@code true}.
 *
 * <p>Note: the underlying library exposes this setting as a global (static) flag, so it is set
 * before each validation and applies to the whole JVM.
 */
public class NationalIdentityNumberValidator {

  public static final String ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS =
      "ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS";

  private final boolean allowSyntheticNumbers;

  public NationalIdentityNumberValidator(Environment environment) {
    this.allowSyntheticNumbers = readAllowSyntheticNumbers(environment);
  }

  public boolean isValid(String nationalIdentityNumber) {
    FodselsnummerValidator.ALLOW_SYNTHETIC_NUMBERS = allowSyntheticNumbers;
    return FodselsnummerValidator.isValid(nationalIdentityNumber);
  }

  private static boolean readAllowSyntheticNumbers(Environment environment) {
    return environment
        .readEnvOpt(ALLOW_SYNTHETIC_NATIONAL_IDENTITY_NUMBERS)
        .map(Boolean::parseBoolean)
        .orElse(false);
  }
}
