# Ark-Link production setup

| Google Play field | Value |
| --- | --- |
| App name | Ark-Link |
| Application ID | `com.arkam.companion` |
| Version | 1.0.3 |
| Version code | 4 |
| Release name | 4 (1.0.3) |
| Track | Production |
| Default language | English (United States) |
| Format | Android phone app, Android 7 or later, target API 36 |
| Suggested category and price | Tools, free |
| Publisher | Ark-am LLC |
| Support | contact@ark-am.com |
| Website | https://ark-am.com/projects/pebble-apps |
| Privacy policy | https://ark-am.com/ark-companion/privacy.html |

## Set up the app

1. Select the Ark-am developer account. Use the existing entry for `com.arkam.companion` if present. Otherwise create **Ark-Link** as an app. Confirm pricing and countries with the publisher before saving.
2. Enter the [store listing](store-listing.md), including its icon, feature graphic and seven phone screenshots in order.
3. Complete App content using the notes below. Confirm the target audience and answer the content rating questionnaire for the actual app. Verify the final answers in Play Console.
4. Create a **Production** release. Use Play App Signing with a Google-generated signing key for a new app. Keep the current signing setup for an existing app. Upload [Ark-Link-1.0.3-production.aab](../release-output/Ark-Link-1.0.3-production.aab) and paste the [English release notes](release-notes-en-US.txt) including the language tags. If this exact bundle has already been uploaded, select it from the artifact library. Never replace a different build under the same version code.
5. Check review warnings and availability in Publishing overview. The publisher makes the final submission. If Production is unavailable, report the account requirement. Do not create a test release.

## App content

- **Access.** No login, payment or subscription. Setup is available without a watch. For device actions, use the [app access text](app-access.txt) and [reviewer steps](reviewer-instructions.txt). Make the matching watch packages available to reviewers before submission if they cannot obtain them from the Pebble Store.
- **Data safety.** Read the [data flows](data-safety.md). Ark-Link exchanges data with a paired watch through the Pebble app. Confirm the transport and handoffs before attesting to encryption or sharing. There is no Ark-Link account or developer backend.
- **Permissions.** Use the [Contacts explanation](contacts-declaration.txt) if requested. Ark-Link uses optional phone and watch permissions, with separate controls per watch app. It requests no SMS, microphone or Android call log permission. If Play asks for a demonstration, provide the requested feature operating on a real paired device.
- **Other declarations.** The app has no ads, analytics, purchases or subscriptions. It provides phone controls for Pebble watches. It has no government, medical, financial or news service.

## Coordinate release

The matching watch packages are Phone Dialer 1.2.0, Phone Sound Mode 1.1.0 and Phone Voice Commands 1.2.0. Older watch builds address different Android apps. Use the separate Pebble kit for those updates. Switch the public website to the Play badge after both stores are live.

The AAB includes the deobfuscation map. The public upload certificate and privacy-page copy in this kit are for reference. Keep the private upload key and its password backed up separately.

[Google Play release guide](https://support.google.com/googleplay/android-developer/answer/9859348) · [App content](https://support.google.com/googleplay/android-developer/answer/9859455) · [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151) · [Contacts policy](https://support.google.com/googleplay/android-developer/answer/16935362)
