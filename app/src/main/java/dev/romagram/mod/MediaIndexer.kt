package dev.romagram.mod

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class MediaSlide(val imageUrl: String?, val videoUrl: String?)

data class MediaEntry(
    val key: String,
    val username: String,
    val aliases: Set<String>,
    val fullName: String,
    val caption: String,
    val mediaType: Int,
    val imageUrl: String?,
    val videoUrl: String?,
    val slides: List<MediaSlide>,
    val matchPaths: Set<String>,
    val order: Long,
    val addedAt: Long,
    val lowerFullName: String = fullName.lowercase(Locale.US),
    val normalizedCaption: String = MediaIndexer.normalizeCaption(caption)
)

data class ScoredMedia(val entry: MediaEntry, val score: Int, val order: Long)

/** Bounded LRU directory mapping user IDs to usernames with batch updates. */
class UserDirectory(private val maxSize: Int = 4000) {
    private val map = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > maxSize
    }

    @Synchronized
    fun putAll(entries: Map<String, String>) {
        if (entries.isEmpty()) return
        for ((id, username) in entries) {
            map[id] = username
        }
    }

    @Synchronized
    fun lookup(id: String): String? = map[id]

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
    fun clear() {
        map.clear()
    }
}

/** Bounded insertion-order LRU cache of recent media entries for downloads. */
class MediaCache(private val maxSize: Int = 300) {
    private val map = LinkedHashMap<String, MediaEntry>(64)
    private var order = 0L

    @Synchronized
    fun putAll(entries: List<MediaEntry>) {
        if (entries.isEmpty()) return
        for (i in entries.indices) {
            val entry = entries[i]
            map.remove(entry.key)
            map[entry.key] = entry.copy(order = ++order)
            while (map.size > maxSize) {
                val it = map.entries.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                } else {
                    break
                }
            }
        }
    }

    @Synchronized
    fun snapshotDescending(): List<MediaEntry> {
        if (map.isEmpty()) return emptyList()
        val list = ArrayList<MediaEntry>(map.size)
        for (entry in map.values) list.add(entry)
        list.reverse()
        return list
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
    fun clear() {
        map.clear()
    }
}

/** Bounded LRU directory mapping usernames, user IDs and thumbnail paths to HD avatar URLs. */
class AvatarDirectory(private val maxSize: Int = 2000) {
    private val byUsername = lruMap()
    private val byUserId = lruMap()
    private val byThumbPath = lruMap()

    private fun lruMap() = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > maxSize
    }

    @Synchronized
    fun putAll(
        usernames: Map<String, String>,
        userIds: Map<String, String>,
        thumbPaths: Map<String, String>
    ) {
        for ((k, v) in usernames) byUsername[k] = v
        for ((k, v) in userIds) byUserId[k] = v
        for ((k, v) in thumbPaths) byThumbPath[k] = v
    }

    @Synchronized
    fun lookupByUsername(username: String?): String? {
        if (username.isNullOrEmpty()) return null
        return byUsername[username.lowercase(Locale.US)]
    }

    @Synchronized
    fun lookupByUserId(userId: String?): String? {
        if (userId.isNullOrEmpty()) return null
        return byUserId[userId]
    }

    @Synchronized
    fun lookupByThumbPath(pathKey: String?): String? {
        if (pathKey.isNullOrEmpty()) return null
        return byThumbPath[pathKey]
    }

    @Synchronized
    fun size(): Int = byUsername.size

    @Synchronized
    fun trimTo(limit: Int) {
        val target = limit.coerceAtLeast(0)
        trimMap(byUsername, target)
        trimMap(byUserId, target)
        trimMap(byThumbPath, target)
    }

    private fun trimMap(map: LinkedHashMap<String, String>, target: Int) {
        val it = map.entries.iterator()
        while (map.size > target && it.hasNext()) {
            it.next()
            it.remove()
        }
    }

    @Synchronized
    fun clear() {
        byUsername.clear()
        byUserId.clear()
        byThumbPath.clear()
    }
}

/**
 * Pure-JVM media indexer and candidate scorer. Skips heavy non-user JSON
 * subtrees, batches UserDirectory writes to a single lock per response, and
 * reuses already-parsed JSONObjects whenever the response transformer ran.
 */
object MediaIndexer {
    private val USER_ID_KEYS = arrayOf("pk", "id", "strong_id__", "pk_id")
    private val ALIAS_ARRAY_KEYS = arrayOf(
        "coauthor_producers",
        "invited_coauthor_producers",
        "sponsor_tags",
        "usertags"
    )
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeCaption(caption: String): String =
        if (caption.isEmpty()) "" else caption.replace(WHITESPACE_REGEX, " ").trim().lowercase(Locale.US)

