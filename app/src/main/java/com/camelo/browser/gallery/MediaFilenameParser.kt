package com.camelo.browser.gallery

enum class ParseConfidence {
    HIGH,
    SUGGESTION,
    UNKNOWN,
}

data class ParsedMediaInfo(
    val displayTitle: String,
    val extension: String,
    val mediaType: String,
    val fileStatus: String,
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val suggestedSeriesName: String? = null,
    val suggestedSeasonNumber: Int? = null,
    val suggestedEpisodeNumber: Int? = null,
    val confidence: ParseConfidence = ParseConfidence.UNKNOWN,
)

/**
 * Lightweight local filename parser for CAMELO Gallery.
 * Strictly offline — recognizes common English and Arabic episode/season formats
 * and falls back to NEEDS_REVIEW when uncertain rather than misclassifying.
 */
object MediaFilenameParser {

    val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts", "flv", "wmv",
    )

    val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma",
    )

    val SUPPORTED_SUBTITLE_EXTENSIONS = setOf(
        "srt", "vtt", "ass", "ssa", "ttml",
    )

    private val PARTIAL_EXTENSIONS = setOf(
        "crdownload", "part", "tmp", "download", "pending", "incomplete", "temp",
    )

    private val NOISE_TOKENS_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\]()])(2160p|1080p|720p|480p|360p|4k|uhd|fhd|hd|sd|web[\s._\-]?dl|webrip|bluray|bdrip|brrip|hdtv|dvdrip|remux|x264|x265|h\.?264|h\.?265|hevc|av1|aac|ac3|eac3|dts|hdr|hdr10|10bit|8bit|dual[\s._\-]?audio|multi|arabic|eng|sub|subbed|dubbed|مترجم|مدبلج|جودة|عالية)(?=$|[\s._\-\[\]()])""",
    )

    // Pattern 1: S01E02, S1.E2, S01_E02, S01 - E02
    private val SEASON_EPISODE_REGEX = Regex(
        """(?i)^(.*?)[\s._\-]*\bS(\d{1,2})[\s._\-]*E(\d{1,4})(?:E\d{1,4})?(?:\b|[\s._\-]|$)""",
    )

    // Pattern 2: 1x02, 01x02
    private val X_FORMAT_REGEX = Regex(
        """(?i)^(.*?)[\s._\-]*\b(\d{1,2})x(\d{1,4})\b""",
    )

    // Pattern 3: Season 1 Episode 04, Season.1.Ep.4
    private val VERBOSE_EN_REGEX = Regex(
        """(?i)^(.*?)[\s._\-]*\bseason[\s._\-]*(\d{1,2})[\s._\-]*(?:episode|ep)[\s._\-]*(\d{1,4})\b""",
    )

    // Pattern 4: Arabic الموسم 1 الحلقة 02 / موسم_1_حلقة_2
    private val VERBOSE_AR_REGEX = Regex(
        """^(.*?)[\s._\-]*(?:ال)?موسم[\s._\-]*(\d{1,2})[\s._\-]*(?:ال)?حلقة[\s._\-]*(\d{1,4})(?:\b|[\s._\-]|$)""",
    )

    // Pattern 5: Arabic episode only: اسم_المسلسل_الحلقة_05 / حلقة 5
    private val EPISODE_AR_REGEX = Regex(
        """^(.*?)[\s._\-]*(?:ال)?حلقة[\s._\-]*(\d{1,4})(?:\b|[\s._\-]|$)""",
    )

    // Pattern 6: English episode only: Show Episode 04 / Show Ep 04 / Show E04
    private val EPISODE_EN_REGEX = Regex(
        """(?i)^(.*?)[\s._\-]+\b(?:episode|ep)[\s._\-]*(\d{1,4})\b""",
    )

    // Ambiguous bare trailing number: Show_04, Anime - 12 (never auto-confirmed!)
    private val BARE_EPISODE_NUMBER_REGEX = Regex(
        """^(.*?)[\s._\-]+(\d{1,3})$""",
    )

    private val GENERIC_FILENAME_REGEX = Regex(
        """(?i)^(vid|video|mov|movie|file|download|media|clip|videoplayback|untitled|recording|cam|screen)[\s._\-]*\d*.*$""",
    )

    private val YEAR_REGEX = Regex("""(?<!\d)(19\d{2}|20\d{2})(?!\d)""")

    fun extractExtension(fileName: String): String {
        val lastDot = fileName.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == fileName.length - 1) return ""
        return fileName.substring(lastDot + 1).lowercase().trim()
    }

    fun isPartialOrTempFile(fileName: String): Boolean {
        val ext = extractExtension(fileName)
        return ext in PARTIAL_EXTENSIONS
    }

    fun isSupportedVideo(fileName: String, mimeType: String? = null): Boolean {
        if (isPartialOrTempFile(fileName)) return false
        val ext = extractExtension(fileName)
        if (ext in SUPPORTED_VIDEO_EXTENSIONS) return true
        val normalizedMime = mimeType?.lowercase()?.trim().orEmpty()
        return normalizedMime.startsWith("video/")
    }

    fun isSupportedAudio(fileName: String, mimeType: String? = null): Boolean {
        if (isPartialOrTempFile(fileName)) return false
        val ext = extractExtension(fileName)
        if (ext in SUPPORTED_AUDIO_EXTENSIONS) return true
        val normalizedMime = mimeType?.lowercase()?.trim().orEmpty()
        return normalizedMime.startsWith("audio/")
    }

    fun isSupportedMedia(fileName: String, mimeType: String? = null): Boolean {
        return isSupportedVideo(fileName, mimeType) || isSupportedAudio(fileName, mimeType)
    }

    fun isSupportedSubtitle(fileName: String): Boolean {
        return extractExtension(fileName) in SUPPORTED_SUBTITLE_EXTENSIONS
    }

    fun normalizeSeriesKey(rawTitle: String): String {
        return rawTitle
            .trim()
            .lowercase()
            .replace(Regex("""[\s._\-]+"""), " ")
            .trim()
    }

    fun parse(fileName: String, mimeType: String? = null): ParsedMediaInfo {
        val ext = extractExtension(fileName)
        val rawBase = if (ext.isNotEmpty() && fileName.endsWith(".$ext", ignoreCase = true)) {
            fileName.dropLast(ext.length + 1)
        } else {
            fileName
        }.trim()

        val isAudio = isSupportedAudio(fileName, mimeType) && !isSupportedVideo(fileName, mimeType)

        // Normalize Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩) to ASCII digits for parsing
        val normalizedBase = convertArabicDigits(rawBase)

        // Try high-confidence episode patterns first
        matchSeasonEpisode(normalizedBase, SEASON_EPISODE_REGEX)?.let { (series, season, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, season, ep)
        }
        matchSeasonEpisode(normalizedBase, X_FORMAT_REGEX)?.let { (series, season, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, season, ep)
        }
        matchSeasonEpisode(normalizedBase, VERBOSE_EN_REGEX)?.let { (series, season, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, season, ep)
        }
        matchSeasonEpisode(normalizedBase, VERBOSE_AR_REGEX)?.let { (series, season, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, season, ep)
        }
        matchEpisodeOnly(normalizedBase, EPISODE_AR_REGEX)?.let { (series, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, 1, ep)
        }
        matchEpisodeOnly(normalizedBase, EPISODE_EN_REGEX)?.let { (series, ep) ->
            return buildEpisodeOrReview(rawBase, ext, series, 1, ep)
        }

        // Audio files without explicit episode pattern
        if (isAudio) {
            val cleanedAudio = cleanTitle(rawBase).ifBlank { rawBase.ifBlank { fileName } }
            return ParsedMediaInfo(
                displayTitle = cleanedAudio,
                extension = ext,
                mediaType = GalleryMediaType.AUDIO,
                fileStatus = GalleryFileStatus.AVAILABLE,
                confidence = ParseConfidence.HIGH,
            )
        }

        // Check ambiguous bare trailing number (suggest episode, keep in NEEDS_REVIEW)
        val cleanedWithoutNoise = cleanTitle(normalizedBase)
        if (GENERIC_FILENAME_REGEX.matches(normalizedBase.trim()) ||
            cleanedWithoutNoise.all { it.isDigit() || it.isWhitespace() } ||
            cleanedWithoutNoise.length < 2
        ) {
            return ParsedMediaInfo(
                displayTitle = cleanTitle(rawBase).ifBlank { rawBase.ifBlank { fileName } },
                extension = ext,
                mediaType = GalleryMediaType.UNCLASSIFIED,
                fileStatus = GalleryFileStatus.NEEDS_REVIEW,
                confidence = ParseConfidence.UNKNOWN,
            )
        }

        val bareMatch = BARE_EPISODE_NUMBER_REGEX.find(cleanedWithoutNoise)
        if (bareMatch != null) {
            val maybeTitle = bareMatch.groupValues[1].trim()
            val maybeNum = bareMatch.groupValues[2].toIntOrNull()
            val isYear = maybeNum != null && maybeNum in 1900..2099
            if (maybeTitle.length >= 2 && maybeNum != null && !isYear) {
                return ParsedMediaInfo(
                    displayTitle = cleanedWithoutNoise,
                    extension = ext,
                    mediaType = GalleryMediaType.UNCLASSIFIED,
                    fileStatus = GalleryFileStatus.NEEDS_REVIEW,
                    suggestedSeriesName = maybeTitle,
                    suggestedSeasonNumber = 1,
                    suggestedEpisodeNumber = maybeNum,
                    confidence = ParseConfidence.SUGGESTION,
                )
            }
        }

        // If it contains a 4-digit year, treat as a likely movie; otherwise keep clean title as movie
        val hasYear = YEAR_REGEX.containsMatchIn(rawBase)
        val finalTitle = cleanedWithoutNoise.ifBlank { rawBase.ifBlank { fileName } }
        return ParsedMediaInfo(
            displayTitle = finalTitle,
            extension = ext,
            mediaType = if (hasYear || finalTitle.isNotBlank()) GalleryMediaType.MOVIE else GalleryMediaType.UNCLASSIFIED,
            fileStatus = if (hasYear || finalTitle.isNotBlank()) GalleryFileStatus.AVAILABLE else GalleryFileStatus.NEEDS_REVIEW,
            confidence = if (hasYear) ParseConfidence.HIGH else ParseConfidence.SUGGESTION,
        )
    }

    private fun matchSeasonEpisode(input: String, regex: Regex): Triple<String, Int, Int>? {
        val match = regex.find(input) ?: return null
        val rawSeries = cleanTitle(match.groupValues[1])
        val season = match.groupValues[2].toIntOrNull() ?: return null
        val episode = match.groupValues[3].toIntOrNull() ?: return null
        if (season < 0 || episode < 0) return null
        return Triple(rawSeries, season, episode)
    }

    private fun matchEpisodeOnly(input: String, regex: Regex): Pair<String, Int>? {
        val match = regex.find(input) ?: return null
        val rawSeries = cleanTitle(match.groupValues[1])
        val episode = match.groupValues[2].toIntOrNull() ?: return null
        if (episode < 0) return null
        return rawSeries to episode
    }

    private fun buildEpisodeOrReview(
        rawBase: String,
        ext: String,
        seriesName: String,
        season: Int,
        episode: Int,
    ): ParsedMediaInfo {
        if (seriesName.isBlank()) {
            return ParsedMediaInfo(
                displayTitle = cleanTitle(rawBase).ifBlank { rawBase },
                extension = ext,
                mediaType = GalleryMediaType.UNCLASSIFIED,
                fileStatus = GalleryFileStatus.NEEDS_REVIEW,
                suggestedSeasonNumber = season,
                suggestedEpisodeNumber = episode,
                confidence = ParseConfidence.SUGGESTION,
            )
        }
        val epLabel = formatEpisodeCode(season, episode)
        return ParsedMediaInfo(
            displayTitle = "$seriesName • $epLabel",
            extension = ext,
            mediaType = GalleryMediaType.EPISODE,
            fileStatus = GalleryFileStatus.AVAILABLE,
            seriesName = seriesName,
            seasonNumber = season,
            episodeNumber = episode,
            confidence = ParseConfidence.HIGH,
        )
    }

    fun formatEpisodeCode(seasonNumber: Int?, episodeNumber: Int?): String {
        val s = (seasonNumber ?: 1).toString().padStart(2, '0')
        val e = (episodeNumber ?: 0).toString().padStart(2, '0')
        return "S${s}E${e}"
    }

    fun cleanTitle(raw: String): String {
        var cleaned = raw
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\((?!(?:19|20)\d{2}\))[^)]*\)"""), " ")
        cleaned = NOISE_TOKENS_REGEX.replace(cleaned, " ")
        cleaned = cleaned
            .replace('.', ' ')
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned
    }

    private fun convertArabicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Strict numeric comparator for episodes within or across seasons.
     * Never sorts alphabetically or by download timestamp.
     */
    val episodeNumericComparator: Comparator<GalleryMediaItemEntity> =
        compareBy<GalleryMediaItemEntity>(
            { it.seasonNumber ?: Int.MAX_VALUE },
            { it.episodeNumber ?: Int.MAX_VALUE },
            { it.displayTitle.lowercase() },
        )
}
