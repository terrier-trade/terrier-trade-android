# Terrier Trade

Buy, sell and swap with verified BU students.

Terrier Trade is an Android app where Boston University students can list things they no longer need, find things they want, and agree on a trade through an in-app chat. A trade can include items, money, or both. Payment happens outside the app (Venmo, Zelle or cash).

> Final project for CS 501 Mobile Application Development (Fall 2026).

**[Watch the demo video](docs/final/terrier-trade-final-demo.mp4)** · **[Read the final paper](Terrier_Trade_Final_Project_Report.pdf)**

| Browse | Barcode scan | Listing | Push notification |
|---|---|---|---|
| <img src="docs/screenshots/browse.png" width="200" alt="Browse screen with categories, wanted notes and fresh listings"> | <img src="docs/screenshots/barcode-scan.png" width="200" alt="Scanning a textbook barcode with the camera"> | <img src="docs/screenshots/listing.png" width="200" alt="Listing page filled in from Open Library"> | <img src="docs/screenshots/push-notification.png" width="200" alt="Push notification arriving while the app is closed"> |

| Deal sheet | Notifications | Review | Dark mode |
|---|---|---|---|
| <img src="docs/screenshots/deal-sheet.png" width="200" alt="Deal sheet showing what each student gets and gives"> | <img src="docs/screenshots/notifications.png" width="200" alt="Notifications screen listing messages and deal updates"> | <img src="docs/screenshots/review.png" width="200" alt="Rating the other student after a finished deal"> | <img src="docs/screenshots/dark-mode.png" width="200" alt="Profile screen in dark mode with the Appearance setting"> |

## Team

- Priya Dilip Bajaria
- Jerin Joseph (scrum master)

## Problem

Buying and selling at BU is spread across Facebook groups, Marketplace and group chats. These include strangers and scams, and there is no easy way to swap items plus cash in one deal.

## Project documents

| Milestone | Documents |
|---|---|
| Proposal | [Report](docs/proposal/terrier-trade-proposal-report.pdf), [Slides](docs/proposal/terrier-trade-proposal-slides.pdf) |
| Project Update 1 | [Slides](docs/update-1/project-update-1-slides.pdf), [Demo video](docs/update-1/project-update-1-demo.mp4) |
| Project Update 2 | [Slides](docs/update-2/project-update-2-slides.pdf), [Demo video](docs/update-2/project-update-2-demo.mp4) |
| Final submission | [Paper](Terrier_Trade_Final_Project_Report.pdf), [Demo video](docs/final/terrier-trade-final-demo.mp4) |

The final submission is the `v1.0` release on `main`.

## Features

- Sign up with a verified @bu.edu email, and edit your profile
- Post items, services, tickets and "Looking for" posts with a title, price, category and photos. Photos are uploaded so every student can see them
- Edit your own listings. If one is in an open deal, the agreed price stays the same, the other person is told what changed, and both confirm the deal again
- Scan a textbook barcode to fill in the title, author and cover from Open Library
- Browse, search and filter listings, and save the ones you like
- Request a listing, which opens a chat with the owner and starts a deal
- Deal sheet in the chat: both people see what they get, what they give and who pays. Either person can suggest changes, and nothing changes until the other person accepts
- Both people confirm when the deal is done, and sold items are marked sold. Either person can cancel
- After a finished deal, each person can leave one review with stars, tags and a short note
- Browse, listing pages and profiles keep working offline from a Room cache
- Every screen has loading, empty, error and offline states, with Try again
- Notifications for new messages, deal changes and reviews, with Accept and Decline right on a suggested change. They arrive even when the app is closed
- Appearance setting on your profile: System, Light or Dark

## Tech Stack

- Kotlin and Jetpack Compose, Navigation Compose
- MVVM: ViewModels expose UI state, screens are stateless, repositories hide where data comes from
- Firebase Auth (verified @bu.edu email) and Cloud Firestore (listings, profiles, chats, deals, reviews)
- Firebase Storage for listing photos, compressed on the phone before upload
- Room for the offline listing cache
- Firebase Cloud Messaging and Cloud Functions (Node.js) for push notifications when the app is closed
- DataStore for the appearance setting
- Open Library API through Retrofit, for book details from an ISBN
- CameraX and ML Kit for barcode scanning
- Coil for images

