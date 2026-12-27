# Validation checklist

## Automated
- Domain parsing discards paths, queries, credentials, local/IP addresses and non-web schemes.
- Website samples count only repeated domains inside the bounded interval; missing/switch gaps remain unknown.
- App sessions clip to the chosen date range and never overlap; screen-off and keyguard events stop coverage.

Run `gradle testDebugUnitTest assembleDebug` with the Android SDK available. With only a Java 17+ JDK, the domain parsing, sampling and usage reducer can be smoke-tested independently:

```sh
mkdir -p /tmp/screentime-tests
javac -d /tmp/screentime-tests app/src/main/java/com/screentime/app/{DomainParser,WebsiteSampler,ActivityTotals,ChromeCoverage}.java tests/Smoke.java
java -cp /tmp/screentime-tests Smoke
```

## Device tests (required before trusting duration totals)
- Start without permission: no app totals shown, and no website collection.
- Grant usage access, use two apps for timed intervals, and compare with actual foreground durations.
- Lock/unlock, switch quickly, rotate, use split-screen; verify no overlap and explicitly observe coverage gaps.
- Enable Chrome tracking, browse two domains, switch tabs, hide the address bar, type a search, and close Chrome. Check that only domains are stored and unknown spans are not attributed.
- Pause tracking from Settings, then confirm no new website samples are persisted.
- Restart the application and check that website data and category settings survive.
- Verify date filters around local midnight and daylight-saving time.
- Configure Firebase, sign in, sync, and confirm rules prevent access by a different UID. Check repeated sync and offline failure behavior.

## Version 0.2.0 checks
- Confirm installed app names and icons match the phone, including apps absent from any predefined list.
- Open Chrome from Activity; confirm website list and search, and compare observed website time with Chrome time.
- Test unavailable app usage, zero observed websites, and mismatched source durations without double-counting.
- Confirm the fixed header remains visible after navigation, category changes, and scrolling.
