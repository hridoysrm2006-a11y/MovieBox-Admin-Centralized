package com.example

import android.app.Application
import com.example.core.data.AdminRepository
import com.example.core.local.MovieBoxLocalDatabase
import com.example.core.local.PersistentStorageHelper
import com.example.core.update.AppUpdateManager
import com.google.firebase.firestore.FirebaseFirestore

class MovieBoxAdminContainer(app: Application) {
    // The app uses the project's default Cloud Firestore database.
    val databaseId: String = "(default)"
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    val localDatabase: MovieBoxLocalDatabase = MovieBoxLocalDatabase.getInstance(app)
    val storageHelper: PersistentStorageHelper = PersistentStorageHelper(app)
    val updateManager: AppUpdateManager = AppUpdateManager(app, storageHelper)
    val adminRepository: AdminRepository = AdminRepository(
        db = firestore,
        localDatabase = localDatabase,
        storageHelper = storageHelper
    )
}

class MovieBoxAdminApp : Application() {
    lateinit var container: MovieBoxAdminContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = MovieBoxAdminContainer(this)
    }
}
