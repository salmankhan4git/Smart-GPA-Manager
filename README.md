# Smart GPA Manager

Smart GPA Manager is an Android application built for tracking GPA, CGPA, and overall academic performance with live updates, target planning, and an integrated academic assistant.

## Features

- **Accounts & Guest Mode**: Sign in with email, remember recent accounts on device, or continue as a Guest offline.
- **Semesters & Subjects Management**: Organize subjects, credit hours, and marks per semester with one-tap management.
- **Exact GPA & CGPA Engine**: Live calculations for semester GPA, cumulative CGPA, quality points, and overall percentage.
- **Dashboard & Performance Analytics**: Animated CGPA gauge, academic overview grid, semester overview table, and interactive performance charts.
- **Goals & What-If Simulator**: Target CGPA planner and side-by-side scenario comparison (Scenario A vs Scenario B).
- **Export Reports**: Generate professional PDF transcripts and Excel (XLSX) spreadsheets.
- **Offline Room Storage**: Local Room database ensuring full offline usability and data isolation.
- **Firebase Auth & Firestore Sync**: Cloud backup and synchronization for registered accounts.
- **Custom GPA Scale**: Configurable grading scale with thresholds, GPA points, and letter grade customization.
- **Academic Assistant**: Smart assistant for Q&A (fails, top subjects, semester comparisons, trend analysis) and natural language record actions (add/update/delete).
- **Dark & Light Theme**: Modern Material 3 UI supporting system, light, and custom dark gray themes.

## Tech Stack

- **Language**: Kotlin 2.2.10
- **UI Framework**: Jetpack Compose & Material 3
- **Architecture**: MVVM with Coroutines & StateFlow
- **Database**: Room Database (Schema v3) & DataStore Preferences
- **Backend**: Firebase Authentication & Cloud Firestore
- **Build System**: Gradle Kotlin DSL (`build.gradle.kts`)

## Setup Instructions

1. **Clone the Repository**:
   ```bash
   git clone https://github.com/YOUR_USERNAME/GPAManager.git
   cd GPAManager
   ```

2. **Configure Firebase**:
   - Create a Firebase project in the [Firebase Console](https://console.firebase.google.com/).
   - Enable **Email/Password** under Authentication.
   - Enable **Cloud Firestore** database.
   - Register an Android app with package name `com.salman.gpamanager`.
   - Download `google-services.json` and place it in the `app/` directory (see `app/google-services.json.example` for the expected schema).

3. **Firestore Security Rules**:
   Apply the following rules in your Firestore Console:
   ```javascript
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /users/{uid} {
         allow read, write: if request.auth != null && request.auth.uid == uid;
       }
       match /feedback/{id} {
         allow create: if request.auth != null 
                       && request.resource.data.uid == request.auth.uid 
                       && request.resource.data.message is string 
                       && request.resource.data.message.size() <= 1000;
         allow read, update, delete: if false;
       }
     }
   }
   ```

4. **Signing Configuration (Optional for Release)**:
   - For release builds, create a `keystore.properties` file in the project root based on `keystore.properties.example`.

5. **Build & Run**:
   - Open in Android Studio or run:
     ```bash
     ./gradlew assembleDebug
     ```

## Licenses & Assets

- **Font**: UnifrakturCook font by Peter Wiegel is licensed under the SIL Open Font License (OFL).

## Security Note

This repository contains no hardcoded API keys, signing passwords, credentials, or secrets. All local configurations and secret files (`google-services.json`, `keystore.properties`, `local.properties`) are excluded via `.gitignore`.
