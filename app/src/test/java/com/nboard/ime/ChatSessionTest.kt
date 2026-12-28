package com.nboard.ime

import org.junit.Assert.*
import org.junit.Test

class ChatSessionTest {
    @Test fun registrationRequiresTheIssuedIdAndBoundState() {
        assertEquals("registered", callbackClient("abc", "abc", "registered", null))
        assertEquals("registered", callbackClient("abc", "abc", null, "registered"))
        for (invalid in listOf(
            { callbackClient("abc", null, "issued", null) },
            { callbackClient("abc", "bad", "issued", null) },
            { callbackClient("abc", "abc", "dynamic_agent_client", null) },
            { callbackClient("abc", "abc", null, null) },
            { callbackClient("abc", "abc", "other", "registered") }
        )) assertTrue(runCatching(invalid).isFailure)
    }

    @Test fun onlyCompletedResponsesCanReplaceText() {
        fun parse(end: String): String {
            val lines = listOf(
                "event: response.output_text.delta",
                """data: {"type":"response.output_text.delta","delta":"Bon"}""",
                "",
                """data: {"type":"response.output_text.delta","delta":"jour"}""",
                end
            ).iterator()
            return responseText { if (lines.hasNext()) lines.next() else null }
        }
        assertEquals("Bonjour", parse("""data: {"type":"response.completed"}"""))
        assertTrue(runCatching { parse("""data: {"type":"response.failed"}""") }.isFailure)
        assertTrue(runCatching { parse("") }.isFailure)
    }
}
