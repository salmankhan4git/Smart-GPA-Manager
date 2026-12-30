<div align="center">

# 🎓 Smart GPA Manager

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-blue.svg?style=flat&logo=kotlin)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-brightgreen.svg?style=flat&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-26%20(Android%208.0%20Oreo)-orange.svg?style=flat&logo=android)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-OFL%201.1-lightgrey.svg)](https://openfontlibrary.org)

**The ultimate offline-first, feature-rich academic tracking, simulation, and transcript generation suite for university students.**

</div>

---

## 📱 App Overview

**Smart GPA Manager** is a modern, high-performance Android application designed to help university and college students effortlessly track, simulate, and export their academic records. Built with **Jetpack Compose** and **Material 3**, it combines precise GPA/CGPA calculations, an offline Room database, cloud synchronization via Firebase, target planning, interactive analytics, and an advanced offline AI Academic Assistant.

---

## 🌟 Key Features

### 🎓 1. Precise GPA & CGPA Calculation Engine
- **Customizable Grading Formulas**: Accurately computes Semester GPA, Cumulative CGPA, quality points, and percentage using official grading scales.
- **"Count in CGPA" Toggle**: Easily include or exclude specific semesters (such as preparatory or non-credit semesters) from CGPA calculations instantly.
- **Custom GPA Scale Editor**: Configure grade thresholds, minimum marks, and GPA points per user, with an instant reset option.

### 📄 2. Official PDF & Word (.docx) Transcripts
- **Professional Transcript Rendering**: Generates official transcripts featuring a university crest emblem, Gothic Blackletter header typography (`UnifrakturCook`), student metadata grid, and dual-column row-aligned semester tables.
- **Multi-Format Export Hub**: Export academic histories instantly into **PDF**, **MS Word (`.docx`)**, or **Excel (`.xlsx`)** formats with one-tap Save and Share options.
- **Smart Semester Balancing**: Automatically distributes semesters across a unified 2-column grid ($N \ge 4$) with row-aligned band headers and courses.

### 🤖 3. Smart Academic Assistant (English NLU)
- **Natural Language Q&A**: Ask questions about your CGPA, credit hours, best/worst subjects, semester comparisons, or failed papers in English.
- **Command & Action Parser**: Add, edit, or delete subjects and semesters using conversational text commands (e.g., *"add subject maths marks 88 into semester 3"*).
- **Interactive Action Previews**: Review proposed data mutations with `Apply` / `Cancel` preview cards and undo stacks.
- **Persistent Chat History**: Chat history and context remain intact across tab switches, screen rotations, and backgrounding until session logout.

### 📊 4. Interactive Dashboard & Performance Analytics
- **Hero CGPA Gauge**: Animated circular progress ring with dynamic color-coding based on academic standing and inline percentage display.
- **Degree Progress Tracking**: Track completed vs. total degree credit hours (e.g., `41 / 130`) with remaining credits counter.
- **Analytics Charts**: Interactive graphs for Semester GPA trends, subject comparisons, and grade distributions.

### 🎯 5. Target Planner & What-If Simulator
- **Target CGPA Calculator**: Determines the exact GPA required in upcoming credit hours to hit your target CGPA goal.
- **What-If Scenario Simulator**: Simulate hypothetical marks in Scenario A vs. Scenario B to preview future CGPA impact before official results are declared.

### 🔐 6. Accounts, Offline Mode & Privacy
- **Guest Mode (Offline-First)**: Full standalone functionality powered by local Room database storage.
- **Firebase Authentication & Firestore**: Secure cloud backup and synchronization across devices.
- **Remembered Accounts**: Quickly switch between saved device profiles.

---

## 🆕 What's New in Version 4.0.1?

- **Row-Aligned Transcript Layout**: Perfect side-by-side semester pairing for $N \ge 4$ semesters with balanced box borders and vertical dividers.
- **Native Word (`.docx`) Export**: Generate fully structured OOXML Word transcripts without heavy external dependencies.
- **Expanded Android Support**: Lowered minimum SDK requirement to **API 26 (Android 8.0 Oreo)**.
- **Refined Export Sheet**: Compact, scrollable export form with format selector (`PDF`, `MS Word`, `Excel`) and unified Export/Share action buttons.
- **Enhanced Assistant NLU**: Faster offline intent matching and improved English semantic understanding.

---

## 🛠 Tech Stack

- **Language**: Kotlin 2.2.10
- **UI Toolkit**: Jetpack Compose & Material 3
- **Architecture**: MVVM + Coroutines & StateFlow
- **Persistence**: Room Database (Schema v6) & DataStore Preferences
- **Asynchronous**: WorkManager for academic reminders and background sync
- **Cloud**: Firebase Auth & Cloud Firestore
- **Build System**: Gradle Kotlin DSL (AGP 9.5)

---

## 📦 Installation & Release

Download the latest signed release APK from the [Releases Page](https://github.com/salmankhan4git/Smart-GPA-Manager/releases/latest).

---

## ⚖️ License & Typography

- Font Asset: **UnifrakturCook** by Peter Wiegel — licensed under the **SIL Open Font License (OFL 1.1)**.
