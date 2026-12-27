# Releasing Cathode

A release is a version tag on `main`. GitHub Actions runs every check, builds the two APKs signed with the release key
and publishes them as a GitHub release; Cathode finds it and offers to install it.

## Cut a release

1. `main` is green on CI. CI builds the minified release but does not run it.
2. Try that build on a device: what R8 breaks at run time shows only there. With the engine built
   ([docs/technical.md](docs/technical.md#building)), the release key at hand (below) and the new version:

   ```powershell
   .\gradlew :app:assembleRelease "-Pcathode.version=1.0.0"
   ```

   Without the quotes PowerShell splits the option at the dot. Install it with its compile profile, or it stutters until
   Android compiles it, when the TV is next idle. In Git Bash, with the TV's address:

   ```sh
   source scripts/lib.sh
   install_apk <address>:5555 app/build/outputs/apk/release/app-armeabi-v7a-release.apk
   ```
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

5. The **Release** workflow publishes `cathode-arm64-v8a.apk`, `cathode-armeabi-v7a.apk` and `cathode-mapping.txt.gz`,
   which gives crash reports their lines back (below). Look at the release's page and its notes. It refuses a tag that is
   not on `main`, not annotated, without a `- ` line, already released, or lower than the last release.

The names never change, so `https://github.com/AndrianLeah/cathode/releases/latest/download/cathode-arm64-v8a.apk` is
always the newest.

Versions are plain `vX.Y.Z` with minor and patch below 100. The version code is `X*10000 + Y*100 + Z`, so every release
must be higher than the last. Drafts and pre-releases are never offered.

An update that Cathode installs takes its compile profile along on Android 9 to 11. From Android 12 on it does not, and
the TV compiles it when next idle, as after installing the APK by hand.

## Read a crash report

What makes the APK small also changes the numbers of the lines, so a report's own lines say little. Each release has
its mapping, the file that turns them back. Get it once:

```sh
mkdir -p build/mappings
gh release download v1.0.0 --repo AndrianLeah/cathode --pattern cathode-mapping.txt.gz --output build/mappings/1.0.0.txt.gz
```

Then give the report, as the issue or the message has it, to the script, which looks for its version's mapping there:

```sh
scripts/read-report.sh report.txt
```

It also gives the engine's classes their own names back, where the app wrote "theservice" instead of the video service.

Without a file it reads what you paste, up to Ctrl+D. `--mapping <file>` takes another mapping, such as a build of your
own has in `app/build/outputs/mapping/release/mapping.txt`; it fits only the build it was made with.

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
