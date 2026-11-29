# Ilzam in-app updater — migration safety gate

## Protected public release

- Public release: `v1.0.0`
- Public APK: `Ilzam-v1.0.0.apk`
- Protected source ref: `v1.0.0`
- Isolated development branch: `future-in-app-updater`

Updater work must stay on `future-in-app-updater` until explicitly reviewed.
Do not edit, delete, replace, retag, or upload assets to the existing `v1.0.0` release.
Do not merge updater work into `main` as part of development or preflight testing.

## Critical signing compatibility finding

Android only accepts an in-place APK update when the new APK is signed with the same signing certificate as the installed APK (or a valid supported signing-key rotation lineage).

The public v1.0.0 workflow builds `assembleDebug` on a fresh GitHub-hosted runner and does not configure or persist a signing keystore. The default Android debug keystore is generated locally on that runner. A later workflow run receives a different runner and therefore a different debug keystore.

The APK contains the public signing certificate, not the private key. The private signing key cannot be reconstructed from the APK. Unless the original runner's debug keystore was separately saved, a compatible update signature cannot be produced.

**Therefore, do not ship an in-app APK installer/update button for existing v1.0.0 users yet.** It would download an APK that Android is likely to reject with a signature mismatch.

## Safe preflight workflow

`.github/workflows/ilzam-updater-preflight.yml` only runs on this isolated branch (or manual dispatch), runs tests/build, and stores a short-lived Actions artifact. It has read-only repository permissions and does not create tags or GitHub Releases.

This is a build/test lane, not the public release lane.

## Required decision before implementing the updater

1. Search the original build environment/backups for the exact debug keystore used by the v1.0.0 build, commonly `~/.android/debug.keystore`, and its password/alias details.
2. If found, verify its certificate fingerprint against the certificate inside the published APK. Do not publish or commit the keystore; store it as encrypted GitHub Actions secrets only after verification.
3. If it cannot be found, there is no safe way to silently/in-place update the already-installed v1.0.0 app with the same application ID. Plan a one-time migration path (export/backup user data, install a newly signed baseline, restore data) and clearly communicate the one-time reinstall/data migration requirement.
4. Once a stable signing key is established, increment `versionCode` for every release, implement GitHub Releases metadata checking and user-confirmed APK installation, and test an actual upgrade from the exact prior signed APK on a device.

## Non-negotiable release checks

- Same `applicationId`: `com.ilzam.study`
- New `versionCode` greater than the installed version.
- Same signing certificate (or valid Android signing lineage).
- Verify backup/restore and app data retention across an in-place update.
- Never publish a candidate from the preflight workflow.
