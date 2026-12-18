package com.smsnova.messenger


import android.app.Application
import android.content.Context
import androidx.room.Room
import com.smsnova.messenger.data.db.AppDatabase
import com.smsnova.messenger.util.AppSettings

class SMSNovaApp : Application() {
    private var activityCount = 0
    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: android.app.Activity, s: android.os.Bundle?) {}
            override fun onActivityStarted(a: android.app.Activity) { activityCount++ }
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivityStopped(a: android.app.Activity) { activityCount--; if (activityCount <= 0) com.smsnova.messenger.util.HiddenLock.lock() }
            override fun onActivitySaveInstanceState(a: android.app.Activity, o: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
        com.smsnova.messenger.perf.CrashReporter.install(
            this,
            com.smsnova.messenger.BuildConfig.VERSION_NAME,
            com.smsnova.messenger.BuildConfig.VERSION_CODE,
        )
    }

    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "smsnova.db")
            .addMigrations(com.smsnova.messenger.data.db.MIGRATION_4_5, com.smsnova.messenger.data.db.MIGRATION_5_6, com.smsnova.messenger.data.db.MIGRATION_6_7, com.smsnova.messenger.data.db.MIGRATION_7_8, com.smsnova.messenger.data.db.MIGRATION_8_9, com.smsnova.messenger.data.db.MIGRATION_9_10, com.smsnova.messenger.data.db.MIGRATION_10_11, com.smsnova.messenger.data.db.MIGRATION_11_12)
            .build()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppSettings.wrap(newBase))
    }
}
