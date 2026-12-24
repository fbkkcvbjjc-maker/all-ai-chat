package com.allai.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AgentStore(context: Context) {

    private val prefs = context.getSharedPreferences("agents", Context.MODE_PRIVATE)

    fun newId(): String = UUID.randomUUID().toString()

    fun load(): List<Agent> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<Agent>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Agent(
                        id = o.optString("id", newId()),
                        name = o.optString("name"),
                        kind = o.optString("kind", "openai"),
                        baseUrl = o.optString("baseUrl"),
                        apiKey = o.optString("apiKey"),
                        model = o.optString("model"),
                        system = o.optString("system"),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(list: List<Agent>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("name", a.name)
                    .put("kind", a.kind)
                    .put("baseUrl", a.baseUrl)
                    .put("apiKey", a.apiKey)
                    .put("model", a.model)
                    .put("system", a.system)
                    .put("enabled", a.enabled)
            )
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }
}
