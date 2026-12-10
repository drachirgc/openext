# Validation · 1.0.0

10 December 2026.

- Debug APK built successfully with JDK 21, Gradle 9.3.1, AGP 9.1.1 and SDK 36.1.
- 30 automated tests passed; none failed or skipped.
- Android lint completed without errors (non-blocking warnings remain).
- Spanish and English resource keys match. Both language variants and light/dark UI were rendered and inspected.
- Fictitious data only; no private service integrations, account data, provider secrets or signing keys in the public source package.
- Real carrier calls and Android Contacts must still be verified on physical target devices. See TESTING.md.
- No repository publication or GitHub CI execution is implied by these local checks.
