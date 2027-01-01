package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters

internal object OfficialUpdates {
    fun schedule(c: Context) {
        val manager = WorkManager.getInstance(c.applicationContext)
        manager.cancelUniqueWork("dd-official-periodic")
        manager.cancelUniqueWork("dd-official-start")
    }
}

// Existing persisted website update jobs may survive an upgrade. Never fetch APKs.
class OfficialUpdateWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = Result.success()
}
@Composable internal fun OfficialUpdateStartupHost() {}
@Composable internal fun OfficialUpdatePanel() {
    val c=LocalContext.current
    Text("Updates are managed by Google Play.")
    Button(onClick={
        val market=Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+c.packageName))
        runCatching { c.startActivity(market) }.onFailure {
            runCatching { c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+c.packageName))) }
        }
    }) { Text("Check for updates on Google Play") }
}
