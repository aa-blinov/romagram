package dev.romagram.mod

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-JVM rules and bounded persistent store for Direct enhancements:
 * Anti-Delete (Unsend preservation) and Unlimited View Once rewriting.
 */
object DirectFeatureRules {
    private const val PREFIX_RU = "[Удалено]"
    private const val PREFIX_EN = "[Deleted]"

    @JvmStatic
    fun markDeletedText(original: String?, russianLocale: Boolean): String {
        val prefix = if (russianLocale) PREFIX_RU else PREFIX_EN
        if (original.isNullOrBlank()) return prefix
        val trimmed = original.trimStart()
        if (trimmed.startsWith(PREFIX_RU) || trimmed.startsWith(PREFIX_EN)) {
            return original
        }
        return "$prefix $original"
    }

    @JvmStatic
    fun rewriteViewOnceMode(mode: String?): String? {
        if (mode == "once" || mode == "replayable") return "permanent"
        return mode
    }
}

data class DeletedMessageRecord(
    val itemId: String,
    val threadId: String?,
    val text: String?,
    val deletedAtMs: Long
)

/**
 * Thread-safe bounded LRU store keeping metadata for messages unsent by others
 * so markers survive app restarts without unbounded disk/memory growth.
 */
class DirectAntiDeleteStore(private val maxEntries: Int = 500) {
    private val map = object : LinkedHashMap<String, DeletedMessageRecord>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DeletedMessageRecord>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun record(itemId: String, threadId: String?, text: String?, deletedAtMs: Long = System.currentTimeMillis()) {
        if (itemId.isEmpty()) return
        map[itemId] = DeletedMessageRecord(itemId, threadId, text, deletedAtMs)
    }

    @Synchronized
    fun lookup(itemId: String?): DeletedMessageRecord? {
        if (itemId.isNullOrEmpty()) return null
        return map[itemId]
    }

    @Synchronized
    fun contains(itemId: String?): Boolean {
        if (itemId.isNullOrEmpty()) return false
        return map.containsKey(itemId)
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun trimTo(limit: Int) {
        val target = limit.coerceAtLeast(0)
        val it = map.entries.iterator()
        while (map.size > target && it.hasNext()) {
            it.next()
            it.remove()
        }
    }

    @Synchronized
    fun toJsonString(): String {
        val arr = JSONArray()
        for (rec in map.values) {
            val obj = JSONObject()
            obj.put("id", rec.itemId)
            if (rec.threadId != null) obj.put("tid", rec.threadId)
            if (rec.text != null) obj.put("text", rec.text)
            obj.put("ts", rec.deletedAtMs)
            arr.put(obj)
        }
        return arr.toString()
    }

    @Synchronized
    fun loadFromJsonString(raw: String?) {
        if (raw.isNullOrBlank()) return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                if (id.isEmpty()) continue
                val tid = if (obj.has("tid") && !obj.isNull("tid")) obj.optString("tid") else null
                val text = if (obj.has("text") && !obj.isNull("text")) obj.optString("text") else null
                val ts = obj.optLong("ts", 0L)
                map[id] = DeletedMessageRecord(id, tid, text, ts)
            }
        } catch (_: Throwable) {
        }
    }
}
