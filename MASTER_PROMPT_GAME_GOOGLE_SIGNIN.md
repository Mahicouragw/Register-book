# Master prompt for the game agent: fix Android “Continue with Google” not returning to the game

You are building a **separate Android game** (the owner calls it “game notary”). Do not modify RegisterBook or assume its application ID, domain, scheme, OAuth credentials, or project settings apply to the game. The observed failure is: the game opens Chrome/Google account chooser; after the player chooses an account, the game does not return / remains signed out.

Your task is to inspect the game's real stack and complete the native OAuth round trip, with tests and device verification. First identify whether the game uses **Firebase Auth or Supabase Auth**. Do not mix their callback configurations. RegisterBook is a Capacitor app using Supabase Auth, not a reference Firebase project. Treat its implementation below as a pattern, not copy-paste configuration.

## First diagnose the end-to-end flow

Instrument without logging secrets or auth codes:
1. Tap Google sign-in. Does the native app create an OAuth request, and which exact redirect URI is requested?
2. Does Chrome show Google account selection and consent? Which callback URL receives the response?
3. Is the response a `code` query parameter (PKCE) or tokens in a URL fragment (implicit)?
4. Does Android resolve the callback to the installed game's activity? Check app ID, intent filter, scheme, host, `singleTask`/`onNewIntent`, and Capacitor `appUrlOpen`/cold-start handling.
5. Does the app parse the callback, validate state, retrieve its original PKCE verifier, exchange the authorization code, persist the session, and transition to the signed-in UI?
6. Test both warm return (app still alive) and cold return (Android killed/recreated the process). Make the callback page show a clear manual **Open the game** link if Chrome blocks automatic custom-scheme navigation.

A successful account choice in Chrome proves only that Google authentication completed. It does **not** prove that Android delivered the redirect, the app exchanged the code, or the game stored its session.

## OAuth / PKCE logic (native-app pattern)

- Prefer **Authorization Code + PKCE**. Do not use implicit token flow for a native-app handoff.
- Start OAuth from the native auth client with browser redirection suppressed (for Supabase, `signInWithOAuth` with `skipBrowserRedirect: true` and `flowType: "pkce"`); open the returned provider URL using the platform browser / Chrome Custom Tab.
- Persist the PKCE verifier and state using the native app's auth storage before launching Chrome. Do not create a second unrelated auth client for callback exchange.
- Provider callback and native return are distinct hops. Typical Supabase setup: Google redirects to the project's Supabase Auth callback, `https://<project-ref>.supabase.co/auth/v1/callback`; Supabase then redirects to the configured `redirectTo`.
- A native HTTPS bridge may receive that `redirectTo` with `?code=...`, then link to `your-game-scheme://auth?code=...`. A real HTTPS page with an explicit tappable link is more reliable than assuming Chrome will accept a JavaScript/302 jump to a custom scheme.
- In the app, register both warm (`appUrlOpen`) and cold-start (`getLaunchUrl`) listeners before or during auth initialization. Parse only the exact expected scheme + host. Exchange the code **once** with the same auth client and stored verifier (Supabase: `exchangeCodeForSession(code)`); then wait for the auth state/session result before navigating to the game. Handle OAuth errors, duplicate intents, cancellation, expired code, and missing verifier with a readable recoverable screen.
- If the HTTPS bridge cannot access the native app's PKCE storage (usually it cannot: it is a different origin/storage context), do not exchange there. Pass the code to the app and exchange it there. Ensure the exact callback architecture does not attempt exchange twice.
- Keep secrets out of logs, URLs beyond the OAuth protocol, screenshots, analytics, and source control.

## Provider/project setup checklist — choose the applicable backend

### If this game uses Supabase Auth
- Enable Google provider in Supabase Auth and configure the Google OAuth Web client ID and secret there.
- In Google Cloud Console, configure the OAuth client with the exact Supabase callback URI shown by that Supabase project (normally `https://<project-ref>.supabase.co/auth/v1/callback`). Do not use the game's custom Android scheme as Google's authorized redirect URI.
- In Supabase Auth URL Configuration, set the correct site URL and allowlist the exact HTTPS bridge URI and/or native redirect URI used by the game. Avoid broad wildcards unless required and justified.
- Have the app request a redirect URL that is allowlisted and matches the bridge/return logic exactly.

