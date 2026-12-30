## 📱 App Overview
**Smart GPA Manager** is a modern, fast, and intuitive Android application designed for university and college students to effortlessly track, analyze, and plan their academic performance. It features precise credit-weighted GPA/CGPA calculations, offline Room storage, cloud backup, target planning, report exports, and an integrated intelligent academic assistant.

---

## 🌟 Key Features

### 🎓 1. Exact GPA & CGPA Calculation Engine
- **Official University Grading Formula**: Accurately calculates Semester GPA, Cumulative CGPA, quality points, and overall percentage.
- **"Count in CGPA" Control**: Easily include or exclude specific semesters (such as future or non-credit semesters) from CGPA calculations without deleting records.
- **Custom GPA Scale Editor**: Customize minimum marks, letter grades, and GPA points per user, with an instant one-tap reset to default formulas.

### 🤖 2. Smart Academic Assistant (Chatbot & Command Engine)
- **Natural Q&A in English & Roman Urdu**: Ask questions like *"mere konse paper fail hain?"*, *"sab se ache paper"*, *"compare semester 1 and 2"*, or *"is my GPA improving?"*.
- **Natural Record Actions**: Add, edit, or delete subjects and semesters using simple text or voice-to-text commands (e.g. *"add subject maths marks 88 into semester 3"*).
- **Interactive Action Previews & Suggestions**: Review proposed changes with `Apply` / `Cancel` previews and interactive decision chips.
- **Draggable Assistant Floating Button**: Docked at your screen edge, easily reachable from any tab.

### 📊 3. Interactive Dashboard & Performance Analytics
- **Hero CGPA Gauge**: Animated circular gauge with dynamic color-coding by CGPA range.
- **Compact Metric Tiles**: At-a-glance view of total completed credits, latest semester GPA, counted semesters, and graded subjects.
- **Performance Analytics**: Interactive charts for Semester GPA growth, CGPA trends, subject comparison bar charts, and grade distribution.

### 🎯 4. Target Planner & What-If Scenario Simulator
- **Target CGPA Planner**: Calculates the exact GPA required in upcoming credit hours to reach your goal CGPA.
- **Side-by-Side What-If Simulator**: Test hypothetical marks in Scenario A vs. Scenario B to preview their impact on your future CGPA before official results are declared.

### 📄 5. PDF & Excel (XLSX) Exporting
- **Official PDF Transcripts**: Generate clean, printable PDF academic records.
- **Excel Spreadsheet Export**: Export full multi-sheet Excel workbooks (`.xlsx`) containing user profiles, semester overviews, and itemized subject lists.

### 🔐 6. Accounts, Offline Mode & Privacy
- **Guest Login (Offline Mode)**: Complete offline functionality using local Room database storage with no account required.
- **Registered Accounts (Firebase Sync)**: Sign in with email to back up and synchronize academic data seamlessly across devices.
- **Remembered Accounts**: Quickly switch between saved device profiles.

### 🎨 7. Modern Material 3 UI
- Clean, responsive layout optimized for 360dp narrow screens up to tablets.
- Full support for **Light Mode** and a custom **Rich Dark Gray Theme** (eye-friendly contrast, no pure black background clipping).

---

## 🆕 What's New in Version 3.0?

- **Refined Guest Mode UI**: Single-line compact subject rows with inline marks editing, credit hour chips, and quick rename.
- **Enhanced Assistant Engine**: Expanded token-based command parser supporting Urdu/English phrases and multi-semester comparisons.
- **Redesigned Dashboard Table**: Fits screen width with weighted columns, max-line protection, and muted excluded semesters.
- **Upgraded Dark Mode Palette**: Rich dark gray design (`#1E1F22`) for better readability and contrast.
- **Performance & Stability Fixes**: Faster database operations, improved state preservation during tab switches, and 100% test coverage compliance.

---

## 🛠 Tech Stack
- **Language**: Kotlin 2.2.10
- **UI Toolkit**: Jetpack Compose & Material 3
- **Architecture**: MVVM + Coroutines & StateFlow
- **Database**: Room Database (Schema v3) & DataStore Preferences
- **Build System**: Gradle Kotlin DSL
