# Terrier Trade: Final Project Report

Priya Dilip Bajaria: U08184333

Jerin Joseph: U11191999

## 1. Overview

Terrier Trade is an Android marketplace and barter app for Boston University students. Only verified @bu.edu students can join. They post items, services, tickets and "Looking for" requests, then agree on a trade inside a chat using a shared **deal sheet**. Both people confirm when the trade is done, sold items are marked sold, and each person can leave one review. Payment happens outside the app (Venmo, Zelle or cash).

**Size:** about 200 Kotlin files and 18,000 lines of app code, plus 324 automated tests.

**Technology stack**

- **Language and UI:** Kotlin 2.4, Jetpack Compose, Material 3, Navigation Compose 2.10
- **Architecture:** MVVM, manual dependency injection (`di/AppContainer.kt`), coroutines and Flow
- **Backend:** Firebase Auth, Cloud Firestore, Firebase Storage, Firebase Cloud Messaging, Cloud Functions (Node.js 22)
- **On-device storage:** Room (offline listing cache), DataStore (appearance setting), SharedPreferences (notification state)
- **External API:** Open Library through Retrofit, for book details from an ISBN
- **Device features:** CameraX and ML Kit barcode scanning, photo picker, notifications
- **Android versions:** minSdk 26 (Android 8.0), targetSdk 37

## 2. Architecture and technical implementation

### 2.1 Layers

The app follows MVVM with one strict rule: screens never talk to Firebase. Each layer only knows the one below it, through interfaces.

```
UI (Jetpack Compose)          XRoute owns the ViewModel; XScreen only draws XUiState
      │ events   ▲ state
ViewModels                    One per screen; hold XUiState; never import Firebase
      │ calls    ▲ Flow / Result
Repository interfaces         ListingRepository, ChatRepository, ReviewRepository, ...
      │ implemented by
Implementations               Firestore/Auth/Storage, Room cache, Open Library, DataStore, fakes

Business rules (plain Kotlin) DealRules, RequestRules, ReviewRules, DealMath, NotificationRules
Server (Cloud Functions)      onNewMessage, onNewReview send push notifications
```

- **Manual dependency injection:** `AppContainer` creates every repository once and ViewModels get them through a `Factory`. Swapping Firestore for a fake is a one-line change, which is how the tests work.
- **Unidirectional data flow:** state flows down as `XUiState`; events flow up as function calls such as `onRequest()`.
- **Errors as values:** repositories return `Result` with a `DataError` whose message is already written for students.

Every screen has the same three files: `XUiState` (what the screen shows), `XViewModel` (one function per user action) and `XScreen` (an `XRoute` that owns the ViewModel, plus a stateless `XScreen` for previews and tests).

### 2.2 Data model

| Firestore path | Contents |
| --- | --- |
| `users/{uid}` | Profile: name, major, year, bio, meeting spot, rating totals |
| `users/{uid}/saved/{listingId}` | Saved listings (private) |
| `users/{uid}/devices/{token}` | Push tokens, one per phone (private) |
| `listings/{listingId}` | Type, title, price, category, condition, photos, status (ACTIVE, SOLD, REMOVED) |
| `chats/{chatId}` | The two participants, last message, and the open deal |
| `chats/{chatId}/messages/{id}` | Chat messages, create only |
| `reviews/{promptId_reviewerUid}` | Stars, tags and text, one per person per finished deal |

Photos are stored in Firebase Storage. On the phone, Room caches listings and DataStore stores the appearance setting.

### 2.3 Main features

- **Verified BU accounts:** sign-up accepts only @bu.edu emails, and the app treats a user as signed in only after the email is verified. The server rules require the same.
- **Posting:** one form handles all four post types. CameraX and ML Kit scan a textbook's ISBN and Open Library fills in the details. Photos are shrunk to about 1280 px before upload, and a retry never uploads the same photo twice.
- **Browse and filters:** listings stream from Firestore through the Room cache. Search and filters (type, category, price, condition, seller rating, sort) run in memory, so they also work offline.
- **Request flow:** tapping Request runs `RequestRules`, which starts a deal, adds to an existing one, or refuses with a reason. The deal and its first message save in one transaction.
- **Deal engine:** the deal is a field on the chat document, with an agreed price per item, at most one waiting proposal and a `version`.
    - Every change (accept, decline, suggest, mark done, cancel) runs in a Firestore transaction through `DealRules`, which returns a plan: change, end, or not allowed.
    - A proposal made on an older version expires instead of being accepted.
    - Both people must tap Mark as done. The second tap ends the deal, marks items SOLD and invites reviews.
    - If two phones act at the same moment, Firestore re-runs the transaction with fresh data, so the deal can't be corrupted.
- **Reviews:** the review id combines the finished deal and the reviewer, so a second review of the same deal is impossible.
- **Editing a listing:** the agreed price in an open deal stays the same, the other person is told in the chat, and both must confirm again.
- **Offline cache:** `CachedListingRepository` wraps the Firestore repository (decorator pattern). Screens read from Room, and fresh Firestore data is copied into Room in the background.
- **Notifications:** while the app runs, `NotificationWatcher` shows notifications, with Accept and Decline buttons for suggestions. When the app is closed, Cloud Functions send a data-only push and `TTMessagingService` builds the same notification. Shared "seen" marks prevent duplicates.
- **Appearance and design system:** System, Light and Dark themes, and about 50 shared `TT` components with light and dark previews.

### 2.4 Design decisions

