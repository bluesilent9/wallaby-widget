# Android build (Codex Reserve 0.1.26)

Use Java 17 and Android SDK 36. Run
`./gradlew testDebugUnitTest assembleRelease assembleDebugAndroidTest`.
The instrumentation APK is not the release APK.

The package ID is `local.codexpace.widget`; the released build is version
code 27. The 0.1.24 APK delivered on 11 December 2026 is a **fresh install**
relative to 0.1.23, which used a now-unavailable debug signer. Do not uninstall
or reset the app for subsequent updates when using the 0.1.24 signing identity.

For subsequent releases, use the saved owner-only Codex Reserve release key
on Dave Laptop, outside this checkout. Use the signing environment variables
in `app/build.gradle.kts` or Android SDK `zipalign` followed by `apksigner`.
Never put the keystore or any passphrase in Git, an artifact, chat or logs.
Before delivery, run `apksigner verify --print-certs` and compare the package
ID, increased version code and signer with the delivered 0.1.24 APK.

Current release certificate SHA-256:
`ad2b4b3a6ea53f93e077d3ac74ce9ead55975a203a8164ea29b1fc9db3a76710`

Historical 0.1.23 certificate (not the new release key):
`8c2e536f03c6f93fc3b8df4715162f9a1f7cfecedc4a0bfa270059ecc556cf5f`
