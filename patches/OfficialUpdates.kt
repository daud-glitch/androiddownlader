package com.ddownloader.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

private const val BASE = "https://www.ddownloader.tech"
private const val FEED = "$BASE/updates/android.json"
private const val MAX_APK = 250L * 1024 * 1024
private const val PREF = "official_updates"

internal data class OfficialRelease(val name: String, val code: Long, val hash: String, val size: Long, val notes: String) {
    val url get() = "$BASE/files/android/v$name/DDownloader-v$name.apk"
}

internal object OfficialUpdates {
    @Suppress("DEPRECATION")
    private fun installed(c: Context): PackageInfo =
        c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES)
    @Suppress("DEPRECATION")
    private fun code(p: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    @Suppress("DEPRECATION")
    private fun certificates(p: PackageInfo): List<ByteArray> =
        p.signatures?.map { it.toByteArray() }.orEmpty()

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun connection(url: String): HttpsURLConnection {
        require(url.startsWith("$BASE/"))
        return (URL(url).openConnection() as HttpsURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15000
            readTimeout = 20000
            useCaches = false
        }
    }
    private fun small(url: String, limit: Int): ByteArray {
        val con = connection(url)
        try {
            check(con.responseCode == 200) { "Update service unavailable" }
            return con.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val b = ByteArray(4096)
                while (true) {
                    val n = input.read(b)
                    if (n < 0) break
                    check(output.size() + n <= limit) { "Update information too large" }
                    output.write(b, 0, n)
                }
                output.toByteArray()
            }
        } finally { con.disconnect() }
    }

    fun rememberPending(c: Context, release: OfficialRelease) {
        prefs(c).edit()
            .putLong("pending_code", release.code)
            .putString("pending_name", release.name)
            .putString("pending_hash", release.hash)
            .putLong("pending_size", release.size)
            .putString("pending_notes", release.notes)
            .apply()
    }

    fun clearPending(c: Context) {
        prefs(c).edit()
            .remove("pending_code")
            .remove("pending_name")
            .remove("pending_hash")
            .remove("pending_size")
            .remove("pending_notes")
            .apply()
    }

    fun pending(c: Context): OfficialRelease? {
        val p = prefs(c)
        val code = p.getLong("pending_code", 0)
        val name = p.getString("pending_name", null) ?: return null
        val hash = p.getString("pending_hash", null) ?: return null
        val size = p.getLong("pending_size", 0)
        if (code <= 0L || size <= 0L || !hash.matches(Regex("[a-f0-9]{64}"))) return null
        if (code <= code(installed(c))) {
            clearPending(c)
            return null
        }
        return OfficialRelease(name, code, hash, size, p.getString("pending_notes", "").orEmpty())
    }

    fun snooze(c: Context, release: OfficialRelease) {
        prefs(c).edit().putLong("snoozed", release.code).apply()
    }

    fun isSnoozed(c: Context, release: OfficialRelease): Boolean =
        prefs(c).getLong("snoozed", 0) >= release.code

    suspend fun check(c: Context): OfficialRelease? = withContext(Dispatchers.IO) {
        val raw = small(FEED, 32768)
        val signature = Base64.decode(String(small("$FEED.sig", 8192), Charsets.US_ASCII).trim(), Base64.DEFAULT)
        val current = installed(c)
        val valid = certificates(current).any { bytes ->
            runCatching {
                val key = CertificateFactory.getInstance("X.509")
                    .generateCertificate(bytes.inputStream()).publicKey
                val algorithm = when (key.algorithm) {
                    "RSA" -> "SHA256withRSA"
                    "EC" -> "SHA256withECDSA"
                    else -> error("Unsupported release key")
                }
                Signature.getInstance(algorithm).run { initVerify(key); update(raw); verify(signature) }
            }.getOrDefault(false)
        }
        check(valid) { "Update signature could not be verified" }
        val json = JSONObject(String(raw, Charsets.UTF_8))
        val name = json.getString("version")
        val next = json.getLong("versionCode")
        val hash = json.getString("sha256").lowercase()
        val size = json.getLong("size")
        require(name.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")))
        require(hash.matches(Regex("[a-f0-9]{64}")) && size in 1L..MAX_APK)
        require(json.getString("package") == c.packageName)
        if (next <= code(current)) {
            clearPending(c)
            null
        } else {
            val release = OfficialRelease(name, next, hash, size, json.optString("changelog").take(3000))
            rememberPending(c, release)
            release
        }
    }

    @Suppress("DEPRECATION")
    suspend fun download(c: Context, release: OfficialRelease, progress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(c.cacheDir, "official-updates").apply { mkdirs() }
            val partial = File(dir, "update.part.apk")
            val ready = File(dir, "DDownloader.apk")
            partial.delete()
            ready.delete()
            val con = connection(release.url)
            try {
                check(con.responseCode == 200) { "Download unavailable" }
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                con.inputStream.use { input ->
                    partial.outputStream().use { output ->
                        val b = ByteArray(65536)
                        while (true) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            val n = input.read(b)
                            if (n < 0) break
                            total += n
                            check(total <= release.size) { "Unexpected update size" }
                            digest.update(b, 0, n)
                            output.write(b, 0, n)
                            val pct = (total * 100 / release.size).toInt()
                            withContext(Dispatchers.Main) { progress(pct) }
                        }
                    }
                }
                check(total == release.size) { "Incomplete update" }
                val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                check(hash == release.hash) { "Update checksum mismatch" }
                val archive = c.packageManager.getPackageArchiveInfo(partial.absolutePath, PackageManager.GET_SIGNATURES)
                    ?: error("Invalid update package")
                val current = installed(c)
                val old = certificates(current).map { Base64.encodeToString(it, Base64.NO_WRAP) }.toSet()
                val new = certificates(archive).map { Base64.encodeToString(it, Base64.NO_WRAP) }.toSet()
                check(archive.packageName == c.packageName && code(archive) == release.code &&
                    release.code > code(current) && old.isNotEmpty() && old == new) { "Update identity mismatch" }
                check(partial.renameTo(ready)) { "Could not save update" }
                ready
            } finally { con.disconnect(); partial.delete() }
        }

    fun install(c: Context, file: File) {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".officialupdates", file)
        c.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun schedule(c: Context) {
        val manager = WorkManager.getInstance(c.applicationContext)
        if (!prefs(c).getBoolean("automatic", true)) {
            manager.cancelUniqueWork("dd-official-periodic")
            manager.cancelUniqueWork("dd-official-start")
            return
        }
        val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        manager.enqueueUniquePeriodicWork("dd-official-periodic", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<OfficialUpdateWorker>(6, TimeUnit.HOURS).setConstraints(network).build())
        // REPLACE so every cold start re-checks instead of keeping a stale one-time job.
        manager.enqueueUniqueWork("dd-official-start", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<OfficialUpdateWorker>().setConstraints(network).build())
    }
}

