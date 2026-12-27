# Firebase setup

Offline functionality requires no cloud account. To enable private storage:

1. Create your own Firebase project.
2. Register an Android app with package name `com.screentime.app`.
3. Download its `google-services.json` and put it in the local `app/` directory. It is excluded from Git.
4. Enable email/password authentication and create your own owner account in Firebase Authentication.
5. Create a Cloud Firestore database, then deploy the owner-scoped rules in `firebase/firestore.rules`. Never use publicly writable test rules. You can paste the provided rules in the Firebase console.
6. Rebuild and install the app. Sign in using your Firebase owner account in ScreenTime's Settings, then use **Sync today**.

The app stores an observed daily summary under
`users/{uid}/days/{YYYY-MM-DD}`, including the date, local time zone, observation bounds, app package identifiers, website domains, durations, and category assignments. The rules restrict access to the authenticated UID.

Website session records remain on the phone. The app only uploads aggregate totals when the user presses Sync today. It does not yet provide scheduled sync, import/restore, or cloud history browsing. Repeated sync for a date replaces that date's observed summary. Choose a private Firebase project and keep configuration and signing keys out of Git.
