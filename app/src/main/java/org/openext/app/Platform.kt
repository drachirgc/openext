package org.openext.app

import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.net.Uri
import android.telecom.CallRedirectionService
import android.telecom.PhoneAccountHandle
import androidx.work.*
import java.util.concurrent.TimeUnit
import android.content.res.Configuration
import java.util.Locale

class ExtensionService : CallRedirectionService() {
    override fun onPlaceCall(handle: Uri, initialPhoneAccount: PhoneAccountHandle, allowInteractiveResponse: Boolean) {
        try {
            val number = AgendaStore.get(applicationContext).destination(handle.schemeSpecificPart.orEmpty())
            if (number == null) placeCallUnmodified() else redirectCall(Uri.fromParts("tel", number, null), initialPhoneAccount, false)
        } catch (_: Exception) { placeCallUnmodified() }
    }
}
class OpenExtApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val work = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("directory_refresh", ExistingPeriodicWorkPolicy.KEEP, work)
    }
}
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result { AgendaStore.get(applicationContext).syncDue(); return Result.success() }
}
object Languages {
    fun selected(c: Context) = c.getSharedPreferences("language", 0).getString("tag", "system") ?: "system"
    fun set(c: Context, tag: String) { c.getSharedPreferences("language", 0).edit().putString("tag", tag).commit() }
    fun wrap(base: Context): Context {
        val tag = selected(base)
        if (tag == "system") return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }
}