### If this game uses Firebase Auth
- Use Firebase's supported Android Google sign-in flow for the actual framework (native Firebase SDK or Capacitor plugin), not Supabase instructions above.
- Confirm the correct Firebase project and Android package/application ID. Add every signing certificate SHA-1 and SHA-256 fingerprint used by debug, local release, CI, and store-distributed builds to the Firebase Android app. Obtain fingerprints from the actual signing keys/build outputs; do not guess.
- Enable Google as a Firebase Authentication provider, download/use the matching `google-services.json`, verify its package/project values, and ensure Gradle applies the Google Services plugin as required by that framework.
- If using a web OAuth client/server-side exchange, configure the matching Web client and authorized redirect URI. Do not substitute the Firebase project URL for Google's callback unless the Firebase/provider configuration explicitly calls for it.
- Do not add custom URI forwarding by hand if the chosen Firebase plugin handles redirect intents; check its official version-specific integration and test intent delivery.

The owner reports having already added the needed setup items (described as “5 years and something,” exact meaning unclear). **Do not delete or overwrite working credentials/configuration.** Inspect current Google Cloud/Firebase/Supabase settings and signing fingerprints first, preserve existing client IDs, and report any exact missing/mismatched value rather than asking the owner to repeat setup blindly. Never ask for passwords, OAuth secrets, service-role keys, or tokens in chat.

## Android deep link requirements

For a custom-scheme bridge, choose a unique scheme and host for the game (example only: `com.example.game://auth`; do not ship this placeholder). Android manifest needs an exported activity with a browsable VIEW filter for that exact scheme/host, plus `DEFAULT` and `BROWSABLE` categories. Confirm the activity receives both initial launch intent and `onNewIntent` when already running. Capacitor apps commonly use `singleTask`; verify the app plugin emits the corresponding `appUrlOpen` event. Do not rely only on an intent-filter text test—launch the real built APK and inspect Android behavior.

If using verified HTTPS App Links instead, configure `android:autoVerify`, host `assetlinks.json` with the real signing certificate fingerprint, and verify domain association. Do not conflate App Links with a custom URI scheme.

## Tests and acceptance criteria

Add automated tests for:
- Request uses PKCE and exact expected redirect; never implicit flow.
- Warm callback invokes exchange once; duplicate callbacks do not exchange twice.
- Cold-start callback is recovered from the platform launch URL.
- Invalid scheme/host, provider error, missing/expired code, missing verifier, and exchange failure all show actionable errors without a permanent spinner.
- Successful exchange persists session and enters the game signed in.
- Correct Android intent filter and package/scheme consistency.

Then test on a real Android device with the release-like signed APK:
1. Clear app state/sign out, launch game, tap Google.
2. Select the intended Google account in Chrome.
3. Confirm automatic return or use the explicit **Open game** link.
4. Confirm app displays the signed-in identity and remains signed in after force-stop/relaunch.
5. Repeat with app process alive and killed; test cancellation and a second account.

Record OS version, browser, build variant, signing certificate fingerprint, auth backend, callback URI (redact authorization codes), and each observed hop. If physical device testing is unavailable, state that clearly; mocks are not proof of end-to-end repair.

## RegisterBook implementation inspected as a reference

The separate RegisterBook repo is a Capacitor Android app (`com.registerbook.community`) with Supabase Auth. It uses PKCE, opens the OAuth URL through Capacitor Browser, and has:
- `auth-callback.html` as an HTTPS handoff page, deriving the native scheme from config and displaying a manual return link;
- Android VIEW/BROWSABLE intent filter for `com.registerbook.community://auth` and `singleTask` activity;
- `appUrlOpen` and `getLaunchUrl` callback paths in `auth.js`;
- code exchange through `exchangeCodeForSession` in the app.

These details are repository source, not proof the reported game is configured the same way. Existing RegisterBook regression tests use stubs/jsdom and **do not verify actual Chrome/Android return behavior**. Its Google account flow is a separate app; fixing this game requires changes and configuration in the game's own repository/projects.

## Final report required

Explain the actual root cause only after evidence. List changes, exact provider-console settings that were already correct or required, tests run, device/OS/browser verification, and anything still blocked. Do not say “fixed” solely because Chrome opens or mocked tests pass. Never publish a new APK with a different signing key; preserve the existing key and verify its fingerprint. Do not require all players to uninstall as an update strategy.
