import React, { useRef, useState } from 'react'
import Head from 'next/head'
import { SITE_URL, breadcrumbList, portfolioProject, toJsonLd } from '../../constants/site'

const path = '/projects/pebble-apps'
const title = 'Pebble Apps and Ark-Link | Ark-am'
const description = 'Set up Phone Dialer, Phone Sound Mode and Phone Voice Commands on Pebble with Ark-Link for Android. Choose which watch apps can use your phone.'
const profileUrl = 'https://repebble.com/'
const storeProfileUrl = 'https://apps.repebble.com/apps/dev/ark-am_4f730a52c778b612530490bf'
const playUrl = 'https://play.google.com/store/apps/details?id=com.arkam.companion'
const logo = 'https://ark-am.s3.us-east-1.amazonaws.com/App_Pebble/Pebble+logo.jpg'

const watches = ['Pebble', 'Pebble Steel', 'Pebble Time', 'Pebble Time Steel', 'Pebble Time Round', 'Pebble 2', 'Pebble 2 Duo', 'Pebble Time 2', 'Pebble Round 2']
const apps = [
  {
    name: 'Phone Dialer',
    version: '1.2.0',
    url: 'https://apps.repebble.com/535ac1ed5b164fcbac2ddc85',
    icon: 'https://assets.repebble.com/icons/535ac1ed5b164fcbac2ddc85/large/cb0c6d6c-6690-43bb-b889-f25a67ae3295.png',
    screenshot: 'https://assets.repebble.com/screenshots/535ac1ed5b164fcbac2ddc85/basalt/21d73f54-1620-4e67-a421-35fd042e70b1.png',
    alt: 'Phone Dialer menu with Dialer, Recent calls, Favorites and Contacts',
    about: 'Call a favorite, look up a contact or enter a number on your wrist. You can use the buttons on every supported watch and the touchscreen on Pebble Time 2 and Pebble Round 2.',
    features: [
      ['Calling', 'Allow calls to use the keypad. Add Contacts if you want to browse names and favorites.'],
      ['Recent calls', 'Redial the last 50 calls you started with Phone Dialer. Clear them in Ark-Link whenever you like. Your phone’s call log stays private.'],
      ['During a call', 'Link your watch on Android 12 or later to see call status, mute the microphone or switch to speaker. You can also enable ending calls on supported phones.'],
    ],
    watches,
  },
  {
    name: 'Phone Sound Mode',
    version: '1.1.0',
    url: 'https://apps.repebble.com/phone-sound-mode_a3e613e0ba964d40820b6b88',
    icon: 'https://assets.repebble.com/icons/a3e613e0ba964d40820b6b88/large/144dbc67-d7e8-4802-b81a-663f5e9ac918.png',
    screenshot: 'https://assets.repebble.com/screenshots/a3e613e0ba964d40820b6b88/basalt/449dc582-6077-4429-a443-8515fb6c0ee6.png',
    alt: 'Phone Sound Mode with Silent selected below Vibrate and Normal',
    about: 'Silence your phone before a meeting, switch to Vibrate or turn the ringer back on when you leave.',
    features: [
      ['Setup', 'Grant Do Not Disturb access so Android can switch into and out of Silent mode. You can leave calls and contacts off.'],
      ['Confirmation', 'Your watch vibrates once and returns to the watchface when the mode changes. If the change fails, you can try again from the same screen.'],
    ],
    watches,
  },
  {
    name: 'Phone Voice Commands',
    version: '1.2.0',
    url: 'https://apps.repebble.com/phone-voice-commands_d748d62b5c664410a7fd62bb',
    icon: 'https://assets.repebble.com/icons/d748d62b5c664410a7fd62bb/large/5782371f-2e43-464e-94e2-6c8816aeaa28.png',
    screenshot: 'https://assets.repebble.com/screenshots/d748d62b5c664410a7fd62bb/basalt/e5b6e86e-9a82-4767-a3ae-04e0a545eff2.png',
    alt: 'Phone Voice Commands confirming a five-minute timer',
    about: 'Say “Set a timer for five minutes” or “Pause the music”. The Pebble app handles dictation. Ark-Link processes the command on your phone and shows the reply on your watch.',
    features: [
      ['Calls and text drafts', 'Allow calls for voice dialing and Contacts to look up names. Say “Text Sam I’m running late”, then review and send the draft in your messaging app.'],
      ['Opening apps', 'On Android 10 or later, link your watch to set timers and alarms, open maps and other apps, or start a text draft.'],
      ['Quick commands', 'Save up to six shortcuts in the Pebble app. Use the watch buttons to run one without speaking. Pebble 2 SE supports shortcuts only.'],
    ],
    watches: watches.slice(2),
  },
]