- **Deal stored on the chat document:** a chat has at most one open deal, and the deal and its message save in one transaction.
- **Pure Kotlin rules that return a plan:** the same rules run with Firestore and with fakes, so they are fully unit tested.
- **Agreed price per deal item:** a later price change never alters a deal someone already agreed to.
- **Listings marked SOLD or REMOVED, never deleted:** old chats and deals that mention them still make sense.
- **Room as a decorator:** offline support without changing any screen or ViewModel.
- **Manual DI instead of Hilt:** small app, easy to read, and fakes are easy to swap in.
- **Cloud Functions for push:** a closed Android app can't keep listening, so the server has to wake it.

## 3. Testing, quality, security and accessibility

### 3.1 Testing

The project has **324 automated tests**: 321 JVM unit tests and 3 Compose UI tests. Rules and ViewModels are plain Kotlin tested against fakes, so the suite runs in seconds with no emulator or network.

- **Listings (posting, editing, detail, Browse):** 78 tests
- **Accounts and profiles:** 59 tests
- **Deal engine and requests:** 50 tests
- **Deal sheet, chat and Chats list:** 40 tests
- **Data mapping and offline cache:** 33 tests
- **Utilities (ISBN, email, formatting, passwords):** 23 tests
- **Notifications and push:** 22 tests
- **Reviews:** 16 tests
- **Compose UI (`PostListingTest`):** 3 tests

Examples: `DealRulesTest.accept_proposalFromAnOlderVersion_expiresInstead` checks that a stale proposal can't be accepted, and `CachedListingRepositoryTest.remoteFails_showsSavedListings` checks the offline cache.

```
./gradlew testDebugUnitTest            # unit tests
./gradlew connectedDebugAndroidTest    # Compose UI tests on an emulator
```

**Manual testing:** two emulators signed in as two students, covering the full trade (request, chat, suggest, accept, done, review), offline mode, push notifications with the app closed, rotation, the largest font size, and dark mode.

### 3.2 Quality

- Every screen follows the same UiState, ViewModel and Screen pattern.
- Firebase errors become friendly messages in one place, and screens offer Try again.
- Deal changes, requests and reviews run in transactions; double taps are ignored while saving.
- Every feature is built on its own branch and merged through a reviewed pull request.

**Known limitations**

- Either person in a chat can update the chat document directly. The app always goes through `DealRules`, but full server-side checking would need Cloud Functions.
- Two Requests at the exact same moment could create two chats.
- Push notifications don't arrive after Force stop, because Android blocks them until the app is opened again.
- No report, block or delete chat yet.

### 3.3 Security and privacy

Every deal action is checked three times: in the UI, in the repository through `DealRules`, and on the server by `firestore.rules`, so even a modified app can't break a deal.

- **Verified students only:** every read and write requires a signed-in, verified @bu.edu account.
- **Your own data only:** you can only write your own profile, saved listings and push tokens.
- **Private chats:** only the two people in a chat can read it, and messages can't be edited.
- **Reviews:** one per person per finished deal, 1 to 5 stars, up to 300 characters.
- **Photos:** upload only to your own folder, images only, under 5 MB.
- **No secrets in Git:** `google-services.json` and `local.properties` are ignored.
- **Minimal permissions:** camera only when scanning, no storage permission (photo picker).
- **Privacy:** email addresses aren't stored in public profiles, signing out deletes the phone's push token, and no payments happen in the app.

### 3.4 Accessibility

- **TalkBack:** icons and images have descriptions (for example "Mark Desk lamp as sold"), star ratings read as "4 out of 5 stars", section titles are headings, and tabs, tiles and checkboxes have proper roles.
- **Live updates:** the offline banner and error messages are announced automatically.
- **Touch targets:** buttons are at least 48 dp tall.
- **Text size:** all text scales with the system font size, and screens scroll so the largest size still fits.
- **Rotation:** state is kept in ViewModels and saved state, so nothing is lost when the phone rotates.
- **Color and contrast:** light and dark themes, and status is never shown by color alone.

## 4. Responsible AI usage

We used an AI assistant as a debugging and writing aid, never as the source of truth. Every suggestion was checked against the code, the tests or the running app before it reached `main`, and every change went through the same pull request review as our own code.

We used AI in three main ways:

- **Debugging:** when something broke, we described the problem and shared the relevant code. The AI helped us narrow down likely causes, which we then confirmed by reproducing the bug, testing the fix on real devices, and checking that existing tests still passed.
- **Understanding approaches:** before building a feature, we asked it to explain options and their trade-offs, for example how to keep data available offline, how to handle two people editing the same deal at once, or how to send notifications when the app is closed. We then chose the approach that fit our app.
- **Finding better implementations:** we asked how to make working code simpler, safer or more efficient, such as reducing duplicate work, handling errors in one place, or making code easier to test.

AI suggestions were not always right, so we treated them as a starting point, not an answer. We only kept code we understood, could explain, and had tested ourselves. We never shared student data or passwords with AI tools. The app's idea, architecture, features, security rules and tests were designed and written by us.

## 5. Git repository and documentation

The code lives at [github.com/terrier-trade/terrier-trade-android](https://github.com/terrier-trade/terrier-trade-android). `main` has 117 commits and 19 merged pull requests.

**Workflow**

1. Create a branch for each change: `feature/...`, `fix/...`, `chore/...` or `docs/...`.
2. Commit with messages that describe the change, for example `feat: scan a textbook ISBN to autofill the listing from Open Library`.
3. Open a pull request with what changed and how to test it.
4. The other team member reviews it, then it is merged into `main`.

**Documentation**

- **`README.md`:** features, tech stack, setup (including deploying the Cloud Functions), testing, security, project structure, and who owns each area.
- **`docs/`:** the proposal, update slides and demo videos.
- **`firestore.rules` and `storage.rules`:** commented rule by rule.
- **Code comments:** every class and public function has a short comment explaining why it exists.