## Milestones

| Date | Milestone |
|---|---|
| Oct 6 | Preliminary proposal presentation |
| Oct 20 | Proposal and initial backlog |
| Nov 10 | Project Update 1 |
| Nov 24 | Project Update 2 |
| Dec 8 | Final submission and showcase |

## Architecture

The app uses MVVM with one rule: screens never talk to Firebase. Each layer only knows the one below it, through interfaces.

```
UI (Jetpack Compose)          XRoute owns the ViewModel, XScreen only draws XUiState
      | events   ^ state
ViewModels                    one per screen, hold XUiState, never import Firebase
      | calls    ^ Flow / Result
Repository interfaces         ListingRepository, ChatRepository, ReviewRepository, ...
      | implemented by
Implementations               Firestore, Auth, Storage, Room cache, Open Library, DataStore, fakes

Business rules (plain Kotlin) DealRules, RequestRules, ReviewRules, DealMath, NotificationRules
Server (Cloud Functions)      onNewMessage and onNewReview send push notifications
```

- **Dependency injection:** `di/AppContainer.kt` creates every repository once. ViewModels get them through a `Factory`, and tests swap in fakes.
- **Reading listings:** Firestore → Room (`CachedListingRepository`) → ViewModel → screen. Screens always read from Room, so they keep working offline.
- **Changing a deal:** ViewModel → `ChatRepository` → one Firestore transaction that reads the latest deal, asks `DealRules` what to do, and saves the deal and its chat message together.
- **Notifications:** while the app runs, `NotificationWatcher` listens to Firestore. When it's closed, a Cloud Function sends a push and `TTMessagingService` shows the same notification.

| Firestore path | Contents |
|---|---|
| `users/{uid}` | Profile and rating totals, with `saved` (hearted listings) and `devices` (push tokens) underneath |
| `listings/{id}` | Type, title, price, category, condition, photos, status (ACTIVE, SOLD, REMOVED) |
| `chats/{id}` | The two participants, last message and the open deal, with `messages` underneath |
| `reviews/{promptId_reviewerUid}` | Stars, tags and text, one per person per finished deal |

The final paper explains the design decisions and implementation challenges in more detail.

## Status

Complete. The full trade loop works end to end: sign up, post, request, chat, deal, done and review.

**Known limitations:** either person in a chat can update the chat document directly (full server-side deal checks would need Cloud Functions), two requests at the exact same moment could create two chats, and push notifications don't arrive after a force stop.

**Future work:** deal checks in Cloud Functions, one fixed chat per pair of students, report, block and delete chat, and links to payment apps from a finished deal.

## Setup, build and run

### Requirements

| Tool | Version |
|---|---|
| Android Studio | Latest stable (the project uses Android Gradle Plugin 9.4 and Gradle 9.8) |
| JDK | The one bundled with Android Studio (17 or newer) |
| Android SDK | Platform 37 (compileSdk and targetSdk 37), installed from **Tools > SDK Manager** |
| Device | Emulator or phone on Android 8.0 (API 26) or newer. Use a **Google APIs** or **Google Play** image for push notifications |
| Kotlin | 2.4, downloaded by Gradle |
| Git | Any recent version |

### 1. Get the code

```
git clone https://github.com/terrier-trade/terrier-trade-android.git
```

Or in Android Studio choose **File > New > Project from Version Control** and paste the same URL.

### 2. Add the Firebase config

The app needs a `google-services.json` in the `app` folder (`app/google-services.json`). It is gitignored and must never be committed.

- **Team members:** ask a teammate for the file from the `terrier-trade` Firebase project.
- **Anyone else:** create your own Firebase project and download its file (see "Using your own Firebase project" below).

Without this file the build stops with "File google-services.json is missing".

### 3. Build and run in Android Studio

1. Open the project folder and wait for **Gradle sync** to finish. If Android Studio asks for a JDK, pick the bundled one.
2. Create an emulator in **Tools > Device Manager**: any Pixel phone with an API 35 or 36 **Google Play** image works well.
3. Choose the `app` run configuration and the emulator, then press **Run**.

