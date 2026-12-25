# MovieBox Admin — Centralized Control App

This repository is for the Android Admin App source supplied in `moviebox-admin.zip`.

## Project identities
- Admin applicationId: `com.aistudio.movieboxadmin.kvrxqm`
- User applicationId: `com.moviebox.hridoy1`
- Firestore database ID: `ai-studio-android-moviebox-2fbad6a5-49f5-4346-a8c2-0712d1b9ddd1`
- Bootstrap Super Admin email referenced by the supplied rules: `hredoy20004@gmail.com`

## Firebase setup
1. Create a new Firebase project.
2. Create a named Firestore database with the exact database ID above (not `(default)`).
3. Register the Admin Android app using the exact Admin applicationId.
4. Enable Google sign-in and add the signing certificate SHA-1/SHA-256 fingerprints.
5. Download the new project's `google-services.json` into `app/google-services.json`.
6. Register the User app separately using `com.moviebox.hridoy1`; its JSON belongs in the User App repository.
7. Review `firestore.rules` and deploy only after verifying the selected Firebase project and database.

## Security
Never commit signing keys, passwords, service-account keys, or private API keys. Keep privileged writes and download-stat updates behind trusted server-side code. Do not make private collections public just to enable app reads.

## Source archive
Upload and extract the prepared `MovieBox-Admin-Centralized.zip` into this repository to add the complete Android source tree. The Firebase config from the old project was removed from the prepared archive intentionally; add the new project's file only after creating the Firebase project.