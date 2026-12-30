# Data safety review for Ark-Link 1.0.4 (version code 5)

Ark-Link has no internet permission or developer backend. It exchanges information with a paired watch through the Pebble phone app. Account for off-device transfers when completing the [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469), including replies processed only briefly in memory.

## Data used for app functionality

- Contacts and calls are optional. Contact names, numbers, favorites, photos, recent watch calls and call status can appear on the watch. Review Contacts, Names, Phone numbers and Photos. Phone Dialer stores up to 50 outgoing numbers and times privately on the phone for redial. Treat those entries as retained. Ark-Link does not read Android’s call history.
- Pebble provides transcripts. Ark-Link sends suggested corrections back to the watch. A suggestion can include a recipient and the full dictated message. A directions reply can include the requested destination. Review optional Messages, In-app search history and Other user-generated content for these transfers. Ark-Link does not record audio or keep a command history. Pending contact choices and any associated draft can remain in memory for up to five minutes.
- Watch replies can include contact choices, ringer mode, media controls, timers and the name of an app opened by the user. Review App interactions and Installed apps for the individual app names sent to the watch. Ark-Link matches launchable apps locally and does not transmit the full list.
- Review Device or other IDs for watch routing. Android manages device associations. On Android 12 or later, Phone Dialer and Phone Voice Commands offer two ways to link. Paired devices uses Nearby devices access to read paired names and addresses and propose a watch for confirmation. Find watch uses Android discovery without requesting that permission. Only Phone Dialer requests the Android watch profile for call controls.
- The System, Light or Dark preference stays on the phone. Theme changes and transitions need no extra access.

## Sharing, deletion and publisher checks

- Declare applicable off-device data types as collected for app functionality. Assess sharing separately. A call goes to Android, a draft and recipient go to messaging, a destination goes to maps and a timer or alarm goes to the clock. Apply the user-initiated sharing exception only where the user reasonably expects the transfer. Assess Pebble transfers and each handoff individually.
- No Ark-am server receives this data. There is no account, advertising, sale, tracking, analytics or developer profiling. Users can select Settings → Clear recent watch calls, clear app storage or uninstall. Other apps and the watch may retain their own data. Email contact@ark-am.com for privacy requests.
- Confirm the transport used by the Pebble phone app and supported watches before attesting that all data is encrypted in transit. No independent security audit is claimed. Check the final distribution and current Console wording before submitting.
