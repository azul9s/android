package com.example.data.remote

import com.example.model.PcProfile
import com.example.model.PcTelemetrySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class PcTelemetryClient {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
        .writeTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    suspend fun fetchTelemetry(profile: PcProfile): Result<PcTelemetrySnapshot> =
        withContext(Dispatchers.IO) {
            val targetUrl = profile.buildUrl()
            try {
                val startNs = System.nanoTime()
                val request = Request.Builder()
                    .url(targetUrl)
                    .header("Accept", "application/json")
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("Sunucu HTTP ${response.code} hatası döndürdü ($targetUrl)")
                        )
                    }
                    val bodyString = response.body?.string().orEmpty()
                    val snapshot = TelemetryParser.parse(
                        rawJson = bodyString,
                        protocol = profile.protocol,
                        fallbackHostname = profile.name.ifBlank { profile.host },
                        latencyMs = latencyMs,
                    )
                    Result.success(snapshot)
                }
            } catch (e: UnknownHostException) {
                Result.failure(IOException("Ana bilgisayar bulunamadı: ${profile.host}"))
            } catch (e: SocketTimeoutException) {
                Result.failure(IOException("Bağlantı zaman aşımına uğradı (${profile.host}:${profile.port})"))
            } catch (e: ConnectException) {
                Result.failure(
                    IOException(
                        "Bilgisayara bağlanılamadı (${profile.host}:${profile.port}). PC ajanının açık ve aynı Wi-Fi ağında olduğundan emin olun."
                    )
                )
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "Bilinmeyen bağlantı hatası"))
            }
        }
}