    private fun avatarPathKey(url: String): String {
        val q = url.indexOf('?')
        val h = url.indexOf('#')
        val end = when {
            q >= 0 && h >= 0 -> minOf(q, h)
            q >= 0 -> q
            h >= 0 -> h
            else -> url.length
        }
        return if (end == url.length) url else url.substring(0, end)
    }

    private fun bestHdAvatarUrl(node: JSONObject): String? {
        val hdInfoUrl = node.optJSONObject("hd_profile_pic_url_info")?.optString("url", "")
        if (!hdInfoUrl.isNullOrEmpty() && hdInfoUrl.startsWith("http")) return hdInfoUrl
        val hdVersions = node.optJSONArray("hd_profile_pic_versions")
        if (hdVersions != null) {
            var best: String? = null
            var bestArea = -1L
            for (i in 0 until hdVersions.length()) {
                val o = hdVersions.optJSONObject(i) ?: continue
                val u = o.optString("url", "")
                if (u.isEmpty() || !u.startsWith("http")) continue
                val area = o.optInt("width", 0).toLong() * o.optInt("height", 0).toLong()
                if (area > bestArea) {
                    bestArea = area
                    best = u
                }
            }
            if (best != null) return best
        }
        val pic = node.optString("profile_pic_url", "")
        return if (pic.startsWith("http")) pic else null
    }

    fun indexParsedDocs(
        url: String,
        docs: List<JSONObject>,
        mediaCache: MediaCache,
        userDirectory: UserDirectory,
        avatarDirectory: AvatarDirectory? = null
    ): Int {
        if (docs.isEmpty()) return 0
        val directorySource = isDirectorySource(url)
        val localUsers = HashMap<String, String>()
        val avatarByUser = if (avatarDirectory != null) HashMap<String, String>() else null
        val avatarById = if (avatarDirectory != null) HashMap<String, String>() else null
        val avatarByThumb = if (avatarDirectory != null) HashMap<String, String>() else null
        for (i in docs.indices) {
            collectUsers(docs[i], localUsers, avatarByUser, avatarById, avatarByThumb)
        }
        val found = ArrayList<MediaEntry>()
        for (i in docs.indices) {
            walkMedia(docs[i], "", "", localUsers, userDirectory, found)
        }
        if (localUsers.isNotEmpty() && (directorySource || found.isNotEmpty())) {
            userDirectory.putAll(localUsers)
        }
        if (avatarDirectory != null &&
            (!avatarByUser.isNullOrEmpty() || !avatarById.isNullOrEmpty() || !avatarByThumb.isNullOrEmpty())
        ) {
            avatarDirectory.putAll(
                avatarByUser ?: emptyMap(),
                avatarById ?: emptyMap(),
                avatarByThumb ?: emptyMap()
            )
        }
        if (found.isNotEmpty()) {
            mediaCache.putAll(found)
        }
        return found.size
    }

    fun indexRawBytes(
        url: String,
        bytes: ByteArray,
        length: Int,
        mediaCache: MediaCache,
        userDirectory: UserDirectory,
        avatarDirectory: AvatarDirectory? = null
    ): Int {
        if (length <= 0) return 0
        val text = String(bytes, 0, length, Charsets.UTF_8)
        val textLen = text.length
        val directorySource = isDirectorySource(url)
        val localUsers = HashMap<String, String>()
        val avatarByUser = if (avatarDirectory != null) HashMap<String, String>() else null
        val avatarById = if (avatarDirectory != null) HashMap<String, String>() else null
        val avatarByThumb = if (avatarDirectory != null) HashMap<String, String>() else null
        val found = ArrayList<MediaEntry>()
        var pos = 0
        while (pos <= textLen) {
            val nl = text.indexOf('\n', pos)
            val end = if (nl >= 0) nl else textLen
            if (!isBlankRange(text, pos, end)) {
                val hasMediaHints = containsRange(text, pos, end, "\"image_versions2\"") ||
                    containsRange(text, pos, end, "\"video_versions\"") ||
                    containsRange(text, pos, end, "\"carousel_media\"")
                val hasUserHint = (directorySource && containsRange(text, pos, end, "\"username\"")) ||
                    (avatarDirectory != null && containsRange(text, pos, end, "\"hd_profile_pic_url_info\""))
                if (hasMediaHints || hasUserHint) {
                    val line = if (pos == 0 && end == textLen) text else text.substring(pos, end)
                    val root = try {
                        JSONObject(line)
                    } catch (_: Throwable) {
                        if (nl < 0) break
                        pos = nl + 1
                        continue
                    }
                    collectUsers(root, localUsers, avatarByUser, avatarById, avatarByThumb)
                    if (hasMediaHints) {
                        walkMedia(root, "", "", localUsers, userDirectory, found)
                    }
                }
            }
            if (nl < 0) break
            pos = nl + 1
        }
        if (localUsers.isNotEmpty()) {
            userDirectory.putAll(localUsers)
        }
        if (avatarDirectory != null &&
            (!avatarByUser.isNullOrEmpty() || !avatarById.isNullOrEmpty() || !avatarByThumb.isNullOrEmpty())
        ) {
            avatarDirectory.putAll(
                avatarByUser ?: emptyMap(),
                avatarById ?: emptyMap(),
                avatarByThumb ?: emptyMap()
            )
        }
        if (found.isNotEmpty()) {
            mediaCache.putAll(found)
        }
        return found.size
    }

