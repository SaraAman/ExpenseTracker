package com.expensetracker.app.data.remote

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

/** Anything that stops an n8n call from succeeding. [message] is written for the user and can be shown as is. */
class N8nException(
    val kind: Kind,
    message: String,
    /** Whether pressing Retry can plausibly help. */
    val retryable: Boolean,
    /** For logs only. */
    val httpStatus: Int? = null,
    val backendCode: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    enum class Kind { OFFLINE, TIMEOUT, ACCESS_DENIED, INVALID_REQUEST, RATE_LIMITED, SERVER, BAD_RESPONSE }
}

/**
 * Turns every way a webhook call can fail into an [N8nException]. Pure Kotlin apart from logging,
 * so it is unit-tested without a device.
 */
object N8nErrors {

    /** User-facing sentences for one feature, so a failed report doesn't talk about "the assistant". */
    class Wording(
        val feature: String,
        val offline: String,
        val timeout: String,
        val accessDenied: String,
        val server: String,
        val badResponse: String,
        /** Called for 400/422. [detail] is the server's short message, or null. */
        val invalid: (detail: String?) -> String,
    )

    val PARSE = Wording(
        feature = "parse",
        offline = "Couldn't reach the AI. Check your connection and try again.",
        timeout = "The AI is taking too long. Try again, or fill the form in yourself.",
        accessDenied = "The AI couldn't verify this app. Check n8n.webhookKey in local.properties.",
        server = "The AI is temporarily unavailable. Please try again.",
        badResponse = "The AI sent an unexpected reply. Please try again.",
        invalid = { d -> if (d != null) "Couldn't read that: ${d.trimEnd('.')}." else "Couldn't read that. Try rephrasing." },
    )

    val CHAT = Wording(
        feature = "chat",
        offline = "I couldn't reach the assistant. Check your connection and try again.",
        timeout = "The assistant is taking too long to answer. Please try again.",
        accessDenied = "The assistant couldn't verify this app. Check n8n.webhookKey in local.properties.",
        server = "The assistant is temporarily unavailable. Please try again in a moment.",
        badResponse = "I got an unexpected reply from the assistant. Please try again.",
        invalid = { d -> if (d != null) "That message couldn't be sent: ${d.trimEnd('.')}." else "That message couldn't be sent." },
    )

    val EMAIL = Wording(
        feature = "email",
        offline = "You appear to be offline. Check your connection and try again.",
        timeout = "The request is taking too long. Please try again.",
        accessDenied = "n8n refused the request. Check the webhook key and the allowed email list.",
        server = "The email couldn't be sent right now. Please try again in a moment.",
        badResponse = "n8n sent an unexpected reply. Please try again.",
        invalid = { d -> if (d != null) "Please check your details: ${d.trimEnd('.')}." else "Please check your details and try again." },
    )

    /** A non-2xx response. [body] is an envelope for workflow errors but may be anything (n8n's own 403 page). */
    fun fromHttp(status: Int, body: String?, w: Wording): N8nException {
        val error = parseEnvelopeError(body)
        return fromCode(status, error?.code, error?.message, w)
    }

    /** A 2xx response whose envelope said `success: false`. */
    fun fromEnvelope(error: ApiError?, w: Wording): N8nException = fromCode(null, error?.code, error?.message, w)

    fun fromThrowable(t: Throwable, w: Wording): N8nException = when (t) {
        is N8nException -> t
        is InterruptedIOException -> N8nException(N8nException.Kind.TIMEOUT, w.timeout, true, cause = t)
        is IOException -> N8nException(N8nException.Kind.OFFLINE, w.offline, true, cause = t)
        // The server answered, but not in the expected shape.
        is SerializationException, is IllegalArgumentException -> badResponse(w, t)
        else -> N8nException(N8nException.Kind.SERVER, w.server, true, cause = t)
    }

    fun badResponse(w: Wording, cause: Throwable? = null): N8nException =
        N8nException(N8nException.Kind.BAD_RESPONSE, w.badResponse, true, cause = cause)

    private fun fromCode(status: Int?, code: String?, serverMessage: String?, w: Wording): N8nException {
        val kind = when {
            code == "FORBIDDEN" || status == 401 || status == 403 -> N8nException.Kind.ACCESS_DENIED
            code == "VALIDATION_ERROR" || status == 400 || status == 422 -> N8nException.Kind.INVALID_REQUEST
            status == 429 -> N8nException.Kind.RATE_LIMITED
            else -> N8nException.Kind.SERVER
        }
        return when (kind) {
            N8nException.Kind.ACCESS_DENIED -> N8nException(kind, w.accessDenied, false, status, code)
            N8nException.Kind.INVALID_REQUEST -> {
                val detail = serverMessage?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_DETAIL }
                N8nException(kind, w.invalid(detail), false, status, code)
            }
            N8nException.Kind.RATE_LIMITED ->
                N8nException(kind, "Too many requests. Wait a moment and try again.", true, status, code)
            else -> N8nException(kind, w.server, true, status, code)
        }
    }

    /** Null when the body is empty, not JSON, or not an envelope. */
    private fun parseEnvelopeError(body: String?): ApiError? {
        if (body.isNullOrBlank()) return null
        return try {
            N8nJson.decodeFromString<ApiEnvelope<JsonElement>>(body).error
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private const val MAX_DETAIL = 200
}

/**
 * Runs one webhook call and returns the envelope's `data`, or throws an [N8nException]
 * with a user-facing message. Cancellation passes through untouched.
 */
internal suspend fun <T> n8nCall(w: N8nErrors.Wording, block: suspend () -> ApiEnvelope<T>): T {
    val envelope = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val body = try { e.response()?.errorBody()?.string() } catch (ignored: Exception) { null }
        throw N8nErrors.fromHttp(e.code(), body, w).also { log(w, it) }
    } catch (e: Exception) {
        throw N8nErrors.fromThrowable(e, w).also { log(w, it) }
    }
    if (!envelope.success) throw N8nErrors.fromEnvelope(envelope.error, w).also { log(w, it) }
    return envelope.data ?: throw N8nErrors.badResponse(w).also { log(w, it) }
}

private fun log(w: N8nErrors.Wording, e: N8nException) {
    try {
        Log.w("N8n", "${w.feature} failed: kind=${e.kind} http=${e.httpStatus} code=${e.backendCode}", e.cause)
    } catch (ignored: RuntimeException) {
        // android.util.Log is not available in plain JVM unit tests.
    }
}
