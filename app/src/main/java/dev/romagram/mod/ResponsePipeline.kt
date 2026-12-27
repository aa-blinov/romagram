package dev.romagram.mod

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.ArrayDeque
import java.util.Arrays
import java.util.IdentityHashMap
import java.util.zip.Adler32

/**
 * ByteArrayOutputStream that exposes its backing buffer and accepts ByteBuffer
 * chunks without intermediate ByteArray allocations or mutating the caller's
 * buffer position/limit.
 */
class ExposedByteArrayOutputStream(initialCapacity: Int = 8192) : ByteArrayOutputStream(initialCapacity) {
    fun internalBuffer(): ByteArray = buf

    fun writeFrom(bb: ByteBuffer, adler: Adler32? = null): Int {
        val remaining = bb.remaining()
        if (remaining <= 0) return 0
        if (bb.hasArray()) {
            val array = bb.array()
            val offset = bb.arrayOffset() + bb.position()
            write(array, offset, remaining)
            adler?.update(array, offset, remaining)
        } else {
            val needed = count + remaining
            if (needed > buf.size) {
                val newCap = maxOf(buf.size shl 1, needed)
                buf = Arrays.copyOf(buf, newCap)
            }
            val dup = bb.duplicate()
            dup.get(buf, count, remaining)
            adler?.update(buf, count, remaining)
            count = needed
        }
        return remaining
    }
}

/**
 * Pure JSON ad-filtering rules matching Instagram 459.1.0.56.68 response shapes.
 * Clean pages with zero removed items perform no JSONArray or key-list allocations.
 */
object AdFilter {
    private val WRAPPER_KEYS = arrayOf("media", "media_or_ad", "clips", "clip", "reel", "item")
    private val INNER_KEYS = arrayOf("media", "media_or_ad", "clip", "reel")
    private val CLIPS_KEYS = arrayOf("items", "items_with_ads")
    private val ASYNC_AD_KEYS = arrayOf("ad_media_items", "netego_media_items")

    fun filterResponseDoc(kind: String, obj: JSONObject): Int = when (kind) {
        "timeline" -> filterTimelineDoc(obj)
        "tray" -> filterTrayDoc(obj)
        "reels_media_stream" -> filterReelsMediaStreamDoc(obj)
        "injected_reels" -> filterInjectedReelsDoc(obj)
        "clips" -> filterClipsDoc(obj)
        "explore" -> filterExploreDoc(obj)
        "async_ads" -> filterAsyncAdsDoc(obj)
        else -> 0
    }

    fun isAdMarked(obj: JSONObject?): Boolean {
        if (obj == null) return false
        val productType = obj.optString("product_type", "")
        if (productType == "ad" || productType == "ad_preview") return true
        if (obj.has("ad_id") && !obj.isNull("ad_id")) {
            val v = obj.opt("ad_id")
            if (v is Number && v.toLong() != 0L) return true
            if (v is String && v.isNotEmpty() && v != "0") return true
        }
        val injected = obj.opt("injected")
        if (injected is JSONObject && injected.length() > 0) return true
        if (obj.optBoolean("is_sponsored", false) || obj.optBoolean("is_ad", false) ||
            obj.optBoolean("sponsored", false)
        ) return true
        val adTag = obj.optJSONObject("ad_tag")
        if (adTag != null && adTag.length() > 0) return true
        return false
    }

    fun isAdEntry(entry: JSONObject): Boolean {
        if (isAdMarked(entry)) return true
        val adObj = entry.optJSONObject("ad")
        if (adObj != null && adObj.length() > 0) return true
        for (i in WRAPPER_KEYS.indices) {
            val wrapper = entry.optJSONObject(WRAPPER_KEYS[i]) ?: continue
            if (isAdMarked(wrapper)) return true
            for (j in INNER_KEYS.indices) {
                val inner = wrapper.optJSONObject(INNER_KEYS[j]) ?: continue
                if (isAdMarked(inner)) return true
            }
            val items = wrapper.optJSONArray("items") ?: continue
            for (k in 0 until items.length()) {
                val item = items.optJSONObject(k) ?: continue
                if (isAdMarked(item) || isAdMarked(item.optJSONObject("media"))) return true
            }
        }
        return false
    }

