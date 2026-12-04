package com.expensetracker.app.data.remote

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Adds the shared webhook key that n8n's Header Auth credential checks. */
internal class WebhookKeyInterceptor(private val webhookKey: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder().apply {
            if (webhookKey.isNotBlank()) header("X-Webhook-Key", webhookKey)
        }.build()
        return chain.proceed(request)
    }
}

object N8nClient {

    /** [baseUrl] may be given with or without a trailing slash. */
    fun create(
        baseUrl: String,
        webhookKey: String,
        debugLogging: Boolean,
        /** How long to wait for an answer. A local Ollama model can need well over a minute. */
        readTimeoutSeconds: Long = 60,
    ): N8nApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(readTimeoutSeconds + 15, TimeUnit.SECONDS)
            .addInterceptor(WebhookKeyInterceptor(webhookKey))
            .apply {
                if (debugLogging) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BODY
                            redactHeader("X-Webhook-Key")
                        },
                    )
                }
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(client)
            .addConverterFactory(N8nJson.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
            .create(N8nApi::class.java)
    }
}
