package com.octopmobile.app.data.remote

import com.octopmobile.app.data.remote.dto.RouterRoleDto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RouterRosterApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: OctopApi

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        api = OctopApi(
            server.url("/").toString(),
            OkHttpClient(),
            Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true },
        )
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun teamRoster_readsRoleCardsWithTools() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"roles":[{"role_key":"research","agent_id":"JETA0K","display_name":"调研专家",
                    "mcp_servers":["stock-market"],"mcp_tools":{"stock-market":["get_a_share_quotes"]}}]}""",
                ),
        )

        val result = api.routerTeamRoster("AGT-HOME")

        assertTrue(result is ApiResult.Ok)
        val role = (result as ApiResult.Ok).value.roles.single()
        assertEquals("research", role.roleKey)
        assertEquals("JETA0K", role.agentId)
        assertEquals(listOf("get_a_share_quotes"), role.mcpTools["stock-market"])
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/agents/AGT-HOME/router/team-roster", request.path)
    }

    @Test
    fun updateTeamRoster_putsFullCardsIncludingReadOnlyTools() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"roles":[]}"""),
        )

        api.updateRouterTeamRoster(
            agentId = "AGT-HOME",
            roles = listOf(
                RouterRoleDto(
                    roleKey = "analysis",
                    agentId = "MPZTN8",
                    displayName = "分析专家",
                    mcpServers = listOf("antv-chart"),
                    mcpTools = mapOf("antv-chart" to listOf("generate_line_chart")),
                ),
            ),
        )

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/agents/AGT-HOME/router/team-roster", request.path)
        val role = Json.parseToJsonElement(request.body.readUtf8())
            .jsonObject["roles"]!!
            .jsonArray
            .single()
            .jsonObject
        assertEquals("analysis", role["role_key"]!!.jsonPrimitive.content)
        assertEquals("MPZTN8", role["agent_id"]!!.jsonPrimitive.content)
        assertEquals(
            "generate_line_chart",
            role["mcp_tools"]!!.jsonObject["antv-chart"]!!.jsonArray.single().jsonPrimitive.content,
        )
    }
}
