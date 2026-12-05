package com.nuvio.app.features.home

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * Fork: turns a BetterPosters (btttr.cc/configure) link into the poster link the app uses.
 *
 * Accepts:
 *  - the manifest link ("Copy Manifest URL"): https://btttr.cc/<settings>/manifest.json, where
 *    <settings> is the page's choices as JSON, packed (raw deflate) and base64url-encoded. Only the
 *    poster choices are read; anything else in it (lists, account keys) is ignored and never logged.
 *  - the AIOMetadata "Poster URL Pattern" link (already has {imdb_id} in it).
 *
 * The poster link is built exactly like the configure page's own (updateAioUrl):
 *   /poster[-{g|r|n}{q}{a}]/imdb/poster-default/{imdb_id}.jpg[?tag=none&lang=..&rs=..]
 */
internal object ForkBetterPostersLink {
    data class Style(
        val trendTags: Boolean,
        val qualityTags: Boolean,
        val genre: Boolean,
        val rating: Boolean,
        val ageRating: Boolean,
        val language: String,
        val ratingSource: String,
    )

    sealed interface Result {
        data class Ok(val pattern: String, val style: Style?) : Result
        data class Failed(val reason: String) : Result
    }

    val Plain = Style(
        trendTags = false, qualityTags = false, genre = false, rating = false, ageRating = false,
        language = "en", ratingSource = "avg",
    )

    fun read(input: String): Result {
        var link = input.trim().trim('"')
        if (link.isBlank()) return Result.Failed("The link is empty.")
        link = link.replace("%7B", "{").replace("%7D", "}").replace("%7b", "{").replace("%7d", "}")
        if (link.startsWith("stremio://")) link = "https://" + link.removePrefix("stremio://")
        if (!link.startsWith("http")) link = "https://$link"
        if (!link.contains("btttr.cc")) return Result.Failed("That isn't a BetterPosters (btttr.cc) link.")

        if (link.contains("{imdb_id}") || link.contains("{tmdb_id}")) {
            return Result.Ok(link, styleOf(link))
        }
        if (!link.substringBefore('?').endsWith("/manifest.json")) {
            return Result.Failed("Paste the manifest link (ends with manifest.json) from btttr.cc/configure.")
        }
        val origin = link.substringBefore("://") + "://" + link.substringAfter("://").substringBefore('/')
        val packed = link.substringAfter("://").substringAfter('/').substringBefore("/manifest.json")
        if (packed.isBlank() || packed.contains('/')) {
            // A manifest without settings: the page's defaults.
            return Result.Ok(patternFor(origin, defaults()), defaults())
        }
        val json = runCatching { unpack(packed) }.getOrElse {
            return Result.Failed("Couldn't read that link (${it.message ?: "bad data"}).")
        }
        val config = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrElse {
            return Result.Failed("Couldn't read the settings inside that link.")
        }
        val style = styleFrom(config["poster"] as? JsonObject)
        return Result.Ok(patternFor(origin, style), style)
    }

    fun patternFor(origin: String, style: Style): String {
        var base = when {
            style.genre && style.rating -> "poster"
            style.genre -> "poster-g"
            style.rating -> "poster-r"
            else -> "poster-n"
        }
        val suffix = (if (style.qualityTags) "q" else "") + (if (style.ageRating) "a" else "")
        if (suffix.isNotEmpty()) base += if (base.contains('-')) suffix else "-$suffix"
        val params = buildList {
            if (!style.trendTags) add("tag=none")
            if (style.language.isNotBlank() && style.language != "en") add("lang=${style.language}")
            if (style.ratingSource.isNotBlank() && style.ratingSource != "avg") add("rs=${style.ratingSource}")
        }
        return "$origin/$base/imdb/poster-default/{imdb_id}.jpg" + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }

    /** Reads the style back from a poster link (for the settings line and the log). */
    fun styleOf(pattern: String): Style? {
        if (!pattern.contains("btttr.cc")) return null
        val segment = pattern.substringAfter("://").substringAfter('/').substringBefore('/')
        if (!segment.startsWith("poster")) return null
        val flags = segment.removePrefix("poster").removePrefix("-")
        val bottom = flags.firstOrNull()?.takeIf { it == 'g' || it == 'r' || it == 'n' }
        val extras = if (bottom != null) flags.drop(1) else flags
        val query = pattern.substringAfter('?', "").split('&').filter { it.contains('=') }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        return Style(
            trendTags = query["tag"] != "none",
            qualityTags = 'q' in extras,
            genre = bottom == null || bottom == 'g',
            rating = bottom == null || bottom == 'r',
            ageRating = 'a' in extras,
            language = query["lang"] ?: "en",
            ratingSource = query["rs"] ?: "avg",
        )
    }

    fun describe(style: Style?): String {
        if (style == null) return "custom"
        val parts = buildList {
            if (style.trendTags) add("trend tags")
            if (style.qualityTags) add("quality tags")
            if (style.genre) add("genre")
            if (style.rating) add("rating${if (style.ratingSource != "avg") " (${style.ratingSource})" else ""}")
            if (style.ageRating) add("age rating")
            if (style.language != "en") add("language ${style.language}")
        }
        return if (parts.isEmpty()) "plain, no extras" else parts.joinToString(", ")
    }

    private fun defaults() = Style(
        trendTags = true, qualityTags = false, genre = true, rating = true, ageRating = false,
        language = "en", ratingSource = "avg",
    )