    fun isFilteredReelType(reelType: String?): Boolean {
        if (reelType.isNullOrEmpty()) return false
        if (reelType.contains("netego", ignoreCase = true) ||
            reelType.contains("suggested", ignoreCase = true) ||
            reelType.equals("ad", ignoreCase = true) ||
            reelType.startsWith("ad_", ignoreCase = true) ||
            reelType.endsWith("_ad", ignoreCase = true) ||
            reelType.contains("_ad_", ignoreCase = true)
        ) return true
        return false
    }

    private fun filterTimelineDoc(obj: JSONObject): Int {
        val items = obj.optJSONArray("feed_items") ?: return 0
        val len = items.length()
        var removed = 0
        var kept: JSONArray? = null
        for (i in 0 until len) {
            val item = items.optJSONObject(i)
            val drop = item != null && (isAdEntry(item) || item.has("stories_netego"))
            if (drop) {
                if (kept == null) {
                    kept = copyPrefix(items, i)
                }
                removed++
            } else if (kept != null) {
                kept.put(item ?: items.opt(i))
            }
        }
        if (kept != null) obj.put("feed_items", kept)
        return removed
    }

    private fun filterTrayDoc(obj: JSONObject): Int {
        val tray = obj.optJSONArray("tray") ?: return 0
        val len = tray.length()
        var removed = 0
        var kept: JSONArray? = null
        for (i in 0 until len) {
            val entry = tray.optJSONObject(i)
            val drop = entry != null && (
                isAdEntry(entry) ||
                    isFilteredReelType(entry.optString("reel_type", "")) ||
                    entry.optJSONObject("user") == null
                )
            if (drop) {
                if (kept == null) {
                    kept = copyPrefix(tray, i)
                }
                removed++
            } else if (kept != null) {
                kept.put(entry ?: tray.opt(i))
            }
        }
        if (kept != null) obj.put("tray", kept)
        return removed
    }

    private fun filterReelsMediaStreamDoc(obj: JSONObject): Int {
        val reels = obj.optJSONObject("reels") ?: return 0
        var toRemove: ArrayList<String>? = null
        val it = reels.keys()
        while (it.hasNext()) {
            val key = it.next()
            val reel = reels.optJSONObject(key) ?: continue
            val drop = isAdEntry(reel) ||
                isFilteredReelType(reel.optString("reel_type", "")) ||
                reel.optJSONObject("user") == null
            if (drop) {
                if (toRemove == null) toRemove = ArrayList()
                toRemove.add(key)
            }
        }
        if (toRemove == null) return 0
        for (i in 0 until toRemove.size) {
            reels.remove(toRemove[i])
        }
        return toRemove.size
    }

    private fun filterInjectedReelsDoc(obj: JSONObject): Int {
        val reels = obj.optJSONObject("reels") ?: return 0
        val count = reels.length()
        if (count == 0) return 0
        obj.put("reels", JSONObject())
        return count
    }

    private fun filterClipsDoc(obj: JSONObject): Int {
        var removedTotal = 0
        for (k in CLIPS_KEYS.indices) {
            val key = CLIPS_KEYS[k]
            val items = obj.optJSONArray(key) ?: continue
            val len = items.length()
            var removed = 0
            var kept: JSONArray? = null
            for (i in 0 until len) {
                val item = items.optJSONObject(i)
                val drop = item != null && isAdEntry(item)
                if (drop) {
                    if (kept == null) {
                        kept = copyPrefix(items, i)
                    }
                    removed++
                } else if (kept != null) {
                    kept.put(item ?: items.opt(i))
                }
            }
            if (kept != null) {
                obj.put(key, kept)
                removedTotal += removed
            }
        }
        return removedTotal
    }

