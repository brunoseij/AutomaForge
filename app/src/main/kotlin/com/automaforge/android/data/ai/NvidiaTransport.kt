package com.automaforge.android.data.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object NvidiaTransport {
    @JvmStatic
    fun request(context: Context, responsesBody: JSONObject): JSONObject {
        val messages = JSONArray()
        val input = responsesBody.optJSONArray("input") ?: JSONArray()
        for (i in 0 until input.length()) {
            val message = input.optJSONObject(i) ?: continue
            val role = message.optString("role", "user")
            val content = JSONArray()
            val parts = message.optJSONArray("content") ?: continue
            for (j in 0 until parts.length()) {
                val part = parts.optJSONObject(j) ?: continue
                when (part.optString("type")) {
                    "input_text" -> content.put(
                        JSONObject()
                            .put("type", "text")
                            .put("text", part.optString("text")),
                    )
                    "input_image" -> content.put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put(
                                "url",
                                part.optJSONObject("image_url")?.optString("url").orEmpty(),
                            )),
                    )
                }
            }
            if (content.length() > 0) {
                messages.put(
                    JSONObject()
                        .put("role", role)
                        .put("content", content),
                )
            }
        }

        val chat = JSONObject()
            .put("model", responsesBody.optString("model"))
            .put("messages", messages)
            .put("stream", false)
            .put("max_tokens", responsesBody.optInt("max_output_tokens", 16000))

        val format = responsesBody.optJSONObject("text")?.optJSONObject("format")
        if (format != null) {
            val responseFormat = JSONObject()
                .put("type", "json_schema")
                .put(
                    "json_schema",
                    JSONObject()
                        .put("name", format.optString("name"))
                        .put("strict", format.optBoolean("strict", true))
                        .put("schema", format.optJSONObject("schema") ?: JSONObject()),
                )
            chat.put("response_format", responseFormat)
        }

        val reasoning = responsesBody.optJSONObject("reasoning")
        val effort = reasoning?.optString("effort")
        if (!effort.isNullOrBlank() && effort != "default") {
            chat.put("reasoning_effort", effort)
        }
        return chat
    }

    @JvmStatic
    fun parse(response: JSONObject): JSONObject {
        val choices = response.optJSONArray("choices") ?: throw IllegalArgumentException("Missing choices")
        val choice = choices.optJSONObject(0) ?: throw IllegalArgumentException("Missing choice")
        val message = choice.optJSONObject("message") ?: throw IllegalArgumentException("Missing message")
        val content = message.opt("content")
        val text = when (content) {
            is String -> content
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    val part = content.optJSONObject(i) ?: continue
                    append(part.optString("text"))
                }
            }
            else -> throw IllegalArgumentException("Missing content")
        }
        return JSONObject(text)
    }
}