    private fun isDirectorySource(url: String): Boolean =
        url.contains("/api/v1/feed/") || url.contains("/api/v1/clips/") ||
            url.contains("/api/v1/users/") || url.contains("/api/v1/discover/")

    private fun shouldSkipUserSubtree(key: String): Boolean = when (key) {
        "image_versions2",
        "image_versions",
        "video_versions",
        "candidates",
        "client_hints",
        "scrubber_spritesheet_info_candidates",
        "additional_candidates",
        "thumbnails" -> true
        else -> false
    }

    private fun shouldSkipMediaSubtree(key: String): Boolean = when (key) {
        "client_hints",
        "scrubber_spritesheet_info_candidates",
        "thumbnails" -> true
        else -> false
    }

    private fun collectUsers(
        node: Any?,
        localUsers: HashMap<String, String>,
        avatarByUser: HashMap<String, String>? = null,
        avatarById: HashMap<String, String>? = null,
        avatarByThumb: HashMap<String, String>? = null
    ) {
        when (node) {
            is JSONObject -> {
                val un = node.optString("username", "")
                val hdUrl = if (avatarByUser != null) bestHdAvatarUrl(node) else null
                if (un.isNotEmpty() && !un.startsWith("http")) {
                    for (i in USER_ID_KEYS.indices) {
                        val v = node.optString(USER_ID_KEYS[i], "")
                        if (v.isNotEmpty() && v != "0" && !localUsers.containsKey(v)) {
                            localUsers[v] = un
                        }
                        if (hdUrl != null && v.isNotEmpty() && v != "0") {
                            avatarById?.put(v, hdUrl)
                        }
                    }
                    if (hdUrl != null) {
                        avatarByUser?.put(un.lowercase(Locale.US), hdUrl)
                    }
                }
                if (hdUrl != null) {
                    val thumb = node.optString("profile_pic_url", "")
                    if (thumb.startsWith("http")) {
                        avatarByThumb?.put(avatarPathKey(thumb), hdUrl)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (shouldSkipUserSubtree(key)) continue
                    val value = node.opt(key)
                    if (value is JSONObject || value is JSONArray) {
                        collectUsers(value, localUsers, avatarByUser, avatarById, avatarByThumb)
                    }
                }
            }
            is JSONArray -> {
                val len = node.length()
                for (i in 0 until len) {
                    val value = node.opt(i)
                    if (value is JSONObject || value is JSONArray) {
                        collectUsers(value, localUsers, avatarByUser, avatarById, avatarByThumb)
                    }
                }
            }
        }
    }

    private fun resolveUserFromObject(
        u: JSONObject?,
        localUsers: HashMap<String, String>,
        userDirectory: UserDirectory
    ): String {
        if (u == null) return ""
        val direct = u.optString("username", "")
        if (direct.isNotEmpty()) return direct
        for (i in USER_ID_KEYS.indices) {
            val v = u.optString(USER_ID_KEYS[i], "")
            if (v.isEmpty() || v == "0") continue
            localUsers[v]?.let { return it }
            userDirectory.lookup(v)?.let { return it }
            val underscore = v.indexOf('_')
            if (underscore > 0) {
                val prefix = v.substring(0, underscore)
                localUsers[prefix]?.let { return it }
                userDirectory.lookup(prefix)?.let { return it }
            }
        }
        return ""
    }

    private fun walkMedia(
        node: Any?,
        inheritedUser: String,
        inheritedFull: String,
        localUsers: HashMap<String, String>,
        userDirectory: UserDirectory,
        out: MutableList<MediaEntry>
    ) {
        when (node) {
            is JSONArray -> {
                val len = node.length()
                for (i in 0 until len) {
                    val value = node.opt(i)
                    if (value is JSONObject || value is JSONArray) {
                        walkMedia(value, inheritedUser, inheritedFull, localUsers, userDirectory, out)
                    }
                }
            }
            is JSONObject -> {
                var user = inheritedUser
                var full = inheritedFull
                val u = node.optJSONObject("user")
                if (u != null) {
                    val un = resolveUserFromObject(u, localUsers, userDirectory)
                    // Keep the inherited (container) owner when present: story items
                    // may carry a different/reshared user inside the item object.
                    if (un.isNotEmpty() && user.isEmpty()) user = un
                    val fn = u.optString("full_name", "")
                    if (fn.isNotEmpty() && full.isEmpty()) full = fn
                }
                val entry = tryBuildMediaEntry(node, user, full, localUsers, userDirectory)
                if (entry != null) {
                    out.add(entry)
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (shouldSkipMediaSubtree(key)) continue
                    val value = node.opt(key)
                    if (value is JSONObject || value is JSONArray) {
                        walkMedia(value, user, full, localUsers, userDirectory, out)
                    }
                }
            }
        }
    }

    private fun tryBuildMediaEntry(
        node: JSONObject,
        user: String,
        full: String,
        localUsers: HashMap<String, String>,
        userDirectory: UserDirectory
    ): MediaEntry? {
        val image = bestImageUrl(node.optJSONObject("image_versions2"))
        val video = bestVideoUrl(node.optJSONArray("video_versions"))
        val carousel = node.optJSONArray("carousel_media")
        val hasCarousel = carousel != null && carousel.length() > 0
        if (image == null && video == null && !hasCarousel) return null
        // Only real media entries carry media_type; this skips client_hints
        // resource descriptors that have video_versions but no media metadata.
        if (!node.has("media_type")) return null
        val pk = node.optString("pk", "").ifEmpty {
            node.optString("strong_id__", "")
        }.ifEmpty {
            node.optString("id", "")
        }
        if (pk.isEmpty()) return null

        val slides = ArrayList<MediaSlide>()
        if (hasCarousel) {
            for (i in 0 until carousel!!.length()) {
                val slide = carousel.optJSONObject(i) ?: continue
                val si = bestImageUrl(slide.optJSONObject("image_versions2"))
                val sv = bestVideoUrl(slide.optJSONArray("video_versions"))
                if (si != null || sv != null) slides.add(MediaSlide(si, sv))
            }
        }
        if (slides.isEmpty() && (image != null || video != null)) {
            slides.add(MediaSlide(image, video))
        }
        if (slides.isEmpty()) return null

        val caption = extractCaption(node.opt("caption"))
        val aliases = LinkedHashSet<String>()
        val matchPaths = LinkedHashSet<String>()

        fun addUrlPath(u: String?) {
            if (u.isNullOrEmpty()) return
            if (u.startsWith("http://") || u.startsWith("https://")) {
                val q = u.indexOf('?')
                matchPaths.add(if (q >= 0) u.substring(0, q) else u)
            }
        }

        fun addCandidates(ivObj: JSONObject?) {
            val cands = ivObj?.optJSONArray("candidates") ?: return
            for (i in 0 until cands.length()) {
                addUrlPath(cands.optJSONObject(i)?.optString("url", ""))
            }
        }

        fun addVideos(vv: JSONArray?) {
            if (vv == null) return
            for (i in 0 until vv.length()) {
                addUrlPath(vv.optJSONObject(i)?.optString("url", ""))
            }
        }

        addCandidates(node.optJSONObject("image_versions2"))
        addVideos(node.optJSONArray("video_versions"))
        if (hasCarousel) {
            for (i in 0 until carousel!!.length()) {
                val slide = carousel.optJSONObject(i) ?: continue
                addCandidates(slide.optJSONObject("image_versions2"))
                addVideos(slide.optJSONArray("video_versions"))
            }
        }

        val owner = user.lowercase(Locale.US)
        if (owner.isNotEmpty() && owner != "unknown") aliases.add(owner)

        fun addAlias(obj: JSONObject?) {
            val un = resolveUserFromObject(obj, localUsers, userDirectory)
            if (un.isNotEmpty()) aliases.add(un.lowercase(Locale.US))
        }

        addAlias(node.optJSONObject("user"))
        addAlias(node.optJSONObject("owner"))
        for (k in ALIAS_ARRAY_KEYS.indices) {
            val arr = node.optJSONArray(ALIAS_ARRAY_KEYS[k]) ?: continue
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                addAlias(o.optJSONObject("user") ?: o)
            }
        }

        val now = System.currentTimeMillis()
        return MediaEntry(
            key = pk,
            username = user.ifEmpty { "unknown" },
            aliases = aliases,
            fullName = full,
            caption = caption,
            mediaType = node.optInt("media_type", 0),
            imageUrl = image,
            videoUrl = video,
            slides = slides,
            matchPaths = matchPaths,
            order = 0L,
            addedAt = now
        )
    }

