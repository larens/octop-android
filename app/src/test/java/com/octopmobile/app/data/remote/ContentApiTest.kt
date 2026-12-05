package com.octopmobile.app.data.remote

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContentApiTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun usageSummaryReadsTotalsAndBuckets() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                assertEquals("/api/usage/summary?window=last_7d&granularity=by_day", request.path)
                return jsonResponse(
                    """
                    {
                      "window":"last_7d",
                      "granularity":"by_day",
                      "range_start":1795838197,
                      "range_end":1796442998,
                      "input_tokens":27500895,
                      "output_tokens":256893,
                      "total_tokens":27757788,
                      "turns":186,
                      "cache_hit_percent":73,
                      "buckets":[
                        {"key":"2026-12-05","label":"2026-12-05","total_tokens":1294575,"turns":11}
                      ]
                    }
                    """.trimIndent(),
                )
            }
        }

        val result = api().usageSummary("last_7d", "by_day")

        assertTrue(result is ApiResult.Ok)
        val summary = (result as ApiResult.Ok).value
        assertEquals(27_757_788L, summary.totalTokens)
        assertEquals(186, summary.turns)
        assertEquals(73, summary.cacheHitPercent)
        assertEquals("2026-12-05", summary.buckets.single().key)
    }

    @Test
    fun knowledgeBaseAndDocumentsReadServerShape() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path == "/api/knowledge-bases" -> jsonResponse(
                    """
                    [{
                      "id":"G2PDXP","pk":2,"knowledge_base_id":"G2PDXP",
                      "name":"MITCP","description":"","default_open":true,
                      "shared":false,"doc_count":22,"max_documents":100
                    }]
                    """.trimIndent(),
                )
                request.path == "/api/knowledge-bases/G2PDXP/documents?prefix=%E5%B7%A5%E4%BD%9C%E8%A7%84%E5%88%92" -> jsonResponse(
                    """
                    [{
                      "id":"01M66P9N","document_id":"01M66P9N","kb_id":"G2PDXP",
                      "path":"工作规划/OKR","filename":"OKR","is_dir":true,
                      "content_type":"application/x-directory","byte_size":0,
                      "status":"ready","chunk_count":0,"has_original":false
                    }]
                    """.trimIndent(),
                )
                request.path == "/api/knowledge-bases/G2PDXP/documents/01M66P9N/preview" -> jsonResponse(
                    """{"id":"01M66P9N","filename":"OKR","text":"目标与关键结果"}""",
                )
                else -> MockResponse().setResponseCode(404)
            }
        }

        val client = api()
        val bases = client.knowledgeBases()
        assertTrue(bases is ApiResult.Ok)
        val base = (bases as ApiResult.Ok).value.single()
        assertEquals("G2PDXP", base.baseId)
        assertEquals(22, base.docCount)

        val documents = client.knowledgeDocuments("G2PDXP", "工作规划")
        assertTrue(documents is ApiResult.Ok)
        val folder = (documents as ApiResult.Ok).value.single()
        assertTrue(folder.isDir)
        assertEquals("工作规划/OKR", folder.path)
        assertEquals("01M66P9N", folder.docId)

        val preview = client.knowledgeDocumentPreview("G2PDXP", "01M66P9N")
        assertTrue(preview is ApiResult.Ok)
        assertEquals("目标与关键结果", (preview as ApiResult.Ok).value.text)
    }

    private fun api(): OctopApi = OctopApi(
        baseUrl = server.url("/").toString(),
        client = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
    )

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)
}