### 4. Build from the command line

Android Studio writes the SDK location to `local.properties` on first open. Without Android Studio, set the `ANDROID_HOME` environment variable to your Android SDK folder instead.

From the project folder (use `./gradlew` on macOS and Linux):

```
.\gradlew assembleDebug        builds the debug APK
.\gradlew installDebug         builds it and installs it on the running emulator or phone
```

The APK is saved to `app/build/outputs/apk/debug/app-debug.apk`.

### 5. First run

1. Sign up with a `@bu.edu` email and accept the community rules.
2. Open the verification link from the email (check Junk too), then tap continue in the app.
3. To try a full trade, run two emulators signed in as two different students.

Push notifications need a **Google APIs** or **Google Play** system image, and they don't arrive after **Force stop** or Android Studio's Stop button. Swiping the app away is fine. Running the app needs nothing else: the Cloud Functions already run on the team's Firebase project, and each phone saves its own push token when you sign in.

### Gradle commands

| Command | What it does |
|---|---|
| `.\gradlew assembleDebug` | Builds the debug APK |
| `.\gradlew installDebug` | Builds and installs on the running emulator or phone |
| `.\gradlew testDebugUnitTest` | Runs every unit test (no emulator needed) |
| `.\gradlew connectedDebugAndroidTest` | Runs the Compose UI tests on a running, unlocked emulator |
| `.\gradlew clean` | Deletes build output, useful when a build acts strangely |

### Troubleshooting

| Problem | Fix |
|---|---|
| "File google-services.json is missing" | Put the file in `app/` (step 2) |
| "SDK location not found" | Open the project once in Android Studio, or set `ANDROID_HOME` |
| Gradle asks for a different JDK | **Settings > Build Tools > Gradle > Gradle JDK**, pick the bundled JDK |
| "Failed to find target android-37" | Install Android SDK Platform 37 in the SDK Manager |
| Signed up but can't get in | Open the verification link, then tap continue. The app only lets verified accounts in |
| No push notifications when the app is closed | Use a Google APIs or Google Play image, allow notifications, and swipe the app away instead of force stopping it |
| UI tests fail with "No compose hierarchies found" | Wake and unlock the emulator before running them |

### Using your own Firebase project

The app needs a Firebase project because it has no private API keys of its own. To set one up:

