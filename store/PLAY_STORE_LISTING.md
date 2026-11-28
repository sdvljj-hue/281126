# Google Play listing + checklist

## Title (max 30)
Woof Translator: Dog Fun

## Short description (max 80)
Hear what your dog "says" with a playful, just-for-fun bark translator!

## Full description
Ever wondered what your dog is really thinking? Woof Translator turns their barks into hilarious, shareable messages.

HOW IT WORKS
Tap the big paw, let your dog bark, and watch the "translation" appear. The app listens to how loud, fast, long and high-pitched the barking is, then picks a playful mood — Zoomies Alert, Security Mode, Service Request, Play Time, Big Feelings, Grumpy Mode and more.

FEATURES
• One-tap translation with fun animations
• Add your dog's name so the messages are from them
• Mood, pitch, volume and energy readout for every bark
• Share your dog's messages with friends and family
• Translation history to look back on the best ones
• Private by design: audio is analysed on your phone and never recorded, stored or uploaded. No account, no ads.

IMPORTANT
Woof Translator is an entertainment app. Dogs don't speak a language that can be translated, so results are playful interpretations, not scientific or behavioural advice. For concerns about your dog's health or behaviour, talk to your vet or a qualified trainer.

## Category / tags
Entertainment (alt: Pets). Tags: dog, pets, fun, translator.

## Policy-sensitive points (do not weaken these)
- Never claim the app "accurately", "scientifically" or "really" translates dogs. Keep "just for fun / entertainment" in the description and screenshots. Misleading-claims rules are enforced.
- Don't use a dog-breed or brand name you don't own, or imply vet/behaviour advice.

## Data safety form (verify against your final build)
- Data collected: None (audio is processed on-device only and never transmitted; the app has no INTERNET permission).
- Data shared: None.
- Data encrypted in transit: N/A. Deletion request: N/A (history is stored only on the device and clears on uninstall or via "Clear").
- Privacy policy URL: REQUIRED because the app uses the microphone. Host store/PRIVACY_POLICY.md somewhere public and paste the URL.

## Content rating & audience
- IARC questionnaire: no violence, no user-generated content, no sharing of location, no purchases. Expect "Everyone".
- Target audience: dog apps attract children. If you include under-13s in the target audience, the Families policy applies (this app has no ads/SDKs/data collection, so it is easy to satisfy). Answer this section honestly.

## Assets you still need to make
- 512x512 icon (export from the paw design), 1024x500 feature graphic, at least 2 phone screenshots (take from emulator).

## Release steps
1. Change applicationId/namespace in app/build.gradle.kts to your own unique ID.
2. Create an upload keystore (Android Studio > Build > Generate Signed Bundle, or keytool). Copy keystore.properties.example to keystore.properties.
3. Build > Generate Signed Bundle > Android App Bundle (or `./gradlew bundleRelease`). Upload the .aab.
4. New personal developer accounts may need a closed test with a minimum number of testers for a set period before production. Check Play Console for the current rule.
5. Test on a real device (mic + permission denial + rotate + back gesture) before submitting.
