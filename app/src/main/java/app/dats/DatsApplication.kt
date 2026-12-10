package app.dats

import android.app.Application
import app.dats.data.db.DatsDatabase
import app.dats.data.repository.DatsRepository

class DatsApplication : Application() {
    val database: DatsDatabase by lazy { DatsDatabase.getInstance(this) }
    val repository: DatsRepository by lazy { DatsRepository(database) }
}
