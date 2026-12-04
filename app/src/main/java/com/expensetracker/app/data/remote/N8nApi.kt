package com.expensetracker.app.data.remote

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * The four n8n webhooks. Paths are relative to the base URL (which must end in "/"),
 * e.g. http://10.0.2.2:5678/ -> http://10.0.2.2:5678/webhook/expense-tracker/parse.
 * A non-2xx answer makes Retrofit throw HttpException; [n8nCall] turns that into an [N8nException].
 */
interface N8nApi {
    /** Workflow A: free text -> expense fields. */
    @POST("webhook/expense-tracker/parse")
    suspend fun parseExpense(@Body body: ParseRequestDto): ApiEnvelope<ParseDataDto>

    /** Workflow B: question about the user's spending. */
    @POST("webhook/expense-tracker/chat")
    suspend fun chat(@Body body: ChatRequestDto): ApiEnvelope<ChatDataDto>

    /** Workflow C: emails a monthly report. */
    @POST("webhook/expense-tracker/monthly-report")
    suspend fun sendMonthlyReport(@Body body: MonthlyReportRequestDto): ApiEnvelope<StatusDataDto>

    /** Workflow D: emails one budget alert (n8n ignores repeats of the same alertId). */
    @POST("webhook/expense-tracker/budget-alert")
    suspend fun sendBudgetAlert(@Body body: BudgetAlertRequestDto): ApiEnvelope<StatusDataDto>
}

/**
 * One JSON configuration for every webhook call.
 * - ignoreUnknownKeys: n8n may add fields without breaking old app versions.
 * - explicitNulls = false: null optional fields are left out of requests.
 * - coerceInputValues / isLenient: tolerate a null for a defaulted field or a number sent as a string.
 */
@OptIn(ExperimentalSerializationApi::class)
val N8nJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    coerceInputValues = true
    isLenient = true
}
