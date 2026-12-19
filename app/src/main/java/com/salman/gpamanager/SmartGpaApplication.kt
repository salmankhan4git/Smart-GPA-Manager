package com.salman.gpamanager

import android.app.Application
import com.salman.gpamanager.data.local.SmartGpaDatabase
import com.salman.gpamanager.data.preferences.UserPreferencesDataStore
import com.salman.gpamanager.data.remote.FirebaseCloudService
import com.salman.gpamanager.data.repository.AcademicRepository
import com.salman.gpamanager.worker.ExamReminderWorker

class SmartGpaApplication : Application() {
    val database: SmartGpaDatabase by lazy { SmartGpaDatabase.getInstance(this) }
    val preferences: UserPreferencesDataStore by lazy { UserPreferencesDataStore(this) }
    val firebaseCloudService: FirebaseCloudService by lazy { FirebaseCloudService() }
    val repository: AcademicRepository by lazy {
        AcademicRepository(database, preferences, firebaseCloudService)
    }

    override fun onCreate() {
        super.onCreate()
        ExamReminderWorker.ensureChannel(this)
    }
}