    private fun filterExploreDoc(obj: JSONObject): Int {
        val sections = obj.optJSONArray("sectional_items") ?: return 0
        val len = sections.length()
        var removed = 0
        var keptSections: JSONArray? = null
        for (s in 0 until len) {
            val section = sections.optJSONObject(s)
            if (section == null) {
                keptSections?.put(sections.opt(s))
                continue
            }
            val layout = section.optJSONObject("layout_content")
            val medias = layout?.optJSONArray("medias")
            if (layout != null && medias != null) {
                val mLen = medias.length()
                var localRemoved = 0
                var kept: JSONArray? = null
                for (m in 0 until mLen) {
                    val media = medias.optJSONObject(m)
                    val drop = media != null && isAdEntry(media)
                    if (drop) {
                        if (kept == null) {
                            kept = copyPrefix(medias, m)
                        }
                        localRemoved++
                    } else if (kept != null) {
                        kept.put(media ?: medias.opt(m))
                    }
                }
                if (kept != null) {
                    layout.put("medias", kept)
                    removed += localRemoved
                    if (kept.length() == 0) {
                        if (keptSections == null) {
                            keptSections = copyPrefix(sections, s)
                        }
                        continue
                    }
                }
            }
            keptSections?.put(section)
        }
        if (keptSections != null) obj.put("sectional_items", keptSections)
        return removed
    }

    private fun filterAsyncAdsDoc(obj: JSONObject): Int {
        var removed = 0
        for (i in ASYNC_AD_KEYS.indices) {
            val key = ASYNC_AD_KEYS[i]
            val arr = obj.optJSONArray(key) ?: continue
            if (arr.length() > 0) {
                removed += arr.length()
                obj.put(key, JSONArray())
            }
        }
        if (removed > 0) obj.put("more_available_ad_media", false)
        return removed
    }

    private fun copyPrefix(source: JSONArray, endExclusive: Int): JSONArray {
        val out = JSONArray()
        for (i in 0 until endExclusive) {
            out.put(source.opt(i))
        }
        return out
    }
}

/**
 * Rewrites single-JSON and NDJSON response bodies in place while preserving
 * exact original byte length and optionally retaining parsed JSONObject docs
 * so media indexing avoids decoding and parsing the response a second time.
 */
object ResponseTransformer {
    data class TransformOutput(
        val bytes: ByteArray,
        val length: Int,
        val changed: Boolean,
        val removedAds: Int,
        val qualityChanges: Int,
        val parsedDocs: List<JSONObject>
    )

