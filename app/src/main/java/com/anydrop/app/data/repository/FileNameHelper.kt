package com.anydrop.app.data.repository

/**
 * Pure helpers for duplicate-aware download file naming, extracted out of
 * [LibraryRepository] so they can be unit-tested on the JVM.
 */
object FileNameHelper {

    /**
     * The name before Android numbered it: the gallery saves a second "Song.m4a" as
     * "Song (1).m4a". Works on names with or without their extension.
     */
    fun withoutCopyNumber(name: String): String {
        val dot = name.lastIndexOf('.')
        val ext = if (dot > 0 && name.length - dot <= 6 && name.substring(dot + 1).all { it.isLetterOrDigit() }) name.substring(dot) else ""
        return name.removeSuffix(ext).replace(Regex(""" \(\d+\)$"""), "") + ext
    }

    /** True when gallery entry [displayName] is [fileName] itself or Android's numbered copy of it. */
    fun isGalleryCopyOf(displayName: String, fileName: String): Boolean =
        displayName == fileName || (displayName != withoutCopyNumber(displayName) && withoutCopyNumber(displayName) == fileName)

    /** The " [quality]" and "_N" that end a download's name. */
    private val COPY_TAIL = Regex("""\s*\[[^\[\]]*](_\d+)?$""")

    /**
     * The song title for a video's sound ("Save sound"): the video's file name without its
     * extension, the "[quality]" AnyDrop adds, a second copy's "_N" and the gallery's " (1)".
     */
    fun songTitle(videoName: String): String {
        val name = withoutCopyNumber(videoName)
            .replace(Regex("""\.(mp4|mkv|webm|mov|m4v|3gp|avi)$""", RegexOption.IGNORE_CASE), "")
        return name.replace(COPY_TAIL, "").trim().ifEmpty { name }
    }

    /** True when a file's name (without extension) is exactly `base` or `base_N`. */
    fun matchesCopyBase(nameWithoutExtension: String, base: String): Boolean {
        if (nameWithoutExtension == base) return true
        if (!nameWithoutExtension.startsWith("${base}_")) return false
        val tail = nameWithoutExtension.substring(base.length + 1)
        return tail.isNotBlank() && tail.all { it.isDigit() }
    }

    /**
     * The next free name for a duplicate copy: returns `base` if free, otherwise
     * `base_1`, `base_2`, ... picking the smallest index not already used (so a
     * gap left by a deleted copy gets reused).
     */
    fun nextFreeBase(base: String, occupied: List<String>): String {
        val used = occupied.toSet()
        if (base !in used) return base
        var n = 1
        while ("${base}_$n" in used) n++
        return "${base}_$n"
    }

    /**
     * A name the user typed, made safe as a file name (without extension): characters files
     * can't hold are dropped, spaces tidied, the typed extension (if it is [extension]) removed.
     * Null when nothing usable is left.
     */
    fun cleanName(input: String, extension: String = ""): String? {
        var name = input.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (extension.isNotEmpty() && name.endsWith(".$extension", ignoreCase = true)) {
            name = name.dropLast(extension.length + 1).trimEnd()
        }
        name = name.trimEnd('.').trim()
        return fitBytes(takeWhole(name, 120)).takeIf { it.isNotEmpty() }
    }

    /** Android's limit for one file name, counted in bytes of UTF-8 (not in characters). */
    private const val MAX_NAME_BYTES = 255

    /**
     * The title's share of a file name. The rest is for what a download puts around it, 57
     * bytes at most: " [2160p60clip1h02m03to1h05m10]", "_12", ".mp4" and the
     * ".pending-1234567890-" Android adds to the gallery copy while it is written. 100 Arabic
     * or Latin characters (the only cut there used to be) nearly always fit, so the files
     * saved by older versions still match.
     */
    private const val MAX_TITLE_BYTES = 190

    /** The first [n] chars of [text], one fewer rather than half of an emoji (it is two chars). */
    fun takeWhole(text: String, n: Int): String =
        text.take(if (n in 1 until text.length && text[n - 1].isHighSurrogate()) n - 1 else n)

    /**
     * [text] cut to [maxBytes] bytes of UTF-8, never inside a character: a Japanese letter
     * takes 3 bytes, an emoji 4. Text that fits comes back as it is.
     */
    fun fitBytes(text: String, maxBytes: Int = MAX_TITLE_BYTES): String {
        var bytes = 0
        var end = 0
        while (end < text.length) {
            val point = text.codePointAt(end)
            bytes += when {
                point < 0x80 -> 1
                point < 0x800 -> 2
                point < 0x10000 -> 3
                else -> 4
            }
            if (bytes > maxBytes) return text.substring(0, end).trimEnd()
            end += Character.charCount(point)
        }
        return text
    }

    /**
     * A title as the start of a file name: characters a file can't hold are dropped, spaces
     * tidied, and it is cut to 100 characters and [MAX_TITLE_BYTES] bytes.
     */
    fun titleForFile(title: String): String {
        val clean = whole(title).replace(Regex("[\\\\/:*?\"<>|]"), "").replace(Regex("\\s+"), " ").trim()
        return fitBytes(takeWhole(clean, 100))
    }

    /**
     * [text] without halves of emoji (a cut somewhere landed inside one). A half can't be
     * written in a file name: yt-dlp gets "?" in its place, and the finished file is then not
     * the one the app looks for.
     */
    private fun whole(text: String): String = text.filterIndexed { i, c ->
        !c.isSurrogate() ||
            (c.isHighSurrogate() && text.getOrNull(i + 1)?.isLowSurrogate() == true) ||
            (c.isLowSurrogate() && text.getOrNull(i - 1)?.isHighSurrogate() == true)
    }

    /**
     * [name] ("Title [720p]_2.mp4") as it is when Android can create that file and its
     * ".part", otherwise with a shorter title. The download list can hold such names from
     * older versions, which cut titles by characters only.
     */
    fun creatable(name: String): String {
        if (name.toByteArray().size + ".part".length <= MAX_NAME_BYTES) return name
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        val stem = name.removeSuffix(ext)
        val tail = COPY_TAIL.find(stem)?.value.orEmpty()
        return titleForFile(stem.removeSuffix(tail)) + tail + ext
    }
}