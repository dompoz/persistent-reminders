package com.pinktakhyper.persist

import android.app.Application
import com.pinktakhyper.persist.data.PersistDatabase
import com.pinktakhyper.persist.data.Repository
import com.pinktakhyper.persist.data.SettingsStore
import com.pinktakhyper.persist.engine.AndroidPlatform
import com.pinktakhyper.persist.engine.Channels
import com.pinktakhyper.persist.engine.ReminderEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PersistApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var db: PersistDatabase
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var engine: ReminderEngine
        private set
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        Channels.ensure(this)
        db = PersistDatabase.build(this)
        settings = SettingsStore(this)
        engine = ReminderEngine(db, { settings.current() }, AndroidPlatform(this))
        repository = Repository(db, engine, { settings.current() })
    }
}
