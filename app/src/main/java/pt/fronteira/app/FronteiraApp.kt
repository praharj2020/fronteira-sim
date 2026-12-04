package pt.fronteira.app

import android.app.Application
import pt.fronteira.app.monitor.Notifications
import pt.fronteira.app.monitor.StatusStore
import pt.fronteira.app.update.UpdateWorker

class FronteiraApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        StatusStore.load(this)
        UpdateWorker.schedule(this)
    }
}

/** Saber se o ecrã do app está visível (para abrir a confirmação de instalação diretamente). */
object AppVisibility {
    @Volatile var visible: Boolean = false
}
