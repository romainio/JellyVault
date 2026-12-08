package tv.jellyvault.app.util

import android.content.Context
import com.google.auto.service.AutoService
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.acra.config.CoreConfiguration
import org.acra.data.CrashReportData
import org.acra.sender.ReportSender
import org.acra.sender.ReportSenderException
import org.acra.sender.ReportSenderFactory
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.extensions.clientLogApi
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.json.JSONObject
import timber.log.Timber
import tv.jellyvault.app.data.ServerRepository
import tv.jellyvault.app.services.hilt.AppModule
import tv.jellyvault.app.services.hilt.DeviceModule
import java.util.Date

/**
 * Sends a crash report to the current server
 */
@AutoService(ReportSenderFactory::class)
class CrashReportSenderFactory : ReportSenderFactory {
    override fun create(
        context: Context,
        config: CoreConfiguration,
    ): ReportSender = CrashReportSender()

    override fun enabled(config: CoreConfiguration): Boolean = true
}

class CrashReportSender : ReportSender {
    override fun send(
        context: Context,
        errorContent: CrashReportData,
    ) {
        Timber.v("Attempting to send crash report")
        val prefs = ServerRepository.getServerSharedPreferences(context)
        val serverUrl = prefs.getString(ServerRepository.SERVER_URL_KEY, null)
        val accessToken = prefs.getString(ServerRepository.ACCESS_TOKEN_KEY, null)
        if (serverUrl != null && accessToken != null) {
            try {
                val okHttpClient =
                    OkHttpClient
                        .Builder()
                        .build()
                val okHttpFactory = OkHttpFactory(okHttpClient)
                val api =
                    createJellyfin {
                        this.context = context
                        clientInfo = AppModule.clientInfo(context)
                        deviceInfo = DeviceModule.deviceInfo(context)
                        apiClientFactory = okHttpFactory
                        socketConnectionFactory = okHttpFactory
                        minimumServerVersion = Jellyfin.minimumVersion
                    }.createApi(baseUrl = serverUrl, accessToken = accessToken)

                val obj = JSONObject()
                for ((key, value) in errorContent.toMap()) {
                    obj.put(key, value)
                }
                val jsonStr = obj.toString(2)
                runBlocking {
                    val filename =
                        api.clientLogApi
                            .logFile(
                                """
                                ---
                                Date: ${Date()}
                                ---

                                """.trimIndent() + jsonStr,
                            ).content.fileName
                    Timber.i("Sent crash report to the server, filename=$filename")
                }
            } catch (ex: Exception) {
                throw ReportSenderException("Exception while sending crash report", ex)
            }
        } else {
            throw ReportSenderException("Could not find valid server and/or credentials to use")
        }
    }
}
