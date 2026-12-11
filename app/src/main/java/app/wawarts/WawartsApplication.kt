package app.wawarts

import android.app.Application
import app.wawarts.data.db.WawartsDatabase
import app.wawarts.data.repository.WawartsRepository
import app.wawarts.platform.ReminderScheduler

class WawartsApplication : Application() {
    val database: WawartsDatabase by lazy { WawartsDatabase.getInstance(this) }
    val repository: WawartsRepository by lazy { WawartsRepository(database) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createNotificationChannel(this)
    }
}
