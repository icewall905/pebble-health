package org.tdgs.ph

import android.app.Application
import android.content.Context
import androidx.work.WorkManager
import org.tdgs.ph.R
import org.tdgs.ph.data.Repository
import org.tdgs.ph.data.Settings
import org.tdgs.ph.widget.RefreshWorker

class PhApp : Application() {
    lateinit var repository: Repository
        private set

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        Str.init(this)
        repository = Repository(this, Settings(this))
        RefreshWorker.schedule(this)
        // The previous planner polled locally. ntfy sends reminders from the hub.
        WorkManager.getInstance(this).cancelUniqueWork("workout-planner-reminders")
    }
}
