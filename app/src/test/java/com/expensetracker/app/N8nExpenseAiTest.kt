package com.expensetracker.app

import com.expensetracker.app.data.remote.BudgetAlertRequestDto
import com.expensetracker.app.data.remote.N8nClient
import com.expensetracker.app.data.remote.N8nException
import com.expensetracker.app.data.remote.N8nExpenseAi
import com.expensetracker.app.data.remote.N8nExpenseNotifier
import com.expensetracker.app.data.remote.SpendingSummaryDto
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class N8nExpenseAiTest {
    private lateinit var server: MockWebServer
    private lateinit var ai: N8nExpenseAi
    private lateinit var notifier: N8nExpenseNotifier

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val api = N8nClient.create(server.url("/").toString(), webhookKey = "secret", debugLogging = false, readTimeoutSeconds = 5)
        ai = N8nExpenseAi(api)
        notifier = N8nExpenseNotifier(api)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(code: Int, body: String) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body))

    @Test
    fun parse_sendsKeyAndMapsFields() = runTest {
        json(200, """{"success":true,"data":{"title":"Lunch at Subway","amount":12.5,"category":"food","date":"2026-12-02","note":""},"error":null}""")
        val parsed = ai.parse("Lunch at Subway 12.50 yesterday", listOf("Food", "Bills"), "2026-12-03")

        assertEquals("Lunch at Subway", parsed.title)
        assertEquals(12.5, parsed.amount!!, 0.0)
        assertEquals("Food", parsed.category) // matched back to the app's own spelling
        assertEquals("2026-12-02", parsed.date)

        val request = server.takeRequest()
        assertEquals("/webhook/expense-tracker/parse", request.path)
        assertEquals("secret", request.getHeader("X-Webhook-Key"))
        val body = request.body.readUtf8()
        assertTrue(body, body.contains("\"today\":\"2026-12-03\"") && body.contains("\"categories\":[\"Food\",\"Bills\"]"))
    }

    @Test
    fun parse_dropsUnknownCategoryAndMissingAmount() = runTest {
        json(200, """{"success":true,"data":{"title":"Thing","amount":null,"category":"Rent","date":null}}""")
        val parsed = ai.parse("thing", listOf("Food"), "2026-12-03")
        assertNull(parsed.amount)
        assertNull(parsed.category)
        assertNull(parsed.date)
    }

    @Test
    fun envelopeErrorBecomesUserMessage() = runTest {
        json(400, """{"success":false,"data":null,"error":{"code":"VALIDATION_ERROR","message":"text is required"}}""")
        val e = expectFailure { ai.parse(" ", listOf("Food"), "2026-12-03") }
        assertEquals(N8nException.Kind.INVALID_REQUEST, e.kind)
        assertEquals("Couldn't read that: text is required.", e.message)
    }

    @Test
    fun wrongWebhookKeyWithNonJsonBody() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("Authorization data is wrong!"))
        val e = expectFailure { ai.chat("hi", emptyList(), summary()) }
        assertEquals(N8nException.Kind.ACCESS_DENIED, e.kind)
        assertTrue(e.message!!.contains("webhookKey"))
    }

    @Test
    fun aiUnavailableIsRetryable() = runTest {
        json(502, """{"success":false,"data":null,"error":{"code":"AI_UNAVAILABLE","message":"down"}}""")
        val e = expectFailure { ai.chat("hi", emptyList(), summary()) }
        assertEquals(N8nException.Kind.SERVER, e.kind)
        assertTrue(e.retryable)
    }

    @Test
    fun garbageBodyIsBadResponse() = runTest {
        json(200, "<html>proxy</html>")
        val e = expectFailure { ai.chat("hi", emptyList(), summary()) }
        assertEquals(N8nException.Kind.BAD_RESPONSE, e.kind)
    }

    @Test
    fun chatReplyIsReturned() = runTest {
        json(200, """{"success":true,"data":{"reply":"Food is your top category."},"error":null}""")
        assertEquals("Food is your top category.", ai.chat("Where did my money go?", emptyList(), summary()))
        assertEquals("/webhook/expense-tracker/chat", server.takeRequest().path)
    }

    @Test
    fun emailFailureFromWorkflow() = runTest {
        json(502, """{"success":false,"data":null,"error":{"code":"EMAIL_FAILED","message":"The alert email could not be sent."}}""")
        val e = expectFailure {
            notifier.sendBudgetAlert(
                BudgetAlertRequestDto("2026-12:1:warning", "me@example.com", "warning", "Food", "🍔", "$", "December 2026", 250.0, 300.0)
            )
        }
        assertEquals("The email couldn't be sent right now. Please try again in a moment.", e.message)
    }

    @Test
    fun offlineIsReported() = runTest {
        server.shutdown()
        val e = expectFailure { ai.chat("hi", emptyList(), summary()) }
        assertEquals(N8nException.Kind.OFFLINE, e.kind)
    }

    private suspend fun expectFailure(block: suspend () -> Unit): N8nException {
        try {
            block()
        } catch (e: N8nException) {
            return e
        }
        fail("Expected N8nException")
        throw AssertionError()
    }

    private fun summary() = SpendingSummaryDto("$", "2026-12-03", "December 2026", 10.0, "November 2026", 0.0, emptyList(), emptyList(), emptyList())
}