    fun transform(
        kind: String?,
        stripAds: Boolean,
        quality: FeedQuality,
        bytes: ByteArray,
        length: Int,
        collectParsedDocs: Boolean
    ): TransformOutput {
        if (length <= 0) {
            return TransformOutput(bytes, length, false, 0, 0, emptyList())
        }
        // When we do not need parsed JSONObjects for media indexing, skip UTF-8
        // decoding and JSON parsing completely if raw ASCII markers are absent.
        if (!collectParsedDocs) {
            val adsPossible = stripAds && ResponseRewriteRules.adsMayChange(kind, bytes, length)
            val qualityPossible = quality != FeedQuality.AUTO &&
                ResponseRewriteRules.qualityMayChange(bytes, length)
            if (!adsPossible && !qualityPossible) {
                return TransformOutput(bytes, length, false, 0, 0, emptyList())
            }
        }
        val text = String(bytes, 0, length, Charsets.UTF_8)
        val textLen = text.length

        // Fast-path scan for single-line JSON (with optional trailing newline(s)).
        var firstContentStart = -1
        var firstContentEnd = -1
        var singleLine = true
        var pos = 0
        while (pos <= textLen) {
            val nl = text.indexOf('\n', pos)
            val end = if (nl >= 0) nl else textLen
            if (!isBlankRange(text, pos, end)) {
                if (firstContentStart < 0) {
                    firstContentStart = pos
                    firstContentEnd = end
                } else {
                    singleLine = false
                    break
                }
            }
            if (nl < 0) break
            pos = nl + 1
        }

        if (firstContentStart < 0) {
            return TransformOutput(bytes, length, false, 0, 0, emptyList())
        }

        var removedTotal = 0
        var qualityChanged = 0
        var changed = false
        val parsedDocs = if (collectParsedDocs) ArrayList<JSONObject>(if (singleLine) 1 else 4) else null

        if (singleLine) {
            val line = if (firstContentStart == 0 && firstContentEnd == textLen) {
                text
            } else {
                text.substring(firstContentStart, firstContentEnd)
            }
            val obj = try {
                JSONObject(line)
            } catch (_: Throwable) {
                return TransformOutput(bytes, length, false, 0, 0, emptyList())
            }
            parsedDocs?.add(obj)
            if (stripAds && kind != null) {
                val removed = AdFilter.filterResponseDoc(kind, obj)
                if (removed > 0) {
                    removedTotal = removed
                    changed = true
                }
            }
            if (quality != FeedQuality.AUTO) {
                val q = FeedQualityPatcher.rewriteInPlace(obj, quality)
                if (q > 0) {
                    qualityChanged = q
                    changed = true
                }
            }
            if (!changed) {
                return TransformOutput(bytes, length, false, 0, 0, parsedDocs ?: emptyList())
            }
            val serialized = obj.toString()
            val prefix = if (firstContentStart > 0) text.substring(0, firstContentStart) else ""
            val suffix = if (firstContentEnd < textLen) text.substring(firstContentEnd, textLen) else ""
            val modified = if (prefix.isEmpty() && suffix.isEmpty()) {
                serialized.toByteArray(Charsets.UTF_8)
            } else {
                (prefix + serialized + suffix).toByteArray(Charsets.UTF_8)
            }
            val padded = if (modified.size <= length) {
                ResponsePadding.padToOriginalLength(modified, length)
            } else {
                null
            }
            return if (padded != null) {
                TransformOutput(padded, padded.size, true, removedTotal, qualityChanged, parsedDocs ?: emptyList())
            } else {
                TransformOutput(bytes, length, false, 0, 0, parsedDocs ?: emptyList())
            }
        }

        // Multi-line NDJSON path using indexOf('\n') without split() list allocations.
        val out = StringBuilder(textLen)
        pos = 0
        while (pos <= textLen) {
            val nl = text.indexOf('\n', pos)
            val end = if (nl >= 0) nl else textLen
            if (pos > 0) out.append('\n')
            if (isBlankRange(text, pos, end)) {
                out.append(text, pos, end)
            } else {
                val line = text.substring(pos, end)
                val obj = try {
                    JSONObject(line)
                } catch (_: Throwable) {
                    out.append(line)
                    if (nl < 0) break
                    pos = nl + 1
                    continue
                }
                parsedDocs?.add(obj)
                var lineChanged = false
                if (stripAds && kind != null) {
                    val removed = AdFilter.filterResponseDoc(kind, obj)
                    if (removed > 0) {
                        removedTotal += removed
                        lineChanged = true
                    }
                }
                if (quality != FeedQuality.AUTO) {
                    val q = FeedQualityPatcher.rewriteInPlace(obj, quality)
                    if (q > 0) {
                        qualityChanged += q
                        lineChanged = true
                    }
                }
                if (lineChanged) {
                    changed = true
                    out.append(obj.toString())
                } else {
                    out.append(line)
                }
            }
            if (nl < 0) break
            pos = nl + 1
        }
        if (!changed) {
            return TransformOutput(bytes, length, false, 0, 0, parsedDocs ?: emptyList())
        }
        val modified = out.toString().toByteArray(Charsets.UTF_8)
        val padded = if (modified.size <= length) {
            ResponsePadding.padToOriginalLength(modified, length)
        } else {
            null
        }
        return if (padded != null) {
            TransformOutput(padded, padded.size, true, removedTotal, qualityChanged, parsedDocs ?: emptyList())
        } else {
            TransformOutput(bytes, length, false, 0, 0, parsedDocs ?: emptyList())
        }
    }