    fun bestImageUrl(iv: JSONObject?): String? {
        if (iv == null) return null
        val cands = iv.optJSONArray("candidates") ?: return null
        var best: String? = null
        var bestArea = -1L
        for (i in 0 until cands.length()) {
            val o = cands.optJSONObject(i) ?: continue
            val url = o.optString("url", "")
            if (url.isEmpty()) continue
            val area = o.optInt("width", 0).toLong() * o.optInt("height", 0).toLong()
            if (area > bestArea) {
                bestArea = area
                best = url
            }
        }
        return best
    }

    fun bestVideoUrl(videos: JSONArray?): String? {
        if (videos == null) return null
        var best: String? = null
        var bestScore = -1L
        for (i in 0 until videos.length()) {
            val o = videos.optJSONObject(i) ?: continue
            val url = o.optString("url", "")
            if (url.isEmpty()) continue
            val area = o.optInt("width", 0).toLong() * o.optInt("height", 0).toLong()
            val bandwidth = o.optLong("bandwidth", 0L)
            val score = area * 1000 + (bandwidth % 1000)
            if (score > bestScore) {
                bestScore = score
                best = url
            }
        }
        return best
    }

    private fun extractCaption(caption: Any?): String = when (caption) {
        is String -> caption
        is JSONObject -> caption.optString("text", "")
        else -> ""
    }.trim()