    private fun styleFrom(poster: JsonObject?): Style {
        if (poster == null) return defaults()
        fun flag(name: String, default: Boolean) = poster[name]?.jsonPrimitive?.booleanOrNull ?: default
        fun text(name: String, default: String) = poster[name]?.jsonPrimitive?.contentOrNull ?: default
        return Style(
            trendTags = flag("trendTags", true),
            qualityTags = flag("qualityTags", false),
            genre = flag("showGenre", true),
            rating = flag("showRating", true),
            ageRating = flag("ageRating", false),
            language = text("lang", "en"),
            ratingSource = text("ratingSource", "avg"),
        )
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun unpack(packed: String): String {
        var b64 = packed.replace('-', '+').replace('_', '/')
        while (b64.length % 4 != 0) b64 += "="
        val bytes = Base64.Default.decode(b64)
        return RawInflate.inflate(bytes).decodeToString()
    }
}

/** A small raw-DEFLATE decoder (RFC 1951), after zlib's "puff". Only used for the link above. */
internal object RawInflate {
    private val LengthBase = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
    private val LengthExtra = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
    private val DistBase = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
    private val DistExtra = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
    private val CodeOrder = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)

    private class Input(val data: ByteArray) {
        var pos = 0
        var buf = 0
        var cnt = 0
        fun bits(n: Int): Int {
            while (cnt < n) {
                if (pos >= data.size) error("link is cut short")
                buf = buf or ((data[pos++].toInt() and 0xff) shl cnt)
                cnt += 8
            }
            val value = buf and ((1 shl n) - 1)
            buf = buf ushr n
            cnt -= n
            return value
        }
    }

    private class Output {
        var data = ByteArray(1024)
        var size = 0
        fun add(b: Int) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = b.toByte()
        }
        fun bytes() = data.copyOf(size)
    }

    private class Huffman(lengths: IntArray, offset: Int, n: Int) {
        val count = IntArray(16)
        val symbol = IntArray(n)
        init {
            for (i in 0 until n) count[lengths[offset + i]]++
            count[0] = 0
            val offs = IntArray(16)
            for (len in 1 until 15) offs[len + 1] = offs[len] + count[len]
            for (sym in 0 until n) {
                val len = lengths[offset + sym]
                if (len != 0) symbol[offs[len]++] = sym
            }
        }
    }

    private fun decode(input: Input, h: Huffman): Int {
        var code = 0
        var first = 0
        var index = 0
        for (len in 1..15) {
            code = code or input.bits(1)
            val c = h.count[len]
            if (code - c < first) return h.symbol[index + (code - first)]
            index += c
            first += c
            first = first shl 1
            code = code shl 1
        }
        error("bad code")
    }

    fun inflate(data: ByteArray): ByteArray {
        val input = Input(data)
        val out = Output()
        do {
            val last = input.bits(1)
            when (input.bits(2)) {
                0 -> stored(input, out)
                1 -> codes(input, out, fixedLength, fixedDist)
                2 -> dynamic(input, out)
                else -> error("bad block")
            }
        } while (last == 0)
        return out.bytes()
    }

    private fun stored(input: Input, out: Output) {
        input.buf = 0
        input.cnt = 0
        if (input.pos + 4 > input.data.size) error("link is cut short")
        val d = input.data
        val len = (d[input.pos].toInt() and 0xff) or ((d[input.pos + 1].toInt() and 0xff) shl 8)
        input.pos += 4
        if (input.pos + len > d.size) error("link is cut short")
        repeat(len) { out.add(d[input.pos++].toInt() and 0xff) }
    }

    private val fixedLength: Huffman by lazy {
        val lengths = IntArray(288) { sym ->
            when {
                sym < 144 -> 8
                sym < 256 -> 9
                sym < 280 -> 7
                else -> 8
            }
        }
        Huffman(lengths, 0, 288)
    }
    private val fixedDist: Huffman by lazy { Huffman(IntArray(30) { 5 }, 0, 30) }

    private fun dynamic(input: Input, out: Output) {
        val nlen = input.bits(5) + 257
        val ndist = input.bits(5) + 1
        val ncode = input.bits(4) + 4
        val lengths = IntArray(320)
        for (i in 0 until ncode) lengths[CodeOrder[i]] = input.bits(3)
        val lencode = Huffman(lengths, 0, 19)
        lengths.fill(0)
        var index = 0
        while (index < nlen + ndist) {
            var sym = decode(input, lencode)
            if (sym < 16) {
                lengths[index++] = sym
            } else {
                var len = 0
                when (sym) {
                    16 -> {
                        if (index == 0) error("bad lengths")
                        len = lengths[index - 1]
                        sym = 3 + input.bits(2)
                    }
                    17 -> sym = 3 + input.bits(3)
                    else -> sym = 11 + input.bits(7)
                }
                if (index + sym > nlen + ndist) error("bad lengths")
                repeat(sym) { lengths[index++] = len }
            }
        }
        val lengthCodes = Huffman(lengths, 0, nlen)
        val distCodes = Huffman(lengths, nlen, ndist)
        codes(input, out, lengthCodes, distCodes)
    }

    private fun codes(input: Input, out: Output, lencode: Huffman, distcode: Huffman) {
        while (true) {
            var sym = decode(input, lencode)
            if (sym < 256) {
                out.add(sym)
            } else if (sym == 256) {
                return
            } else {
                sym -= 257
                if (sym >= 29) error("bad length")
                val len = LengthBase[sym] + input.bits(LengthExtra[sym])
                val dsym = decode(input, distcode)
                if (dsym >= 30) error("bad distance")
                val dist = DistBase[dsym] + input.bits(DistExtra[dsym])
                if (dist > out.size) error("bad distance")
                repeat(len) { out.add(out.data[out.size - dist].toInt() and 0xff) }
            }
        }
    }
}