    private fun isBlankRange(s: String, start: Int, end: Int): Boolean {
        for (i in start until end) {
            if (!s[i].isWhitespace()) return false
        }
        return true
    }
}

/**
 * Bounded, TTL-expiring cache that deduplicates response rewriting across the
 * two X.04ol dispatchers sharing one X.04fl request object. Entries are removed
 * immediately on hit so transformed bodies are never retained longer than needed.
 */
class TransformDedupCache(
    private val maxEntries: Int = 8,
    private val maxTotalBytes: Long = 8_000_000L,
    private val ttlMs: Long = 10_000L
) {
    data class Hit(val outputBytes: ByteArray?, val outputLength: Int, val unchanged: Boolean)

    private class Entry(
        val originalLength: Int,
        val checksum: Long,
        val stripAds: Boolean,
        val quality: FeedQuality,
        val unchanged: Boolean,
        val outputBytes: ByteArray?,
        val outputLength: Int,
        val createdAtMs: Long
    ) {
        val retainedBytes: Long get() = outputBytes?.size?.toLong() ?: 0L
    }

    private val map = IdentityHashMap<Any, Entry>()
    private val order = ArrayDeque<Any>()
    private var totalBytes = 0L

    @Synchronized
    fun put(
        requestKey: Any,
        originalLength: Int,
        checksum: Long,
        stripAds: Boolean,
        quality: FeedQuality,
        unchanged: Boolean,
        outputBytes: ByteArray?,
        outputLength: Int,
        nowMs: Long
    ) {
        pruneExpiredLocked(nowMs)
        val storedBytes = if (unchanged) null else outputBytes
        val byteCost = storedBytes?.size?.toLong() ?: 0L
        if (byteCost > maxTotalBytes) return

        removeKeyLocked(requestKey)
        while ((map.size >= maxEntries || totalBytes + byteCost > maxTotalBytes) && order.isNotEmpty()) {
            val oldest = order.removeFirst()
            val evicted = map.remove(oldest)
            if (evicted != null) {
                totalBytes = (totalBytes - evicted.retainedBytes).coerceAtLeast(0L)
            }
        }
        map[requestKey] = Entry(
            originalLength = originalLength,
            checksum = checksum,
            stripAds = stripAds,
            quality = quality,
            unchanged = unchanged,
            outputBytes = storedBytes,
            outputLength = outputLength,
            createdAtMs = nowMs
        )
        order.addLast(requestKey)
        totalBytes += byteCost
    }

    @Synchronized
    fun takeIfMatching(
        requestKey: Any,
        originalLength: Int,
        checksum: Long,
        stripAds: Boolean,
        quality: FeedQuality,
        nowMs: Long
    ): Hit? {
        pruneExpiredLocked(nowMs)
        val entry = map[requestKey] ?: return null
        if (entry.originalLength != originalLength ||
            entry.checksum != checksum ||
            entry.stripAds != stripAds ||
            entry.quality != quality
        ) {
            return null
        }
        removeKeyLocked(requestKey)
        return Hit(entry.outputBytes, entry.outputLength, entry.unchanged)
    }

    @Synchronized
    fun clear() {
        map.clear()
        order.clear()
        totalBytes = 0L
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun retainedBytes(): Long = totalBytes

    private fun pruneExpiredLocked(nowMs: Long) {
        val it = order.iterator()
        while (it.hasNext()) {
            val key = it.next()
            val entry = map[key]
            if (entry == null) {
                it.remove()
                continue
            }
            if (nowMs - entry.createdAtMs > ttlMs) {
                it.remove()
                map.remove(key)
                totalBytes = (totalBytes - entry.retainedBytes).coerceAtLeast(0L)
            }
        }
    }

    private fun removeKeyLocked(key: Any) {
        val prev = map.remove(key) ?: return
        totalBytes = (totalBytes - prev.retainedBytes).coerceAtLeast(0L)
        val it = order.iterator()
        while (it.hasNext()) {
            if (it.next() === key) {
                it.remove()
                break
            }
        }
    }
}