    fun scoreCandidates(entries: List<MediaEntry>, visible: List<String>): List<ScoredMedia> {
        if (visible.isEmpty() || entries.isEmpty()) return emptyList()
        val lower = ArrayList<String>(visible.size)
        for (i in visible.indices) lower.add(visible[i].lowercase(Locale.US))
        val joined = lower.joinToString("\n")
        val result = ArrayList<ScoredMedia>()
        for (e in entries) {
            var score = 0
            var aliasHit = false
            for (alias in e.aliases) {
                if (alias.length < 2) continue
                val hit = if (alias.length >= 4) {
                    lower.any { it.contains(alias) }
                } else {
                    lower.any { it == alias || it.contains(" $alias ") || it.contains("@$alias") }
                }
                if (hit) {
                    aliasHit = true
                    break
                }
            }
            if (aliasHit) score += 100
            val fn = e.lowerFullName
            if (fn.length >= 4 && lower.any { it.contains(fn) }) score += 50
            val cap = e.normalizedCaption
            if (cap.length >= 10) {
                val snippet = cap.take(minOf(30, cap.length))
                if (joined.contains(snippet)) {
                    score += 80
                } else if (cap.length > 30) {
                    val start = cap.length / 3
                    val mid = cap.substring(start, minOf(cap.length, start + 20))
                    if (mid.length >= 10 && joined.contains(mid)) score += 50
                }
            }
            if (score > 0) result.add(ScoredMedia(e, score, e.order))
        }
        return result.sortedWith(
            compareByDescending<ScoredMedia> { it.score }.thenByDescending { it.order }
        )
    }

    fun formatEntryLabel(e: MediaEntry): String {
        val type = when {
            e.slides.size > 1 -> "carousel ${e.slides.size}"
            !e.videoUrl.isNullOrEmpty() -> "video"
            else -> "photo"
        }
        val cap = e.caption.replace(WHITESPACE_REGEX, " ").trim().take(40).ifEmpty { e.key.takeLast(8) }
        return "@${e.username} — $cap [$type]"
    }

    private fun isBlankRange(s: String, start: Int, end: Int): Boolean {
        for (i in start until end) {
            if (!s[i].isWhitespace()) return false
        }
        return true
    }

    private fun containsRange(s: String, start: Int, end: Int, needle: String): Boolean {
        val idx = s.indexOf(needle, start)
        return idx >= 0 && idx + needle.length <= end
    }
}
