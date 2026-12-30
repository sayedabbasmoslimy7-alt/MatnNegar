# Release candidate

This branch includes the Room migration and the feature-completion implementation.

Release gates:
- CI unit tests and APK assembly on this exact head commit.
- APK archive integrity verification.
- Fresh-install smoke test on an Android device.
- Upgrade/data-preservation test with a compatible signing key.
- Final release signing before public distribution.

The debug APK is for internal installation and testing only; it is not a Play Store release artifact.
