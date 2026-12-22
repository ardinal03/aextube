package com.aextube.tv.data.parser

import org.json.JSONObject

object HeaderJsonCodec {

    fun encode(headers: Map<String, String>): String? {
        if (headers.isEmpty()) return null
        val obj = JSONObject()
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                obj.put(k.trim(), v.trim())
            }
        }
        return if (obj.length() == 0) null else obj.toString()
    }

    fun decode(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val result = LinkedHashMap<String, String>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optString(key, "")
                if (key.isNotBlank() && value.isNotBlank()) {
                    result[key] = value
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
