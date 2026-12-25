# Firebase setup checklist

| Setting | Value |
|---|---|
| Admin applicationId | `com.aistudio.movieboxadmin.kvrxqm` |
| User applicationId | `com.moviebox.hridoy1` |
| Firestore database ID | `ai-studio-android-moviebox-2fbad6a5-49f5-4346-a8c2-0712d1b9ddd1` |
| Super Admin bootstrap email | `hredoy20004@gmail.com` |

1. Create a Firebase project (display name may be `MovieBox Central`).
2. Create a named Cloud Firestore database using the exact database ID above. Do not substitute `(default)`.
3. Register the Admin Android app with the exact Admin applicationId.
4. Enable Google Authentication.
5. Add SHA-1 and SHA-256 for debug/release signing certificates as appropriate.
6. Download the matching `google-services.json` into `app/`.
7. Confirm the Google sign-in web client configuration is present.
8. Review and deploy the supplied Firestore rules only after confirming the correct Firebase project/database.
9. Register the User app separately with `com.moviebox.hridoy1`; use its own `google-services.json` in the User App repository.

The Firestore database ID is not the Firebase project ID. The project ID is generated separately by Firebase.