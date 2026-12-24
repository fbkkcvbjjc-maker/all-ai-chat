package com.allai.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object Api {

    suspend fun ask(agent: Agent, history: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        when (agent.kind) {
            "anthropic" -> callAnthropic(agent, history)
            "gemini" -> callGemini(agent, history)
            else -> callOpenAi(agent, history)
        }
    }

    private fun post(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 30000
        c.readTimeout = 180000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        OutputStreamWriter(c.outputStream, "UTF-8").use { it.write(body) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it, "UTF-8")).readText() } ?: ""
        if (code !in 200..299) throw RuntimeException("خطأ $code: " + text.take(240))
        return text
    }

    private fun callOpenAi(agent: Agent, history: List<Pair<String, String>>): String {
        val url = agent.baseUrl.trimEnd('/') + "/chat/completions"
        val messages = JSONArray()
        if (agent.system.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", agent.system))
        }
        history.forEach { (role, text) ->
            messages.put(
                JSONObject()
                    .put("role", if (role == "assistant") "assistant" else "user")
                    .put("content", text)
            )
        }
        val body = JSONObject().put("model", agent.model).put("messages", messages)
        val headers = if (agent.apiKey.isNotBlank()) mapOf("Authorization" to "Bearer " + agent.apiKey) else emptyMap()
        val res = post(url, headers, body.toString())
        return JSONObject(res).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content").trim()
    }

    private fun callAnthropic(agent: Agent, history: List<Pair<String, String>>): String {
        val base = agent.baseUrl.trimEnd('/')
        val url = if (base.endsWith("/v1")) base + "/messages" else base + "/v1/messages"
        val messages = JSONArray()
        history.forEach { (role, text) ->
            messages.put(
                JSONObject()
                    .put("role", if (role == "assistant") "assistant" else "user")
                    .put("content", text)
            )
        }
        val body = JSONObject()
            .put("model", agent.model)
            .put("max_tokens", 1500)
            .put("messages", messages)
        if (agent.system.isNotBlank()) body.put("system", agent.system)
        val res = post(
            url,
            mapOf("x-api-key" to agent.apiKey, "anthropic-version" to "2023-06-01"),
            body.toString()
        )
        val content = JSONObject(res).getJSONArray("content")
        val sb = StringBuilder()
        for (i in 0 until content.length()) {
            val part = content.getJSONObject(i)
            if (part.optString("type") == "text") sb.append(part.optString("text"))
        }
        return sb.toString().trim()
    }

    private fun callGemini(agent: Agent, history: List<Pair<String, String>>): String {
        val base = agent.baseUrl.trimEnd('/')
        val url = base + "/models/" + agent.model + ":generateContent?key=" + agent.apiKey
        val contents = JSONArray()
        history.forEach { (role, text) ->
            contents.put(
                JSONObject()
                    .put("role", if (role == "assistant") "model" else "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }
        val body = JSONObject().put("contents", contents)
        if (agent.system.isNotBlank()) {
            body.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", agent.system)))
            )
        }
        val res = post(url, emptyMap(), body.toString())
        val root = JSONObject(res)
        val cands = root.optJSONArray("candidates")
            ?: run {
                val msg = root.optJSONObject("error")?.optString("message")
                throw RuntimeException(msg ?: "رد غير متوقع من Gemini")
            }
        val parts = cands.getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString().trim()
    }
}
