# Releasing Cathode

A release is a version tag on `main`. GitHub Actions runs every check, builds the two APKs signed with the release key
and publishes them as a GitHub release; Cathode finds it and offers to install it.

## Cut a release

1. `main` is green on CI. CI builds the minified release but does not run it.
2. Try that build on a device: what R8 breaks at run time shows only there. With the release key at hand (below) and the
   new version:

   ```powershell
   scripts/build-engine.sh   # if engine/repo is not there
   .\gradlew :app:assembleRelease "-Pcathode.version=1.0.0"
   adb install -r app/build/outputs/apk/release/app-arm64-v8a-release.apk
   ```

   Without the quotes PowerShell splits the option at the dot.
3. Write what is new in a file, say `notes.txt`, as lines that start with `- `. The update question shows the first six.

   ```
   - A phone casts to the TV
   - Cathode updates itself
   ```

4. Tag a commit of `main` with that message and push the tag:

   ```powershell
   git tag -a v1.0.0 -F notes.txt
   git push origin v1.0.0
   ```

5. The **Release** workflow publishes `cathode-arm64-v8a.apk` and `cathode-armeabi-v7a.apk`. Look at the release's page
   and its notes. It refuses a tag that is not on `main`, not annotated, without a `- ` line, or already released.

The names never change, so `https://github.com/AndrianLeah/cathode/releases/latest/download/cathode-arm64-v8a.apk` is
always the newest.

Versions are plain `vX.Y.Z` with minor and patch below 100. The version code is `X*10000 + Y*100 + Z`, so every release
must be higher than the last. Drafts and pre-releases are never offered.

## The release key

Every release is signed with the same key, or Android refuses to install it over the one before. It is a PKCS12 file,
alias `cathode`, whose key shares the store's password. It lives outside this repository.

**Losing the file or its password ends the updates:** every later release would have to be installed after uninstalling
Cathode, which signs everybody out and forgets what was set. Keep the password in a password manager and a second copy
of the file apart from the first, on another disk.

Make it once, in PowerShell, with a JDK's `keytool`, which asks for the password itself:

```powershell
keytool -genkeypair -keystore "$HOME\keys\cathode.p12" -storetype PKCS12 -alias cathode -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Cathode"
```

(Make the folder first: `New-Item -ItemType Directory -Force "$HOME\keys"`.)

Then give it to GitHub as two Actions secrets. The second command asks for the password itself:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\keys\cathode.p12")) | gh secret set RELEASE_KEYSTORE_BASE64 --repo AndrianLeah/cathode
gh secret set RELEASE_STORE_PASSWORD --repo AndrianLeah/cathode
```

## Signing on your computer

A release build takes the key from the environment (`CATHODE_KEYSTORE`, `CATHODE_STORE_PASSWORD`) or from a
`signing.properties` at the repository's root with the same two names, the path written with `/`. Git ignores it.
Without either, the build is signed with the debug key and says that it is not for publishing; such a build cannot be
updated by a release, nor the other way round.
