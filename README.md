# vars-annotation

![MBARI logo](docs/assets/images/mbari-logo.png)

[![Ask DeepWiki](https://img.shields.io/badge/Ask-DeepWiki-blue)](https://deepwiki.com/mbari-org/vars-annotation)
[![GitHub Release](https://img.shields.io/github/v/release/mbari-org/vars-annotation)](https://github.com/mbari-org/vars-annotation/releases/latest)
[![DOI](https://zenodo.org/badge/90881605.svg)](https://zenodo.org/badge/latestdoi/90881605)

MBARI's Video Annotation and Reference System's user interface for creating and editing video annotations. For more information, visit <https://docs.mbari.org/vars-annotation/>

![VARS Annotation](docs/assets/images/vars-annotation.png)

## Developers

VARS Uses libraries in [mbari-org/maven](https://github.com/mbari-org/maven). You can follow the instructions there to allow gradle to fetch the needed libraries or incuded you github user hame and access token in the example below.

```bash
.\gradlew clean jpackage --info -P"gpr.user"=my_github_username -P"gpr.key"=my_github_token
```

### Running tests

```bash
# Unit tests
./gradlew test

# A single test class
./gradlew test --tests "*AESTest"
```

The HTML report is written to `vars-annotation/build/reports/tests/test/index.html`.

#### JavaFX tests

Tests that open windows are skipped unless the `FXTESTS` environment variable is `true`. Run them from a desktop session, since windows will appear briefly on your screen:

```bash
# All unit tests, including the JavaFX ones
FXTESTS=true ./gradlew test

# A single JavaFX test class
FXTESTS=true ./gradlew test --tests "*UiZoomWindowTest"
```

In Windows PowerShell, set the variable first: `$env:FXTESTS = "true"; .\gradlew test`

To run without a display, e.g. over SSH, use JavaFX's headless platform:

```bash
FXTESTS=true JAVA_TOOL_OPTIONS="-Dglass.platform=Headless -Dprism.order=sw" ./gradlew test
```

- Some tests that aren't skipped also start JavaFX. Without a display, set `JAVA_TOOL_OPTIONS` as above even if you leave out `FXTESTS`.
- `JFXUtilitiesAttentionTest` doesn't fully pass on the headless platform. Run it on a real display.
- If many JavaFX tests fail with a `TimeoutException` or "Timed out waiting for the FX thread", JavaFX isn't responding, usually because there is no usable display or an earlier test shut it down. Try the headless platform or run the test class on its own.

A test that opens a window should be annotated with `@EnabledIfEnvironmentVariable(named = "FXTESTS", matches = "true")`. It also has to call `Platform.setImplicitExit(false)` after starting JavaFX, e.g. in `@BeforeAll`. Otherwise JavaFX can shut down when the test closes its last window. All tests share one JVM and JavaFX can't be started twice in it, so later JavaFX tests then fail with timeouts. It depends on timing, so it doesn't happen on every run.

#### Integration tests

These need running backend services, see [vars-quickstart-public](https://github.com/mbari-org/vars-quickstart-public). The tests don't use the login saved by the app. They read the service URLs and client secrets from [reference.conf](vars-annotation/src/integTest/resources/reference.conf), which defaults to `localhost` (except the machine learning service, an MBARI-internal server) and can be overridden with environment variables such as `ANNOTATION_SERVICE_URL`. Use test services, not production, because some tests write data.

```bash
./gradlew integrationTest
```

### Code signing for Macs

```bash
# You need a Developer ID Application cert from developer.apple.com. A fake id used below
export MAC_CODE_SIGNER="Developer ID Application: blah blah blah (ABC123456)"

cd vars-annotation

# The [BaseHttpClient.java](org.mbari.vars.services/src/main/java/org/mbari/vars/services/impl/BaseHttpClient.java)build will correctly sign everything if your MAC_CODE_SIGNER is correct
./gradlew clean jpackage --info

cd  org.mbari.vars.ui/build/jpackage

# macOS (15.x+) creates AppleDouble ._* sidecar files inside the bundle which break
# the code signature. Clean them up before packaging.
dot_clean "VARS Annotation.app"

# App must be packaged/zipped to be notarized
ditto -c -k --keepParent "VARS Annotation.app" "VARS Annotation.zip"

xcrun notarytool submit "VARS Annotation.zip" \
    --wait \
    --team-id ABC123456 \                      # Found in your Developer ID cert name
    --apple-id <your apple login> \            # Your email you log in to developer.apple.com with
    --password "<your app specific password>"  # You have to use an app password for your account from appleid.apple.com

# We staple to the original app, NOT the zip
xcrun stapler staple "VARS Annotation.app"

# Clean up any ._* sidecar files created by stapler before rezipping
dot_clean "VARS Annotation.app"

# Remove the old zip file
rm "VARS Annotation.zip"

# Rezip the app and use that zip to distribute it.
ditto -c -k --keepParent "VARS Annotation.app" "VARS Annotation.zip"
```
