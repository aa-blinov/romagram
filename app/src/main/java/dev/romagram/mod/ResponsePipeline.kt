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

    // Exact non-organic feed_items[*] keys verified from X.C08rm.unsafeParseFromJson
    // and X.C05eq in Instagram 459.1.0.56.68. Intentionally keeps end_of_feed_demarcator,
    // end_of_favorites_demarcator, end_of_exclusive_content_demarcator and follow_requests.
    private val CLEAN_FEED_ITEM_KEYS: Set<String> = linkedSetOf(
        // Suggested & explore wrappers
        "explore_story",
        "suggested_users",
        "suggested_businesses",
        "suggested_hashtags",
        "suggested_top_accounts",
        "suggested_producers",
        "suggested_producers_v2",
        "suggested_close_friends",
        "suggested_shops",
        "suggested_igd_channels",
        "tya_suggestions_in_feed_unit",
        "follow_chain_users",
        "tagged_edge_story",
        "mixed_unconnected",
        "suggested_guides",
        "suggested_shopping_lives",
        "suggested_shareable_lists",
        // Threads / Text App cards
        "threads_in_feed_unit",
        "threads_in_feed_unit_muse",
        "tifu_in_explore",
        "text_post_app_thread",
        "text_app_communities_in_feed_unit",
        "text_app_communities_to_join_in_feed_unit",
        "text_app_community_intro_cards_unit",
        "text_app_discovery_topics_unit",
        "text_app_follow_bundle_unit",
        "text_app_live_chat_in_feed_unit",
        "text_app_sport_game_in_feed_unit",
        "text_app_suggested_users_kickstart_unit",
        "text_app_topical_interest_unit",
        "text_app_trend_unit",
        "text_app_verticals_in_feed_unit",
        "eof_tifu",
        // Netego, upsells, surveys, pivots & separators
        "clips_netego",
        "bloks_netego",
        "stories_netego",
        "business_conversion_netego",
        "gizmo_netego",
        "qp_native_netego",
        "netego_igd_channels",
        "ad4ad",
        "in_feed_survey",
        "intent_aware_ad_pivot",
        "stand_alone_multi_ad_pivot",
        "fb_upsell_non_user",
        "fb_upsell_stale_user",
        "invite_from_fb",
        "simple_action",
        "simple_banner",
        "shopping_recommendation_unit",
        "alternative_topic_nudge",
        "take_a_break_nudge",
        "vibes_in_feed_unit",
        "memu_in_feed_unit",
        "hatch_immersive_in_feed_unit",
        "rings_creator_in_feed",
        "parental_awareness_in_feed",
        "immersive_segue_item",
        "group_set",
        "product_pivots",
        "scroll_break",
        "scroll_pivot",
        "separator",
        "separator_header",
    )

    private val CLEAN_FEED_KEYS_ARRAY: Array<String> = CLEAN_FEED_ITEM_KEYS.toTypedArray()

    internal fun cleanFeedKeysForTest(): Set<String> = CLEAN_FEED_ITEM_KEYS

    fun isRecommendedInventorySource(src: String?): Boolean {
        if (src.isNullOrEmpty()) return false
        return src.startsWith("recommended_") ||
            src.startsWith("suggested_") ||
            src.startsWith("explore_") ||
            src.startsWith("unconnected") ||
            src == "mixed_unconnected" ||
            src == "coauthored_post_unconnected" ||
            src.startsWith("clips_")
    }

    private fun isRecommendedMedia(obj: JSONObject?): Boolean {
        if (obj == null) return false
        if (obj.optBoolean("is_eof", false)) return true
        if (obj.has("feed_recs_hide_reasons") && !obj.isNull("feed_recs_hide_reasons")) return true
        return isRecommendedInventorySource(obj.optString("inventory_source", ""))
    }

    fun isCleanFeedJunkEntry(entry: JSONObject): Boolean {
        for (i in CLEAN_FEED_KEYS_ARRAY.indices) {
            val key = CLEAN_FEED_KEYS_ARRAY[i]
            if (entry.has(key) && !entry.isNull(key)) return true
        }
        if (isRecommendedMedia(entry)) return true
        val mediaOrAd = entry.optJSONObject("media_or_ad")
        if (mediaOrAd != null && isRecommendedMedia(mediaOrAd)) return true
        return false
    }

    fun filterResponseDoc(
        kind: String,
        obj: JSONObject,
        stripAds: Boolean = true,
        cleanFeed: Boolean = false
    ): Int {
        if (kind == "timeline") {
            return filterTimelineDoc(obj, stripAds, cleanFeed)
        }
        if (!stripAds) return 0
        return when (kind) {
            "tray" -> filterTrayDoc(obj)
            "reels_media_stream" -> filterReelsMediaStreamDoc(obj)
            "injected_reels" -> filterInjectedReelsDoc(obj)
            "clips" -> filterClipsDoc(obj)
            "explore" -> filterExploreDoc(obj)
            "async_ads" -> filterAsyncAdsDoc(obj)
            else -> 0
        }
    }

    internal fun filterTimelineDocDetailed(
        obj: JSONObject,
        stripAds: Boolean,
        cleanFeed: Boolean
    ): Long {
        if (!stripAds && !cleanFeed) return 0L
        val items = obj.optJSONArray("feed_items") ?: return 0L
        val len = items.length()
        var removedAds = 0
        var removedClean = 0
        var kept: JSONArray? = null
        for (i in 0 until len) {
            val item = items.optJSONObject(i)
            val isAd = item != null && stripAds && (isAdEntry(item) || item.has("stories_netego"))
            val isJunk = item != null && !isAd && cleanFeed && isCleanFeedJunkEntry(item)
            if (isAd || isJunk) {
                if (kept == null) {
                    kept = copyPrefix(items, i)
                }
                if (isAd) removedAds++ else removedClean++
            } else if (kept != null) {
                kept.put(item ?: items.opt(i))
            }
        }
        if (kept != null) obj.put("feed_items", kept)
        return (removedAds.toLong() shl 32) or (removedClean.toLong() and 0xffffffffL)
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

    private fun filterTimelineDoc(obj: JSONObject, stripAds: Boolean, cleanFeed: Boolean): Int {
        val packed = filterTimelineDocDetailed(obj, stripAds, cleanFeed)
        return (packed ushr 32).toInt() + packed.toInt()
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
 * Zero-DOM byte-level JSON array splicer for timeline (`feed_items`) and clips
 * (`items`, `items_with_ads`). Only candidate elements matching
 * [ResponseRewriteRules.mayChangeRange] are decoded to a JSONObject; untouched
 * organic posts stay raw bytes with zero intermediate Strings or DOM trees.
 * Returns null on malformed JSON or unsupported structures so the caller can
 * safely fall back to full-document [JSONObject] parsing.
 */
object JsonArraySplicer {
    private val KEY_FEED_ITEMS = "feed_items".toByteArray(Charsets.US_ASCII)
    private val KEY_ITEMS = "items".toByteArray(Charsets.US_ASCII)
    private val KEY_ITEMS_WITH_ADS = "items_with_ads".toByteArray(Charsets.US_ASCII)

    private const val B_SPACE: Byte = ' '.code.toByte()
    private const val B_TAB: Byte = '\t'.code.toByte()
    private const val B_CR: Byte = '\r'.code.toByte()
    private const val B_LF: Byte = '\n'.code.toByte()
    private const val B_QUOTE: Byte = '"'.code.toByte()
    private const val B_BACKSLASH: Byte = '\\'.code.toByte()
    private const val B_COLON: Byte = ':'.code.toByte()
    private const val B_COMMA: Byte = ','.code.toByte()
    private const val B_LBRACE: Byte = '{'.code.toByte()
    private const val B_RBRACE: Byte = '}'.code.toByte()
    private const val B_LBRACKET: Byte = '['.code.toByte()
    private const val B_RBRACKET: Byte = ']'.code.toByte()

    data class SpliceResult(
        val bytes: ByteArray,
        val length: Int,
        val changed: Boolean,
        val removedAds: Int,
        val removedCleanFeed: Int
    )

    private class ArrayPatch(
        val arrayStart: Int,
        val arrayEnd: Int,
        val keptStarts: IntArray,
        val keptEnds: IntArray,
        val keptCount: Int
    )

    fun splice(
        kind: String,
        stripAds: Boolean,
        cleanFeed: Boolean,
        bytes: ByteArray,
        length: Int
    ): SpliceResult? {
        if (length <= 0 || length > bytes.size) return null
        if (kind != "timeline" && kind != "clips") return null
        val activeClean = cleanFeed && kind == "timeline"
        if (!stripAds && !activeClean) return SpliceResult(bytes, length, false, 0, 0)

        var patches: ArrayList<ArrayPatch>? = null
        var removedAds = 0
        var removedClean = 0

        var lineStart = 0
        while (lineStart < length) {
            var lineEnd = lineStart
            while (lineEnd < length && bytes[lineEnd] != B_LF) lineEnd++

            val first = skipWs(bytes, lineStart, lineEnd)
            val last = skipTrailingWs(bytes, first, lineEnd)
            if (first < last) {
                if (bytes[first] != B_LBRACE || bytes[last - 1] != B_RBRACE) return null
                val out = processTopLevelObject(
                    kind = kind,
                    stripAds = stripAds,
                    cleanFeed = activeClean,
                    bytes = bytes,
                    objStart = first,
                    objEnd = last,
                    patchesOut = { patch ->
                        if (patches == null) patches = ArrayList(2)
                        patches!!.add(patch)
                    }
                ) ?: return null
                removedAds += (out ushr 32).toInt()
                removedClean += out.toInt()
            }
            lineStart = if (lineEnd < length) lineEnd + 1 else length
        }

        val activePatches = patches
        if (activePatches == null || activePatches.isEmpty()) {
            return SpliceResult(bytes, length, false, 0, 0)
        }

        val outBuf = ByteArray(length)
        var dst = 0
        var cursor = 0
        for (pIdx in 0 until activePatches.size) {
            val p = activePatches[pIdx]
            val prefixLen = p.arrayStart - cursor
            if (prefixLen < 0 || dst + prefixLen + 2 > length) return null
            if (prefixLen > 0) {
                System.arraycopy(bytes, cursor, outBuf, dst, prefixLen)
                dst += prefixLen
            }
            outBuf[dst++] = B_LBRACKET
            for (k in 0 until p.keptCount) {
                if (k > 0) {
                    if (dst >= length) return null
                    outBuf[dst++] = B_COMMA
                }
                val elLen = p.keptEnds[k] - p.keptStarts[k]
                if (dst + elLen > length) return null
                System.arraycopy(bytes, p.keptStarts[k], outBuf, dst, elLen)
                dst += elLen
            }
            if (dst >= length) return null
            outBuf[dst++] = B_RBRACKET
            cursor = p.arrayEnd
        }
        val tailLen = length - cursor
        if (tailLen < 0 || dst + tailLen > length) return null
        if (tailLen > 0) {
            System.arraycopy(bytes, cursor, outBuf, dst, tailLen)
            dst += tailLen
        }

        // Pad inside the exact same backing array using ResponsePadding's invariant:
        // insert ASCII spaces before any trailing whitespace/newline suffix.
        val pad = length - dst
        if (pad > 0) {
            var trailingStart = dst
            while (trailingStart > 0 && isJsonWs(outBuf[trailingStart - 1])) {
                trailingStart--
            }
            val suffixLen = dst - trailingStart
            if (suffixLen > 0) {
                System.arraycopy(outBuf, trailingStart, outBuf, trailingStart + pad, suffixLen)
            }
            Arrays.fill(outBuf, trailingStart, trailingStart + pad, B_SPACE)
        }
        return SpliceResult(outBuf, length, true, removedAds, removedClean)
    }

    private fun processTopLevelObject(
        kind: String,
        stripAds: Boolean,
        cleanFeed: Boolean,
        bytes: ByteArray,
        objStart: Int,
        objEnd: Int,
        patchesOut: (ArrayPatch) -> Unit
    ): Long? {
        var pos = skipWs(bytes, objStart + 1, objEnd - 1)
        val limit = objEnd - 1
        if (pos >= limit) return 0L

        var removedAds = 0
        var removedClean = 0

        while (pos < limit) {
            if (bytes[pos] != B_QUOTE) return null
            val keyStart = pos + 1
            val keyClose = findStringEnd(bytes, pos, limit)
            if (keyClose < 0) return null
            val keyEnd = keyClose
            pos = skipWs(bytes, keyClose + 1, limit)
            if (pos >= limit || bytes[pos] != B_COLON) return null
            pos = skipWs(bytes, pos + 1, limit)
            if (pos >= limit) return null

            val isTargetKey = matchesTargetKey(kind, bytes, keyStart, keyEnd)
            if (isTargetKey && bytes[pos] == B_LBRACKET) {
                val arrEnd = skipContainer(bytes, pos, limit)
                if (arrEnd < 0) return null
                val res = inspectAndBuildPatch(kind, stripAds, cleanFeed, bytes, pos, arrEnd)
                    ?: return null
                removedAds += res.removedAds
                removedClean += res.removedClean
                if (res.patch != null) patchesOut(res.patch)
                pos = arrEnd
            } else {
                pos = skipValue(bytes, pos, limit)
                if (pos < 0) return null
            }

            pos = skipWs(bytes, pos, limit)
            if (pos >= limit) break
            if (bytes[pos] != B_COMMA) return null
            pos = skipWs(bytes, pos + 1, limit)
            if (pos >= limit) return null // trailing comma -> fallback
        }
        return (removedAds.toLong() shl 32) or (removedClean.toLong() and 0xffffffffL)
    }

    private class ArrayInspectResult(
        val patch: ArrayPatch?,
        val removedAds: Int,
        val removedClean: Int
    )

    private fun inspectAndBuildPatch(
        kind: String,
        stripAds: Boolean,
        cleanFeed: Boolean,
        bytes: ByteArray,
        arrStart: Int,
        arrEnd: Int
    ): ArrayInspectResult? {
        val innerLimit = arrEnd - 1
        var pos = skipWs(bytes, arrStart + 1, innerLimit)
        if (pos >= innerLimit) return ArrayInspectResult(null, 0, 0)

        var cap = 16
        var keptStarts: IntArray? = null
        var keptEnds: IntArray? = null
        var keptCount = 0
        var allStarts = IntArray(cap)
        var allEnds = IntArray(cap)
        var allCount = 0

        var removedAds = 0
        var removedClean = 0

        while (pos < innerLimit) {
            val elemStart = pos
            val elemEnd = skipValue(bytes, elemStart, innerLimit)
            if (elemEnd < 0) return null

            var drop = false
            if (bytes[elemStart] == B_LBRACE) {
                if (ResponseRewriteRules.mayChangeRange(kind, stripAds, false, bytes, elemStart, elemEnd, cleanFeed)) {
                    val elemObj = try {
                        JSONObject(String(bytes, elemStart, elemEnd - elemStart, Charsets.UTF_8))
                    } catch (_: Throwable) {
                        return null
                    }
                    if (kind == "timeline") {
                        val isAd = stripAds && (AdFilter.isAdEntry(elemObj) || elemObj.has("stories_netego"))
                        val isJunk = !isAd && cleanFeed && AdFilter.isCleanFeedJunkEntry(elemObj)
                        if (isAd) {
                            drop = true
                            removedAds++
                        } else if (isJunk) {
                            drop = true
                            removedClean++
                        }
                    } else if (stripAds && AdFilter.isAdEntry(elemObj)) {
                        drop = true
                        removedAds++
                    }
                }
            }

            if (drop) {
                if (keptStarts == null) {
                    val initCap = maxOf(cap, allCount + 8)
                    keptStarts = IntArray(initCap)
                    keptEnds = IntArray(initCap)
                    System.arraycopy(allStarts, 0, keptStarts, 0, allCount)
                    System.arraycopy(allEnds, 0, keptEnds, 0, allCount)
                    keptCount = allCount
                }
            } else {
                if (keptStarts != null) {
                    if (keptCount == keptStarts.size) {
                        keptStarts = Arrays.copyOf(keptStarts, keptStarts.size shl 1)
                        keptEnds = Arrays.copyOf(keptEnds!!, keptEnds!!.size shl 1)
                    }
                    keptStarts[keptCount] = elemStart
                    keptEnds!![keptCount] = elemEnd
                    keptCount++
                } else {
                    if (allCount == cap) {
                        cap = cap shl 1
                        allStarts = Arrays.copyOf(allStarts, cap)
                        allEnds = Arrays.copyOf(allEnds, cap)
                    }
                    allStarts[allCount] = elemStart
                    allEnds[allCount] = elemEnd
                    allCount++
                }
            }

            pos = skipWs(bytes, elemEnd, innerLimit)
            if (pos >= innerLimit) break
            if (bytes[pos] != B_COMMA) return null
            pos = skipWs(bytes, pos + 1, innerLimit)
            if (pos >= innerLimit) return null // trailing comma -> fallback
        }

        val patch = if (keptStarts != null) {
            ArrayPatch(arrStart, arrEnd, keptStarts, keptEnds!!, keptCount)
        } else {
            null
        }
        return ArrayInspectResult(patch, removedAds, removedClean)
    }

    private fun matchesTargetKey(kind: String, bytes: ByteArray, start: Int, end: Int): Boolean {
        return if (kind == "timeline") {
            bytesMatch(bytes, start, end, KEY_FEED_ITEMS)
        } else {
            bytesMatch(bytes, start, end, KEY_ITEMS) || bytesMatch(bytes, start, end, KEY_ITEMS_WITH_ADS)
        }
    }

    private fun bytesMatch(bytes: ByteArray, start: Int, end: Int, target: ByteArray): Boolean {
        val len = end - start
        if (len != target.size) return false
        for (i in 0 until len) {
            if (bytes[start + i] != target[i]) return false
        }
        return true
    }

    private fun isJsonWs(b: Byte): Boolean = b == B_SPACE || b == B_TAB || b == B_CR || b == B_LF

    private fun skipWs(bytes: ByteArray, start: Int, limit: Int): Int {
        var i = start
        while (i < limit && isJsonWs(bytes[i])) i++
        return i
    }

    private fun skipTrailingWs(bytes: ByteArray, start: Int, end: Int): Int {
        var i = end
        while (i > start && isJsonWs(bytes[i - 1])) i--
        return i
    }

    private fun findStringEnd(bytes: ByteArray, quotePos: Int, limit: Int): Int {
        var i = quotePos + 1
        while (i < limit) {
            val b = bytes[i]
            if (b == B_BACKSLASH) {
                i += 2
                continue
            }
            if (b == B_QUOTE) return i
            i++
        }
        return -1
    }

    private fun skipContainer(bytes: ByteArray, start: Int, limit: Int): Int {
        var depth = 0
        var i = start
        while (i < limit) {
            val b = bytes[i]
            if (b == B_QUOTE) {
                val close = findStringEnd(bytes, i, limit)
                if (close < 0) return -1
                i = close + 1
                continue
            }
            if (b == B_LBRACE || b == B_LBRACKET) {
                depth++
            } else if (b == B_RBRACE || b == B_RBRACKET) {
                depth--
                if (depth == 0) return i + 1
                if (depth < 0) return -1
            }
            i++
        }
        return -1
    }

    private fun skipValue(bytes: ByteArray, start: Int, limit: Int): Int {
        if (start >= limit) return -1
        return when (bytes[start]) {
            B_QUOTE -> {
                val close = findStringEnd(bytes, start, limit)
                if (close < 0) -1 else close + 1
            }
            B_LBRACE, B_LBRACKET -> skipContainer(bytes, start, limit)
            else -> {
                var i = start
                while (i < limit) {
                    val b = bytes[i]
                    if (b == B_COMMA || b == B_RBRACE || b == B_RBRACKET || isJsonWs(b)) break
                    i++
                }
                if (i == start) -1 else i
            }
        }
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
        val parsedDocs: List<JSONObject>,
        val removedCleanFeed: Int = 0,
        val surgicalSpliced: Boolean = false
    )

    fun transform(
        kind: String?,
        stripAds: Boolean,
        quality: FeedQuality,
        bytes: ByteArray,
        length: Int,
        collectParsedDocs: Boolean,
        cleanFeed: Boolean = false,
        preferSurgicalSplice: Boolean = false
    ): TransformOutput {
        if (length <= 0) {
            return TransformOutput(bytes, length, false, 0, 0, emptyList())
        }
        if (preferSurgicalSplice &&
            quality == FeedQuality.AUTO &&
            (kind == "timeline" || kind == "clips") &&
            (stripAds || (cleanFeed && kind == "timeline"))
        ) {
            if (!ResponseRewriteRules.mayChange(kind, stripAds, false, bytes, length, cleanFeed)) {
                return TransformOutput(bytes, length, false, 0, 0, emptyList(), surgicalSpliced = true)
            }
            val spliced = JsonArraySplicer.splice(kind, stripAds, cleanFeed, bytes, length)
            if (spliced != null) {
                return TransformOutput(
                    bytes = spliced.bytes,
                    length = spliced.length,
                    changed = spliced.changed,
                    removedAds = spliced.removedAds,
                    qualityChanges = 0,
                    parsedDocs = emptyList(),
                    removedCleanFeed = spliced.removedCleanFeed,
                    surgicalSpliced = true
                )
            }
        }
        // When we do not need parsed JSONObjects for media indexing, skip UTF-8
        // decoding and JSON parsing completely if raw ASCII markers are absent.
        if (!collectParsedDocs) {
            if (!ResponseRewriteRules.mayChange(kind, stripAds, quality != FeedQuality.AUTO, bytes, length, cleanFeed)) {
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
        var removedCleanTotal = 0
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
            if (kind != null && (stripAds || (cleanFeed && kind == "timeline"))) {
                if (kind == "timeline") {
                    val packed = AdFilter.filterTimelineDocDetailed(obj, stripAds, cleanFeed)
                    val ra = (packed ushr 32).toInt()
                    val rc = packed.toInt()
                    if (ra > 0 || rc > 0) {
                        removedTotal = ra
                        removedCleanTotal = rc
                        changed = true
                    }
                } else {
                    val removed = AdFilter.filterResponseDoc(kind, obj, stripAds, false)
                    if (removed > 0) {
                        removedTotal = removed
                        changed = true
                    }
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
                TransformOutput(padded, padded.size, true, removedTotal, qualityChanged, parsedDocs ?: emptyList(), removedCleanTotal)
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
                if (kind != null && (stripAds || (cleanFeed && kind == "timeline"))) {
                    if (kind == "timeline") {
                        val packed = AdFilter.filterTimelineDocDetailed(obj, stripAds, cleanFeed)
                        val ra = (packed ushr 32).toInt()
                        val rc = packed.toInt()
                        if (ra > 0 || rc > 0) {
                            removedTotal += ra
                            removedCleanTotal += rc
                            lineChanged = true
                        }
                    } else {
                        val removed = AdFilter.filterResponseDoc(kind, obj, stripAds, false)
                        if (removed > 0) {
                            removedTotal += removed
                            lineChanged = true
                        }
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
            TransformOutput(padded, padded.size, true, removedTotal, qualityChanged, parsedDocs ?: emptyList(), removedCleanTotal)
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
        val cleanFeed: Boolean,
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
        nowMs: Long,
        cleanFeed: Boolean = false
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
            cleanFeed = cleanFeed,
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
        nowMs: Long,
        cleanFeed: Boolean = false
    ): Hit? {
        pruneExpiredLocked(nowMs)
        val entry = map[requestKey] ?: return null
        if (entry.originalLength != originalLength ||
            entry.checksum != checksum ||
            entry.stripAds != stripAds ||
            entry.quality != quality ||
            entry.cleanFeed != cleanFeed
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
