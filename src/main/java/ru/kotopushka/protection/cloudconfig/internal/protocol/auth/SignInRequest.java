package ru.kotopushka.protection.cloudconfig.internal.protocol.auth;

/** Does not include the code in diagnostic output. */
public record SignInRequest(String code, String hardwareId, boolean remember) {
    @Override public String toString() { return "SignInRequest[code=[redacted], hardwareId=[redacted], remember=" + remember + "]"; }
}
