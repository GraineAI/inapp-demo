package ai.graine.demo

import ai.graine.demo.domain.DemoSignIn
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The demo's verified users (domain/DemoSignIn.kt): the ID token comes from the demo sign-in server, for the user who signed in. */
class DemoSignInTest {
    @Test
    fun asksTheDemoSignInServerForTheSignedInUser() = runTest {
        val sent = mutableListOf<Pair<String, String>>()
        val token = DemoSignIn.fetch("https://www.graine.ai/", "pk_test_demo", "user-7") { url, json ->
            sent += url to json
            """{"token":"eyJ.demo.sig","expires_at":"2026-10-27T10:10:00Z","expires_in":600}"""
        }
        assertEquals("eyJ.demo.sig", token)
        assertEquals("https://www.graine.ai/api/demo/identity-token", sent.single().first)
        assertEquals("""{"publishableKey":"pk_test_demo","userId":"user-7"}""", sent.single().second)
    }

    @Test
    fun noTokenWhenTheServerCannotGiveOne() = runTest {
        assertNull(DemoSignIn.fetch("https://www.graine.ai", "pk", "u") { _, _ -> null }, "unreachable")
        assertNull(DemoSignIn.fetch("https://www.graine.ai", "pk", "u") { _, _ -> """{"error":"not set up","code":"not_configured"}""" })
        assertNull(DemoSignIn.tokenOf("not json"))
    }

    @Test
    fun anAgentCopiedToAnotherServerSignsInWhereItsSettingPoints() = runTest {
        val refusal = """{"error":"signs only for agents that name it","code":"not_demo_agent"}"""
        val asked = mutableListOf<String>()
        suspend fun signIn(servers: List<String>, signs: String?): String? {
            asked.clear()
            return DemoSignIn.fetchFirst(servers, "pk", "user-7") { url, _ ->
                asked += url.removeSuffix("/api/demo/identity-token")
                if (signs != null && url.startsWith(signs)) """{"token":"eyJ.demo.sig"}""" else refusal
            }
        }
        val own = "https://agents.example.com"
        val graine = "https://www.graine.ai"

        assertEquals("eyJ.demo.sig", signIn(listOf(own, graine), signs = graine))
        assertEquals(listOf(own, graine), asked, "its own server first")
        assertEquals("eyJ.demo.sig", signIn(listOf(own, graine), signs = own))
        assertEquals(listOf(own), asked, "signed by its own server: nobody else is asked")
        assertNull(signIn(listOf(graine, graine), signs = null))
        assertEquals(listOf(graine), asked, "one server is asked once")
    }
}
