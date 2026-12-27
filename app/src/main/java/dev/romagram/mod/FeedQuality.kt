package dev.romagram.mod

import org.json.JSONArray
import org.json.JSONObject
import java.util.Arrays

/**
 * Keeps a rewritten response body at the exact original Content-Length while
 * inserting padding spaces before any trailing newline/whitespace suffix.
 * Appending spaces after a final newline would create an extra blank JSON
 * line and make Instagram fail with "Empty response body with status code 200".
 */
object ResponsePadding {
    fun padToOriginalLength(modified: ByteArray, originalLength: Int): ByteArray? {
        if (modified.size > originalLength) return null
        if (modified.size == originalLength) return modified
        val pad = originalLength - modified.size
        var trailingStart = modified.size
        while (trailingStart > 0) {
            val b = modified[trailingStart - 1].toInt()
            if (b == '\n'.code || b == '\r'.code || b == ' '.code || b == '\t'.code) {
                trailingStart--
            } else {
                break
            }
        }
        val result = ByteArray(originalLength)
        System.arraycopy(modified, 0, result, 0, trailingStart)
        Arrays.fill(result, trailingStart, trailingStart + pad, 0x20.toByte())
        val suffixLen = modified.size - trailingStart
        if (suffixLen > 0) {
            System.arraycopy(modified, trailingStart, result, trailingStart + pad, suffixLen)
        }
        return result
    }
}

/**
 * Feed post quality levels. Auto leaves Instagram's original candidate lists
 * untouched; the other levels keep one image/video candidate per media object
 * so the app cannot pick a heavier variant over mobile data.
 */
enum class FeedQuality(
    val key: String,
    val title: String,
    val summary: String,
    val maxShortEdge: Int
) {
    AUTO("auto", "Auto", "Keep Instagram's original quality", 0),
    SAVER("saver", "Data saver", "Lower resolution for mobile data (up to 480p)", 480),
    BALANCED("balanced", "Balanced", "Up to 720p for feed posts and video", 720),
    HIGH("high", "High quality", "Up to 1080p for feed posts and video", 1080);

    companion object {
        private val ENTRIES: Array<FeedQuality> = values()

        fun fromKey(key: String?): FeedQuality {
            if (key == null) return AUTO
            for (i in ENTRIES.indices) {
                if (ENTRIES[i].key == key) return ENTRIES[i]
            }
            return AUTO
        }
    }
}

/**
 * Pure JSON rewriter for feed quality. It walks every JSON object/array and
 * collapses image_versions2.candidates and video_versions to the best candidate
 * whose short edge does not exceed the selected quality target.
 */
object FeedQualityPatcher {
    fun rewriteInPlace(root: Any?, quality: FeedQuality): Int {
        if (quality == FeedQuality.AUTO) return 0
        return walk(root, quality)
    }

    private fun walk(node: Any?, quality: FeedQuality): Int {
        var changed = 0
        when (node) {
            is JSONObject -> {
                var videoReplacement: JSONArray? = null
                val it = node.keys()
                while (it.hasNext()) {
                    val key = it.next()
                    when (key) {
                        "image_versions2", "image_versions" -> {
                            val iv = node.optJSONObject(key)
                            if (iv != null) {
                                changed += rewriteImageVersions(iv, quality)
                                // additional_candidates contains single preview frames;
                                // recurse to find any nested candidate arrays.
                                changed += walkChildren(iv, quality, skipKey = "candidates")
                            }
                        }
                        "video_versions" -> {
                            val vv = node.optJSONArray(key)
                            if (vv != null && vv.length() > 1) {
                                val chosen = chooseCandidate(vv, quality.maxShortEdge)
                                if (chosen != null) {
                                    val replacement = JSONArray()
                                    replacement.put(chosen)
                                    videoReplacement = replacement
                                }
                            }
                        }
                        else -> {
                            val value = node.opt(key)
                            if (value is JSONObject || value is JSONArray) {
                                changed += walk(value, quality)
                            }
                        }
                    }
                }
                if (videoReplacement != null) {
                    node.put("video_versions", videoReplacement)
                    changed += 1
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val value = node.opt(i)
                    if (value is JSONObject || value is JSONArray) {
                        changed += walk(value, quality)
                    }
                }
            }
        }
        return changed
    }

    private fun walkChildren(node: JSONObject, quality: FeedQuality, skipKey: String): Int {
        var changed = 0
        val it = node.keys()
        while (it.hasNext()) {
            val key = it.next()
            if (key == skipKey) continue
            val value = node.opt(key)
            if (value is JSONObject || value is JSONArray) {
                changed += walk(value, quality)
            }
        }
        return changed
    }

    private fun rewriteImageVersions(iv: JSONObject, quality: FeedQuality): Int {
        val candidates = iv.optJSONArray("candidates") ?: return 0
        if (candidates.length() <= 1) return 0
        val chosen = chooseCandidate(candidates, quality.maxShortEdge) ?: return 0
        val replacement = JSONArray()
        replacement.put(chosen)
        iv.put("candidates", replacement)
        return 1
    }

    private fun chooseCandidate(items: JSONArray, maxShortEdge: Int): JSONObject? {
        var bestFit: JSONObject? = null
        var bestFitEdge = -1
        var smallest: JSONObject? = null
        var smallestEdge = Int.MAX_VALUE
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val edge = shortEdge(item)
            if (edge <= 0) {
                if (smallest == null) smallest = item
                continue
            }
            if (edge < smallestEdge) {
                smallestEdge = edge
                smallest = item
            }
            if (edge <= maxShortEdge && edge > bestFitEdge) {
                bestFitEdge = edge
                bestFit = item
            }
        }
        return bestFit ?: smallest
    }

    private fun shortEdge(obj: JSONObject): Int {
        val w = obj.optInt("width", 0)
        val h = obj.optInt("height", 0)
        return when {
            w > 0 && h > 0 -> minOf(w, h)
            w > 0 -> w
            h > 0 -> h
            else -> 0
        }
    }
}
