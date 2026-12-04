package pt.fronteira.app.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import pt.fronteira.app.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Auto-atualização a partir das Releases do GitHub:
 * lê a última release, descarrega o .apk, confirma o SHA-256 e a assinatura,
 * e instala com o PackageInstaller (sem confirmação a partir da 2.ª atualização, Android 12+).
 */
object Updater {

    data class Release(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val apkSize: Long,
        val sha256: String?,
    )

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class UpToDate(val checkedAt: Long) : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val progress: Float) : State
        data object Installing : State
        data object WaitingUser : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    fun setState(s: State) {
        _state.value = s
    }

    private const val API = "https://api.github.com/repos/"

    /** Última release publicada, ou null se não houver. */
    suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        val conn = (URL(API + BuildConfig.UPDATE_REPO + "/releases/latest").openConnection() as HttpURLConnection).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Fronteira/${BuildConfig.VERSION_NAME}")
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        try {
            val code = conn.responseCode
            if (code == 404) return@withContext null
            if (code != 200) throw IOException("GitHub respondeu HTTP $code")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val assets = json.getJSONArray("assets")
            var apk: JSONObject? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk", ignoreCase = true)) {
                    apk = a
                    break
                }
            }
            val asset = apk ?: return@withContext null
            Release(
                version = tag.removePrefix("v").removePrefix("V"),
                notes = json.optString("body"),
                apkUrl = asset.getString("browser_download_url"),
                apkSize = asset.optLong("size"),
                sha256 = asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        } finally {
            conn.disconnect()
        }
    }

    fun isNewer(remote: String, local: String = BuildConfig.VERSION_NAME): Boolean = compare(remote, local) > 0

    fun compare(a: String, b: String): Int {
        val pa = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** Verificação feita pelo ecrã (mostra o resultado). */
    suspend fun check() {
        _state.value = State.Checking
        _state.value = try {
            val r = fetchLatest()
            if (r != null && isNewer(r.version)) State.Available(r) else State.UpToDate(System.currentTimeMillis())
        } catch (e: Exception) {
            State.Error("Sem ligação ao GitHub (${e.message ?: e.javaClass.simpleName})")
        }
    }

    suspend fun downloadAndInstall(context: Context, release: Release) {
        try {
            val file = download(context, release) { p -> _state.value = State.Downloading(release, p) }
            _state.value = State.Installing
            install(context, file)
        } catch (e: Exception) {
            _state.value = State.Error(e.message ?: "Falha na atualização")
        }
    }

    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "update.apk")
            val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Fronteira/${BuildConfig.VERSION_NAME}")
                connectTimeout = 20_000
                readTimeout = 60_000
            }
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                if (conn.responseCode != 200) throw IOException("Download falhou (HTTP ${conn.responseCode})")
                val total = if (release.apkSize > 0) release.apkSize else conn.contentLengthLong
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            done += n
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256 != null && !hex.equals(release.sha256, ignoreCase = true)) {
                file.delete()
                throw IOException("O ficheiro descarregado está corrompido (SHA-256 não confere)")
            }
            if (!sameSigner(context, file)) {
                file.delete()
                throw IOException("A atualização não está assinada com a mesma chave — instalação cancelada")
            }
            file
        }

    @Suppress("DEPRECATION")
    private fun sameSigner(context: Context, apk: File): Boolean {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = (
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apk.path, flags)
            }
            ) ?: return false
        if (archive.packageName != context.packageName) return false
        val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(context.packageName, flags)
        }
        val a = archive.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        val b = installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        // Se o sistema não devolver assinaturas, deixamos o próprio Android validar na instalação.
        if (a.isNullOrEmpty() || b.isNullOrEmpty()) return true
        return a == b
    }

    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallReceiver::class.java).setPackage(context.packageName)
            val pi = PendingIntent.getBroadcast(
                context, sessionId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pi.intentSender)
        }
    }
}
