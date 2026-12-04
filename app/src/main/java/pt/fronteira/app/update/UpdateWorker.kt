package pt.fronteira.app.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import pt.fronteira.app.Prefs
import pt.fronteira.app.monitor.Notifications
import java.util.concurrent.TimeUnit

/** Verifica o GitHub 2x por dia; com "atualizar sozinho" ligado, descarrega e instala. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val latest: Updater.Release? = try {
            Updater.fetchLatest()
        } catch (e: Exception) {
            return Result.retry()
        }
        val release = latest ?: return Result.success()
        if (!Updater.isNewer(release.version)) return Result.success()

        val canInstall = ctx.packageManager.canRequestPackageInstalls()
        if (Prefs(ctx).autoUpdate && canInstall) {
            try {
                val file = Updater.download(ctx, release) { }
                Updater.install(ctx, file)
            } catch (e: Exception) {
                Notifications.update(ctx, "Nova versão ${release.version}", "Abra o Fronteira para atualizar.")
            }
        } else {
            Notifications.update(ctx, "Nova versão ${release.version}", "Abra o Fronteira para atualizar.")
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "update-check", ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }
    }
}
