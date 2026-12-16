# Ark-am website update

1. The [privacy policy](https://ark-am.com/ark-companion/privacy.html) is live. Keep the matching file in `client/public/ark-companion/privacy.html` on future website deployments.
2. Once Ark-Link is on Google Play and the three watch updates are available, copy `client/pages/projects/pebble-apps.js` to the matching path in the website. It uses the existing Google Play badge, site helpers and Tailwind setup.
3. Run the website’s usual build. Verify the Google Play button, privacy policy, Pebble Store links and screenshots on the preview before publishing the page.

The update removes individual Android download links from this page. It leaves old files on the download host untouched.
