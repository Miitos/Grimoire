// Suite kit: the master copy is in Synchrotron (app/src/main/java/app/synchrotron/suite/). Copy it
// unchanged into each app of the suite; only the package line differs.
package app.grimoire.suite

import android.content.Context
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import android.net.Uri
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** [build] is the CI run number, which is also the APK versionCode. */
data class Release(val build: Int, val url: String, val sizeBytes: Long, val sha256: String)

/**
 * Self-update from the rolling `latest` GitHub release of [repo] ("Owner/Name"): its title ends with
 * the build number and it carries one `.apk`. Android only installs an APK signed with the key of the
 * installed app, so a tampered file cannot replace it. [authority] is the app's FileProvider (kept for
 * the suite's signature; installs now go through an install session), which
 * must expose `cache/updates/`.
 */
class SuiteUpdater(private val context: Context, private val repo: String, private val authority: String) {
    private val dir get() = File(context.cacheDir, "updates")

    fun installedBuild(): Int =
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0)).toInt()

    /** The newest published release, or null when there is none yet. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val conn = open("https://api.github.com/repos/$repo/releases/tags/latest")
        try {
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode == 404) return@withContext null
            if (conn.responseCode != 200) throw IOException("GitHub a répondu ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val build = Regex("(\\d+)\\s*$").find(json.optString("name").trim())?.groupValues?.get(1)?.toIntOrNull()
                ?: throw IOException("Numéro de build introuvable dans « ${json.optString("name")} »")
            val assets = json.optJSONArray("assets") ?: return@withContext null
            (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }?.let {
                val digest = it.optString("digest")
                Release(build, it.getString("browser_download_url"), it.optLong("size"),
                    if (digest.startsWith("sha256:")) digest.removePrefix("sha256:").lowercase() else "")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Downloads [release] into the cache, checks it and returns the APK. [onProgress] gets 0..1. */
    suspend fun download(release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "update-${release.build}.apk.part")
        val target = File(dir, "update-${release.build}.apk")
        val sha = MessageDigest.getInstance("SHA-256")
        val conn = open(release.url)
        try {
            if (conn.responseCode != 200) throw IOException("Téléchargement impossible (HTTP ${conn.responseCode})")
            val total = (conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes).coerceAtLeast(1)
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        sha.update(buffer, 0, n)
                        done += n
                        ensureActive()
                        onProgress((done.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            conn.disconnect()
        }
        try {
            if (release.sizeBytes > 0 && part.length() != release.sizeBytes) throw IOException("Téléchargement incomplet")
            val hex = sha.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256.isNotEmpty() && hex != release.sha256) throw IOException("Le fichier ne correspond pas à l'empreinte publiée")
            if (!part.renameTo(target)) throw IOException("Impossible d'enregistrer la mise à jour")
            val archive = context.packageManager.getPackageArchiveInfo(target.path, 0)
            if (archive?.packageName != context.packageName) throw IOException("Ce fichier n'est pas une version de l'application")
        } catch (e: Exception) {
            part.delete()
            target.delete()
            throw e
        }
        target
    }

    /** Deletes downloads that are installed by now (or unfinished). Call when the app starts. */
    fun cleanup() {
        val installed = installedBuild()
        dir.listFiles()?.forEach { f ->
            val build = Regex("^update-(\\d+)\\.apk$").find(f.name)?.groupValues?.get(1)?.toIntOrNull()
            if (build == null || build <= installed) f.delete()
        }
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Android's "install unknown apps" switch for this app. */
    fun openInstallPermission() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Installs [apk] through an Android install session: the whole file is copied into the session
     * first, then Android asks the user to confirm ([InstallResultReceiver] opens that screen).
     * Unlike handing Android a link to the file, nothing is read from this app while it installs:
     * readers like the Boox freeze an app in the background, which left the install hanging.
     * The copy runs off the main thread; [onError] gets a message on the main thread.
     */
    fun install(apk: File, onError: (String) -> Unit = {}) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            try {
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    setSize(apk.length())
                }
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    session.openWrite("update.apk", 0, apk.length()).use { out ->
                        apk.inputStream().use { it.copyTo(out, 64 * 1024) }
                        session.fsync(out)
                    }
                    val result = PendingIntent.getBroadcast(
                        context, id,
                        Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName),
                        // Mutable: Android adds the result to it.
                        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
                    )
                    session.commit(result.intentSender)
                }
            } catch (e: Exception) {
                main.post { onError("Installation impossible : ${e.message ?: e.javaClass.simpleName}") }
            }
        }.start()
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "${context.packageName}/${installedBuild()}")
    }
}

/**
 * Android's answers to an install session: shows its confirmation screen when it asks for one,
 * and tells why when the install failed. On success the app is replaced (and closed) by Android.
 */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit // the user said no
            else -> {
                val why = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Toast.makeText(context, "Mise à jour non installée${if (why.isNotBlank()) " : $why" else ""}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
