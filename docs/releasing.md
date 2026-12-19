# Creating a release

Pushes and pull requests run tests and build a debug APK. Creating a GitHub
Release is manual: open **Actions → Android Build → Run workflow**, select
`master`, and leave the version name blank to automatically increment the
latest release's patch number. You can override it with a semantic version,
such as `2.0.1`. Android's version code is set automatically from the GitHub
Actions run number.

## Configure release signing

An APK can update an installed copy only when it has the same application ID
and signing key. If a copy has already been distributed with another key, use
that original private keystore. A new key cannot replace it, and the signing
key cannot be recovered from an APK. In particular, debug APKs from previous
GitHub Actions runs were signed with the runner's temporary debug key.

If you are starting a new signing identity, generate its keystore on a trusted
computer. `keytool` will prompt for the passwords; keep them private:

```sh
keytool -genkeypair -v \
  -keystore dopplerplane-release.jks \
  -alias dopplerplane \
  -keyalg RSA -keysize 2048 -validity 10000
```

Back up `dopplerplane-release.jks` in a secure, encrypted offline location.
Never commit it to the repository. Convert it to one line of Base64 for the
GitHub secret:

```sh
base64 < dopplerplane-release.jks | tr -d '\n'
```

In the repository, open **Settings → Secrets and variables → Actions** and add
these repository secrets:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 output from the command above |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | `dopplerplane` (or the alias you chose) |
| `ANDROID_KEY_PASSWORD` | Password for that key |

After configuration, manually run **Android Build** from the `master` branch.
The workflow signs the release APK with these secrets and attaches it to a
GitHub Release. Keep the keystore and its passwords backed up for every future
release.