1. Create a project in the [Firebase console](https://console.firebase.google.com) and add an Android app with the package name `edu.bu.terriertrade`. Download its `google-services.json` into `app/`.
2. **Authentication:** enable the Email/Password sign-in method.
3. **Firestore:** create a database, then publish `firestore.rules` from this repo.
4. **Storage:** create the default bucket (this needs the Blaze plan), then publish `storage.rules`.
5. **Push notifications (optional):** deploy the Cloud Functions as described below. Everything else works without them.

Sign-up only accepts `@bu.edu` addresses, so you need a BU email to create an account.

### Backend (Cloud Functions and rules)

Only needed when changing `functions/` or the rules. It also needs the Editor or Owner role on the Firebase project.

1. Install Node.js LTS and the Firebase CLI: `npm install -g firebase-tools`, then `firebase login`.
   On Windows, if PowerShell blocks `npm`, run `Set-ExecutionPolicy -Scope CurrentUser -ExecutionPolicy RemoteSigned` once.
2. Install the function's packages: `cd functions`, then `npm install`. `node_modules` is gitignored.
3. Deploy from the repo root: `firebase deploy --only functions`. `.firebaserc` already points at the project.
4. Rules are published by pasting `firestore.rules` and `storage.rules` into the Firebase console and pressing Publish.

How push notifications work: when a chat message or review is created in Firestore, `functions/index.js` sends a push
to the other person's phones (their tokens are saved at `users/{uid}/devices/{token}`). `TTMessagingService` receives it,
even when the app is closed, and shows it with the same notifications and bell as the in-app `NotificationWatcher`.

## Testing

**354 automated tests, all passing:** 321 unit tests and 33 Compose UI tests.

| Command | Runs | Report |
|---|---|---|
| `.\gradlew testDebugUnitTest` | 321 unit tests, no emulator needed | `app/build/reports/tests/testDebugUnitTest/index.html` |
| `.\gradlew connectedDebugAndroidTest` | 33 Compose UI tests on a running, unlocked emulator | `app/build/reports/androidTests/connected/debug/index.html` |

Rules, mappers and ViewModels are plain Kotlin and run against fake repositories, so the unit tests finish in seconds without Firebase.

| Area | Main test files |
|---|---|
| Deal rules and the money total | `DealRulesTest`, `DealMathTest`, `RequestRulesTest` |
| Deal changes, finishing and cancelling | `FakeChatRepositoryDealTest`, `FakeChatRepositoryEndDealTest`, `FakeChatRepositoryRequestTest` |
| Deal sheet, chat and Chats list | `DealWindowUiStateTest`, `DealBarStatusTest`, `ChatViewModelDealTest`, `ChatViewModelTest`, `ChatsUiStateTest` |
| Reviews | `ReviewRulesTest`, `FakeReviewRepositoryTest`, `ChatViewModelReviewTest` |
| Room offline cache | `CachedListingRepositoryTest`, `ListingEntityMappersTest` |
| Sign up, sign in, profiles, listings, photo uploads | `SignUpViewModelTest`, `LoginViewModelTest`, `EditProfileViewModelTest`, `NewListingViewModelTest`, `BrowseViewModelTest`, ... |
| Editing listings | `EditListingViewModelTest`, `FakeChatRepositoryListingEditedTest`, plus the `listingEdited` tests in `DealRulesTest` |
| Notifications and push | `NotificationRulesTest`, `PushPayloadTest` |
| Appearance setting | `MyProfileViewModelTest` |

The Compose UI tests run the real screens and ViewModels on an emulator or phone, with the in-memory repositories from
`data/fake` in place of Firebase, so they never touch the real database.

| Screen | Compose UI test | What it checks |
|---|---|---|
| Sign in | `SignInTest` | Missing fields, non-BU email refused, signing in, wrong password, Create account tab |
| Browse | `BrowseTest` | Search, nothing found, "Your listing" on your own post, Request opens a chat, opening a listing |
| Listing page | `ListingDetailTest` | Request starts a deal, Edit instead of Request on your own listing, sold can't be edited, saving with the heart |
| New listing | `PostListingTest` | Posting an item, empty form, save fails |
| Edit listing | `EditListingTest` | Form filled in, saving changes, nothing changed, Discard changes?, sold blocked, open deal keeps its price and gets a note |
| Chat and deal sheet | `ChatTest` | Sending a message, accepting and declining changes, cancelling a deal, rating a finished deal |
| Profile | `MyProfileTest` | Edit, mark sold, remove, Appearance, sign out |

## Privacy and security

- `firestore.rules` only lets signed-in, verified @bu.edu accounts read or write.
- You can only change your own profile and listings. The other person in a finished deal can mark your listing sold, and nothing else (`isSoldInSharedChat`).
- Saved listings are private, and a chat can only be read by its two people. Messages can be created but never edited.
- Each person can review each finished deal once, with 1 to 5 stars and up to 300 characters (`isReviewOfMyFinishedDeal`).
- `storage.rules` lets verified BU students view listing photos, and only lets you upload images under 5 MB into your own folder.
- Push tokens are saved at `users/{uid}/devices` and only you can read or change yours. Signing out deletes the phone's token, so it stops getting that account's notifications.
- Deal changes run in a Firestore transaction through `DealRules`, and the UI disables actions that aren't allowed and says why.
- `google-services.json` and `local.properties` are gitignored. Open Library needs no API key.
- The camera is only used when scanning, photos are picked with the system photo picker (no storage permission), and there are no payments in the app.

### Data use

- **What's stored:** your name, major, year, bio and meeting spot, your listings and photos, your chats and deals, reviews, and one push token per phone. Your email is used to sign in but is not saved in your public profile.
- **Who can see it:** other verified BU students see profiles, listings and reviews. Chats are visible only to their two people. Saved listings and push tokens are private.
- **On the phone:** a Room cache of listings, the appearance setting in DataStore, and which notifications were already shown.

## Project structure

```
app/src/main/java/edu/bu/terriertrade/
  MainActivity.kt, TerrierTradeApplication.kt   app entry point, creates the AppContainer
  di/                      AppContainer (manual dependency injection) and ViewModel factory helpers
  data/
    model/                 User, Listing, Chat, Message, Deal, Review, BookInfo
    repository/            interfaces the ViewModels depend on, plus DataError and observeUsers
    firebase/              Firebase Auth, Firestore and Storage versions of the repositories, and the field mappers
    local/                 Room offline cache: ListingEntity, ListingDao, TerrierTradeDatabase,
                           and CachedListingRepository, which wraps the Firestore listings
    openlibrary/           Open Library book lookup
    deal/                  deal rules: requests (RequestRules), deal changes (DealRules), money total (DealMath)
    review/                review rules (ReviewRules)
    fake/                  in-memory repositories and SampleData, for tests and previews
    network/               NetworkMonitor for the offline banner
    settings/              the appearance setting (ThemeSettings), saved with DataStore
  notifications/           in-app NotificationWatcher, notification rules, the bell inbox,
                           and push: PushTokens, TTMessagingService, PushPayload
  navigation/              Routes, NavHost, bottom bar, sign-in redirects
    graphs/                one file of screens per feature area
  ui/
    TerrierTradeApp.kt     app frame: header, bottom bar, offline banner, NavHost
    theme/                 colors, fonts, shapes, spacing
    common/                UiState (Loading / Success / Error) and UiStateContent
    model/                 display-ready models (ListingUi, ProfileHeaderUi) and their mappers
    components/            shared TT components, grouped by purpose:
                           buttons, inputs, selection, feedback, layout, listing, profile
    preview/               PreviewData and TTPreviewColumn, used only by @Preview functions
    screens/               one package per screen: auth, browse, listingdetail, newlisting (new and edit listing),
                           chats, chat (with the deal and review sheets), notifications, profile, placeholder
  util/                    email, password and ISBN checks, price and time formatting

app/src/test/java/edu/bu/terriertrade/
  testing/                 shared test doubles (TestAuthRepository, InMemoryRepositories, FakeListingDao, ...)
                           and MainDispatcherRule
  (everything else)        mirrors the main packages: a test lives in the package of the code it tests

app/src/androidTest/java/edu/bu/terriertrade/
  testing/                 helpers for finding and tapping things, and small test doubles (UiTestAuthRepository, ...)
  ui/screens/              Compose UI tests, one per screen: SignInTest, BrowseTest, ListingDetailTest,
                           PostListingTest, EditListingTest, ChatTest, MyProfileTest

docs/                      proposal, update slides, demo videos (final demo in docs/final) and README screenshots
Terrier_Trade_Final_Project_Report.pdf   final paper
firestore.rules            Firestore security rules
storage.rules              Firebase Storage security rules for listing photos
functions/                 Cloud Functions that send push notifications (index.js)
firebase.json, .firebaserc  Firebase CLI config for deploying the functions
```

### How a screen is built

Each screen package has the same parts:

- `XUiState.kt`: a data class with everything the screen shows.
- `XViewModel.kt`: takes repositories in its constructor, exposes the UI state, and has one function per user action. Its `Factory` gets the repositories from `appContainer`.
- `XScreen.kt`: an `XRoute` composable that owns the ViewModel and handles navigation, and a stateless `XScreen` that only draws the state. Previews use the stateless one with `PreviewData`.

## Building a feature

1. Branch from `main`: `git checkout main && git pull && git checkout -b feature/<name>`.
2. Create the screen, its UI state and its ViewModel in `ui/screens/<name>/` (see "How a screen is built").
3. Add the route to `navigation/Routes.kt` and the screen to the matching file in `navigation/graphs/`. Routes still waiting for their screen show `PlaceholderScreen`.
4. If the screen needs new data, add a function to the repository interface in `data/repository/`, then implement it in both the Firestore version (`data/firebase/`) and the fake (`data/fake/`).
5. Put reusable UI in `ui/components/<group>/` with a `TT` prefix. Anything used by one screen stays in that screen's package.
6. Add unit tests for the ViewModel and any rules or mappers. Shared test doubles go in `testing/`.
7. Open a pull request into `main` and ask the other person to review it. Merge with a merge commit, not squash.

| Area | Owner | Files |
|---|---|---|
| Sign up, sign in, verify | Priya | `navigation/graphs/AuthScreens.kt`, `ui/screens/auth/` |
| Browse, new listing, listing detail, ISBN scan | Priya | `navigation/graphs/ListingScreens.kt`, `ui/screens/browse/`, `ui/screens/newlisting/`, `ui/screens/listingdetail/`, `data/openlibrary/` |
| Profiles and saved listings | Priya | `navigation/graphs/ProfileScreens.kt`, `ui/screens/profile/` |
| Offline cache and screen states | Priya | `data/local/`, `ui/common/`, `ui/components/feedback/` |
| In-app notifications and the bell | Priya | `notifications/`, `ui/screens/notifications/` |
| Chats, requests, deals, reviews, editing listings | Jerin | `navigation/graphs/ChatScreens.kt`, `ui/screens/chats/`, `ui/screens/chat/`, `data/deal/`, `data/review/` |
| Push notifications, appearance setting | Jerin | `notifications/PushTokens.kt`, `notifications/TTMessagingService.kt`, `notifications/PushPayload.kt`, `functions/`, `data/settings/` |

## Outside resources and licenses

| Resource | Used for | License or terms |
|---|---|---|
| [Open Library Books API](https://openlibrary.org/developers/api) | Book title, author and cover from an ISBN | Open Library terms of use, no API key |
| [Firebase](https://firebase.google.com/docs) (Auth, Firestore, Storage, Cloud Messaging, Cloud Functions) | Accounts, data, photos and push notifications | Google APIs Terms of Service |
| Android Jetpack (Compose, Material 3, Navigation, Room, DataStore, CameraX) | UI, navigation, offline cache, settings, camera | Apache License 2.0 |
| [ML Kit Barcode Scanning](https://developers.google.com/ml-kit/vision/barcode-scanning) | Reading textbook barcodes | ML Kit Terms of Service |
| [Retrofit](https://github.com/square/retrofit) | Calling the Open Library API | Apache License 2.0 |
| [Coil](https://github.com/coil-kt/coil) | Loading images | Apache License 2.0 |
| Material Icons (`material-icons-core`, `material-icons-extended`) | Icons | Apache License 2.0 |
| [Barlow and Barlow Condensed](https://fonts.google.com/specimen/Barlow) | App fonts | SIL Open Font License 1.1 |

Sample data in `data/fake/SampleData.kt` is made up for previews and tests. The app code itself is coursework for CS 501 and is not published under an open-source license.

## Generative AI use

**Tool:** Claude (chat), model Opus 5.5, by Anthropic.

We set the requirements for each feature, decided the scope and split the work between us. We used Claude to explain approaches, suggest implementation plans and help debug, then reviewed each plan, asked for changes where it didn't fit our app, and decided what to build. Some of our own ideas needed correcting along the way, for example we moved listing photos from a Google Drive idea to Firebase Storage after comparing the two.

We built and tested every change ourselves on two emulators before committing it, and each one went through pull request review. Testing on devices caught issues the plans had missed, such as deal notes being posted when nothing had changed. We also set up the Firebase project, published the security rules and deployed the Cloud Functions.

Typical uses:

- **Explanations:** why we use Firebase Cloud Messaging (FCM) for notifications, and when Firestore updates the Room cache.
- **Design approaches:** the best use of notifications in the app, and what should happen to an open deal when its listing is edited.
- **Debugging approaches:** why Browse went blank offline, and what to check when push notifications only arrived while the app was open.

We only kept what we understood, could explain and had tested ourselves, and we never shared student data or passwords with AI tools. Representative prompts are in section 6 of the [final paper](Terrier_Trade_Final_Project_Report.pdf).
