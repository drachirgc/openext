# Validation and device checklist

Run automated tests and static checks:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Tests use fictitious contacts only. They cover CSV/vCard edge cases, duplicate conflicts, zero prefixes, valid empty updates, offline restoration, favorites, multiple directories, conditional requests, Wi-Fi restrictions, deletion during a request, partial Contacts failures and managed-record ownership. Compose checks and screenshots cover Spanish and English, light and dark themes.

## Physical Android device (required before production)

1. Import `examples/team.csv`, review the preview and activate the directory.
2. Grant the redirection role and make a real call to a destination you control. Do not call example numbers.
3. Test an unknown extension and a regular full number; they must remain unchanged.
4. Remove Internet connectivity while keeping SIM voice service; a cached extension must still resolve.
5. Switch active directories with overlapping short codes and verify destinations stay isolated.
6. Export to Contacts, repeat the export, update a name/number, remove one entry and remove the export. Personal contacts must remain intact.
7. Deny/revoke Contacts permission and retry management actions. No personal data should be modified.
8. Test a valid empty online file, an invalid file, HTTP failure and a conditional 304. Only the valid empty file clears rules.
9. Verify Wi-Fi-only and automatic refresh under battery restrictions. Timings are approximate.
10. Restart the app/device and test cached rules. Force-stop is different: Android prevents scheduled work until reopening.
11. Switch between system, Spanish and English, then verify all dialogs, errors and date labels.

No physical carrier-call validation is implied by a successful JVM/Robolectric test. The maintainer should record tested device models, Android versions, dialers and carriers before a release.
