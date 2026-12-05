package id.sinau

import id.sinau.data.Planner
import android.app.Application
import android.content.Context
import id.sinau.data.CookieStore
import id.sinau.data.EtholApi
import id.sinau.data.Repository
import id.sinau.data.SinauDb
import id.sinau.system.Alarms
import id.sinau.work.NotifWorker
import id.sinau.work.Notifs
import java.time.ZoneId

val WIB: ZoneId = ZoneId.of("Asia/Jakarta")

class SinauApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Planner.init(this)
        id.sinau.data.Study.init(this)
        id.sinau.data.Learn.init(this)
        id.sinau.data.Recordings.init(this)
        id.sinau.data.AiStore.init(this)
        id.sinau.ai.AiUsage.init(this)
        id.sinau.system.Online.init(this)
        id.sinau.system.Updates.init(this)
        id.sinau.system.OwnerWorker.schedule(this)
        id.sinau.data.Holidays.init(this)
        id.sinau.data.CourseInfo.init(this)
        id.sinau.system.AutoBackup.schedule(this)
        container = AppContainer(this)
        Notifs.createChannels(this)
        Alarms.createChannel(this)
        NotifWorker.schedule(this)
        Alarms.rescheduleAsync(this)
    }
}

class AppContainer(context: Context) {
    val prefs = context.getSharedPreferences("sinau", Context.MODE_PRIVATE)
    val cookies = CookieStore(context)
    val api = EtholApi(context, cookies)
    val repo = Repository(api, SinauDb.get(context).dao(), prefs)
}

val Context.container: AppContainer get() = (applicationContext as SinauApp).container