export default function PebbleApps() {
  const dialog = useRef(null)
  const [preview, setPreview] = useState(null)
  const trail = breadcrumbList([['Home', '/'], ['Portfolio', '/projects'], ['Pebble Apps', path]])
  const project = portfolioProject({ name: 'Pebble Apps', path, description, image: logo })

  function openPreview(app) {
    setPreview(app)
    dialog.current.showModal()
  }

  return (
    <>
      <Head>
        <title>{title}</title>
        <meta name="description" content={description} />
        <meta property="og:title" content={title} />
        <meta property="og:description" content={description} />
        <meta property="og:image" content={logo} />
        <meta property="og:type" content="website" />
        <meta property="og:url" content={SITE_URL + path} />
        <meta name="twitter:card" content="summary_large_image" />
        <meta name="twitter:title" content={title} />
        <meta name="twitter:description" content={description} />
        <meta name="twitter:image" content={logo} />
        <link rel="canonical" href={SITE_URL + path} />
        <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: toJsonLd(trail) }} />
        <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: toJsonLd(project) }} />
      </Head>

      <main className="bg-[#052e29] min-h-screen text-white font-sans">
        <section className="max-w-screen-xl mx-auto px-5 md:px-10 py-12 md:py-20">
          <div className="grid md:grid-cols-[2fr_1fr] items-center gap-10 lg:gap-20">
            <div>
              <h1 className="text-5xl lg:text-7xl font-bold tracking-tight">
                <span className="text-[#F59E0B]">Pebble</span> Apps
              </h1>
              <p className="max-w-2xl text-xl md:text-2xl leading-relaxed mt-5">
                Make a call, silence your phone or start a timer from your watch.
              </p>
              <p className="max-w-2xl text-white/80 md:text-lg leading-relaxed mt-4">
                Install <strong className="text-white">Ark-Link</strong> once on Android 7 or later.
                Choose the Ark-am apps you have on your watch and allow just the features you use.
              </p>
              <div className="flex flex-wrap items-center gap-x-5 gap-y-2 mt-4">
                <a href={playUrl} target="_blank" rel="noopener noreferrer" className="-ml-3 rounded-lg motion-safe:hover:scale-105 transition-transform">
                  <img src="/google-play-badge.png" alt="Get Ark-Link on Google Play" width="646" height="250" className="h-20 w-auto" />
                </a>
                <a href="/ark-companion/privacy.html" className="text-white/85 underline underline-offset-4 hover:text-white">
                  Ark-Link privacy policy
                </a>
              </div>
            </div>
            <a href={profileUrl} target="_blank" rel="noopener noreferrer" className="hidden md:block rounded-3xl">
              <img src={logo} alt="Visit Pebble" width="1920" height="1920" className="w-full max-w-sm rounded-3xl" />
            </a>
          </div>
          <aside className="mt-10 md:mt-14 border-l-4 border-[#F59E0B] pl-5">
            <h2 className="text-xl font-semibold">Switching from a separate companion?</h2>
            <p className="mt-2 max-w-3xl text-white/80 leading-relaxed">
              Update each watch app in the Pebble app first. Older versions still look for the original Android apps.
              Enable the same watch apps in Ark-Link and choose their permissions again.
              Once everything works, you can remove the old companions.
            </p>
          </aside>
        </section>

        <div className="bg-white text-[#052e29]">
          <div className="max-w-screen-xl mx-auto px-5 md:px-10 divide-y divide-[#052e29]/15">
            {apps.map((app) => (
              <section key={app.name} className="grid lg:grid-cols-[2fr_1fr] gap-8 lg:gap-20 items-center py-12 md:py-16">
                <div>
                  <div className="flex items-center gap-4">
                    <img src={app.icon} alt="" width="144" height="144" loading="lazy" className="w-14 md:w-20 shrink-0" />
                    <div>
                      <h2 className="text-3xl md:text-4xl font-bold tracking-tight">{app.name}</h2>
                      <p className="text-sm mt-1 font-medium text-[#07665B]">Watch app version {app.version} or later</p>
                    </div>
                  </div>
                  <p className="mt-5 text-lg leading-relaxed">{app.about}</p>
                  <dl className="mt-5 space-y-4">
                    {app.features.map(([name, detail]) => (
                      <div key={name}>
                        <dt className="font-bold">{name}</dt>
                        <dd className="mt-1 text-[#355951] leading-relaxed">{detail}</dd>
                      </div>
                    ))}
                  </dl>
                  <details className="mt-5">
                    <summary className="cursor-pointer font-semibold text-[#07665B] py-2">Compatible watches</summary>
                    <p className="leading-relaxed text-[#355951]">{app.watches.join(', ')}</p>
                  </details>
                </div>
                <div className="flex flex-col items-center gap-5">
                  <button type="button" onClick={() => openPreview(app)} className="rounded-xl cursor-zoom-in" aria-label={`Enlarge ${app.name} screenshot`}>
                    <img src={app.screenshot} alt={app.alt} width="144" height="168" loading="lazy" className="w-48 rounded-lg ring-1 ring-black/10" style={{ imageRendering: 'pixelated' }} />
                  </button>
                  <a
                    href={app.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center justify-center gap-2 px-5 py-3 bg-[#F59E0B] text-[#052e29] font-bold rounded-xl hover:bg-[#ffb535] transition-colors"
                  >
                    Get {app.name}
                    <svg className="w-4 h-4 shrink-0" aria-hidden="true" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M17 8l4 4m0 0l-4 4m4-4H3" />
                    </svg>
                  </a>
                </div>
              </section>
            ))}
            <div className="py-10 text-center">
              <a href={storeProfileUrl} target="_blank" rel="noopener noreferrer" className="font-semibold text-[#07665B] underline underline-offset-4">
                See all Ark-am apps and watchfaces in the Pebble Store
              </a>
            </div>
          </div>
        </div>
      </main>

      <dialog
        ref={dialog}
        aria-label={preview ? `${preview.name} screenshot` : 'Watch screenshot'}
        className="rounded-2xl p-0 bg-white backdrop:bg-black/80"
        onClick={(event) => { if (event.target === event.currentTarget) event.currentTarget.close() }}
      >
        <div className="p-4">
          <button type="button" className="block ml-auto text-[#052e29] px-2 pb-3 font-semibold" onClick={() => dialog.current.close()}>Close</button>
          {preview && <img src={preview.screenshot} alt={preview.alt} width="432" height="504" className="max-h-[70vh] object-contain" style={{ imageRendering: 'pixelated' }} />}
        </div>
      </dialog>
    </>
  )
}
