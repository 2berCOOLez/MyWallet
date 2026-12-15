# MyWallet

Keep your loyalty cards in one place. Save card numbers and photos, show
barcodes at checkout, and quickly find the card you need.

## Features

- Add cards manually, scan them with your camera, or use a photo.
- Display barcodes and QR codes at checkout.
- Save photos of the front and back of each card.
- Get store suggestions from names or websites recognized in a photo.
- Search, mark favorites, reorder cards, and choose their colors.
- Use the app in English or Russian.

No registration is required. Recognition runs on your device, with bundled
models available offline. Stores are shown with their names and letter icons.

## Getting started

1. Tap the add card button and choose how to enter your card.
2. Check the store, card number, and code format before saving.
3. Open a saved card and show its code at checkout.

If scanning does not recognize the code, enter the number manually and choose
the format that matches the original card. Use search to find a store and
favorites to keep frequently used cards close at hand.

## Your data

Cards and imported photos are stored in the app's private storage. MyWallet
does not require an account or its own server. Camera access is used to scan
and photograph cards.

Scanning uses Google ML Kit. According to [Google's documentation](https://developers.google.com/ml-kit/terms),
images and recognition results are processed on your device and are not sent
to Google. However, ML Kit sends SDK performance and usage metrics and may
contact Google servers. The app therefore includes internet access permission.

Android system backups are allowed and depend on your device settings.
Uninstalling the app deletes its local data. Do not rely on system backups as
your only way to keep your cards.

MyWallet is intended for loyalty cards. Do not store PINs, CVVs, or other
sensitive payment details in the app.

Requires Android 7.0 or later.

## iPhone web app

An independent web version is available in [web/iphone](web/iphone/README.md).
It follows the Android card list design and supports QR codes, barcodes,
favorites, camera and photo scanning, image sharing, and JSON backups.
Cards stay in the browser on that device; there is no Android synchronization.
Serve its `dist/` directory over HTTPS, then add it to the iPhone Home Screen
from Safari. Camera and native sharing behavior should be verified on an iPhone.