class OfficialUpdateFileProvider : FileProvider()

class OfficialUpdateWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        val c = applicationContext
        val prefs = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("automatic", true)) return Result.success()
        val release = try { OfficialUpdates.check(c) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { return Result.retry() } ?: return Result.success()
        // Always remember for the in-app startup dialog, even when notifications are blocked.
        OfficialUpdates.rememberPending(c, release)
        if (prefs.getLong("notified", 0) >= release.code) return Result.success()
        val manager = c.getSystemService(NotificationManager::class.java)
        val canNotify = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        if (canNotify) {
            val channel = "dd_official_updates"
            manager.createNotificationChannel(NotificationChannel(channel, "Software updates", NotificationManager.IMPORTANCE_HIGH))
            val open = PendingIntent.getActivity(c, 9260, Intent(c, MainActivity::class.java).putExtra("dd_open_update", true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            manager.notify(9260, Notification.Builder(c, channel)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("DDownloader " + release.name + " is available")
                .setContentText("Tap to update now.")
                .setContentIntent(open).setAutoCancel(true).build())
            prefs.edit().putLong("notified", release.code).apply()
        }
        return Result.success()
    }
}

@Composable internal fun OfficialUpdateStartupHost() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var offer by remember { mutableStateOf<OfficialRelease?>(null) }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf("") }
    var ready by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        // Prefer a fresh network check; fall back to any remembered pending update.
        val found = runCatching { OfficialUpdates.check(c) }.getOrNull() ?: OfficialUpdates.pending(c)
        if (found != null && !OfficialUpdates.isSnoozed(c, found)) {
            offer = found
            visible = true
        }
    }

    if (visible) {
        offer?.let { item ->
            AlertDialog(
                onDismissRequest = {
                    OfficialUpdates.snooze(c, item)
                    visible = false
                },
                title = { Text("Update available") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DDownloader " + item.name + " is ready to install.")
                        if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodySmall)
                        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                        if (progress >= 0) {
                            LinearProgressIndicator(progress = { (progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            Text("Downloaded $progress%", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !busy, onClick = {
                        if (ready != null) {
                            runCatching { OfficialUpdates.install(c, ready!!) }
                                .onFailure { status = "Installation could not open." }
                        } else {
                            busy = true
                            progress = 0
                            status = "Downloading update…"
                            scope.launch {
                                try {
                                    ready = OfficialUpdates.download(c, item) { progress = it }
                                    status = "Verified. Tap Install to continue."
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    status = "Update download failed. Try again."
                                    progress = -1
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }) { Text(if (ready == null) "Update now" else "Install") }
                },
                dismissButton = {
                    TextButton(enabled = !busy, onClick = {
                        OfficialUpdates.snooze(c, item)
                        visible = false
                    }) { Text("Later") }
                }
            )
        }
    }
}

@Composable internal fun OfficialUpdatePanel() {
    val c = LocalContext.current
    val prefs = remember { c.getSharedPreferences(PREF, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(prefs.getBoolean("automatic", true)) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<OfficialRelease?>(null) }
    var ready by remember { mutableStateOf<File?>(null) }
    var progress by remember { mutableIntStateOf(-1) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Automatic update notifications", Modifier.weight(1f))
        Switch(auto, { auto = it; prefs.edit().putBoolean("automatic", it).apply(); OfficialUpdates.schedule(c) })
    }
    Text("When an update is found, DDownloader shows a prompt at startup and can also send a notification.", style = MaterialTheme.typography.bodySmall)
    Button(enabled = !busy, onClick = {
        busy = true; status = "Checking for updates…"; release = null; ready = null; progress = -1
        scope.launch {
            try {
                release = OfficialUpdates.check(c)
                status = if (release == null) "You have the latest version." else "Update available"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { status = "Could not verify the official update. Try again later." }
            finally { busy = false }
        }
    }) { Text("Check for updates") }
    if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
    release?.let { item ->
        Text("DDownloader " + item.name, style = MaterialTheme.typography.titleMedium)
        Text(item.notes, style = MaterialTheme.typography.bodySmall)
        if (progress >= 0) Text("Downloaded $progress%")
        Button(enabled = !busy, onClick = {
            if (ready != null) {
                runCatching { OfficialUpdates.install(c, ready!!) }.onFailure { status = "Installation could not open." }
            } else {
                busy = true; progress = 0
                scope.launch {
                    try {
                        ready = OfficialUpdates.download(c, item) { progress = it }
                        status = "Verified update ready to install."
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { status = "Update download or verification failed."; progress = -1 }
                    finally { busy = false }
                }
            }
        }) { Text(if (ready == null) "Download update" else "Install verified update") }
    }
}
