# Terrier Trade

Buy, sell and swap with verified BU students.

Terrier Trade is an Android app where Boston University students can list things they no longer need, find things they want, and agree on a trade through an in-app chat. A trade can include items, money, or both. Payment happens outside the app (Venmo, Zelle or cash).

> Final project for CS 501 Mobile Application Development (Fall 2026).

## Team

- Priya Bajaria
- Jerin Joseph (scrum master)

## Problem

Buying and selling at BU is spread across Facebook groups, Marketplace and group chats. These include strangers and scams, and there is no easy way to swap items plus cash in one deal.

## Project documents

| Milestone | Documents |
|---|---|
| Proposal | [Report](docs/proposal/terrier-trade-proposal-report.pdf), [Slides](docs/proposal/terrier-trade-proposal-slides.pdf) |
| Project Update 1 | [Slides](docs/update-1/project-update-1-slides.pdf), [Demo video](docs/update-1/project-update-1-demo.mp4) |
| Project Update 2 | [Slides](docs/update-2/project-update-2-slides.pdf), [Demo video](docs/update-2/project-update-2-demo.mp4) |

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

## Status and next steps

The full trade loop works end to end: request, chat, deal, done, review. Planned before the final submission:

- Delete a chat, report a listing or user, and block a user
- A message when a save is waiting for the connection
- An accessibility pass

## Setup

Requirements: the latest stable Android Studio, its bundled JDK, and an emulator or phone on Android 8.0 (API 26) or newer.

1. In Android Studio choose **File > New > Project from Version Control** and paste `https://github.com/terrier-trade/terrier-trade-android`.
2. Ask a teammate for `google-services.json` and put it in the `app` folder. It is gitignored and must never be committed.
3. Wait for Gradle sync to finish. If Android Studio asks for a JDK, pick the bundled one.
4. Choose the `app` run configuration and press Run.
5. Sign up with a @bu.edu email and open the verification link. Firestore only lets verified BU accounts read or write (see `firestore.rules`).

To try a full trade, run two emulators signed in as two different students. Push notifications need a **Google APIs** or **Google Play** system image (they use Google Play services), and they don't arrive after **Force stop** or Android Studio's Stop button. Swiping the app away is fine.

Running the app needs nothing else: the Cloud Functions already run on the team's Firebase project, and each phone saves its own push token when you sign in.

Useful Gradle commands (use `./gradlew` on macOS and Linux):

| Command | What it does |
|---|---|
| `.\gradlew testDebugUnitTest` | Runs every unit test |
| `.\gradlew connectedDebugAndroidTest` | Runs the Compose UI tests on the running emulator or phone |
| `.\gradlew assembleDebug` | Builds the debug APK |
| `.\gradlew installDebug` | Builds and installs on the running emulator or phone |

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
`data/fake` in place of Firebase. Run them with `.\gradlew connectedDebugAndroidTest`.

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
- The camera is only used when scanning, and there are no payments in the app.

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

docs/                      proposal, update slides and demo videos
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
