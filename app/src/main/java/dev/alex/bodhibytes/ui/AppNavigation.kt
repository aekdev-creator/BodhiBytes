package dev.alex.bodhibytes.ui

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.alex.bodhibytes.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class Lesson(
    val id: Int,
    val title: String,
    val summary: String,
    val content: String = "",
    val blocks: List<StructuredBlock> = emptyList(),
    val category: String? = null,
    val order: Int? = null
) {
    fun searchableText(): String {
        if (content.isNotBlank()) return content
        return blocks.joinToString("\n\n") { block ->
            when (block) {
                is StructuredBlock.Paragraph -> block.text
                is StructuredBlock.Heading -> block.text
                is StructuredBlock.NumberedCard -> "${block.number}. ${block.title}:${block.body}"
                is StructuredBlock.KeyValueCard -> "${block.term}:${block.definition.replace("|||", "\n")}"
                is StructuredBlock.Verse -> block.lines.joinToString("\n")
                is StructuredBlock.Quote -> block.text
                is StructuredBlock.SourceNote -> block.text
            }
        }
    }
}

@Serializable
sealed interface StructuredBlock {
    @Serializable
    @SerialName("heading")
    data class Heading(val text: String) : StructuredBlock

    @Serializable
    @SerialName("numbered_card")
    data class NumberedCard(
        val number: String,
        val title: String,
        val body: String
    ) : StructuredBlock

    @Serializable
    @SerialName("key_value_card")
    data class KeyValueCard(
        val term: String,
        val definition: String
    ) : StructuredBlock

    @Serializable
    @SerialName("verse")
    data class Verse(val lines: List<String>) : StructuredBlock

    @Serializable
    @SerialName("quote")
    data class Quote(val text: String) : StructuredBlock

    @Serializable
    @SerialName("source_note")
    data class SourceNote(val text: String) : StructuredBlock

    @Serializable
    @SerialName("paragraph")
    data class Paragraph(val text: String) : StructuredBlock
}

data class CurriculumModuleSpec(
    val key: String, val title: String, val summary: String, val lessonIds: List<Int>
)

object CurriculumStructure {
    const val INTRO_LESSON_ID: Int = 0

    val modules: List<CurriculumModuleSpec> = listOf(
        CurriculumModuleSpec(
            key = "foundations_and_path",
            title = "Foundations & The Path",
            summary = "First teachings at Sarnath, non-self across the five aggregates, the early Sangha, the Eightfold Path, the Five Precepts, and steadying the mind.",
            lessonIds = listOf(1, 2, 3, 4, 5, 6)
        ),
        CurriculumModuleSpec(
            key = "zen_and_everyday_mindfulness",
            title = "Zen & Everyday Mindfulness",
            summary = "Mindful kitchen labor with Dōgen, Joshu's plain tea, Ryōkan's simplicity, and Bankei's Unborn awareness amid passing thoughts.",
            lessonIds = listOf(7, 8, 9, 10)
        ),
        CurriculumModuleSpec(
            key = "grief_compassion_and_social_trust",
            title = "Compassion, Boundaries & Emptiness",
            summary = "Working through regret and grief, practicing loving-kindness, compassion, sustainable boundaries, and quiet discernment, exploring emptiness and dependent arising, and welcoming tension as training for fortitude.",
            lessonIds = listOf(11, 12, 13, 14, 15, 16, 17)
        )
    )

    private val configuredLessonIds: List<Int> = modules.flatMap { it.lessonIds }
    private val standaloneHomeLessonIds: List<Int> = listOf(INTRO_LESSON_ID)

    val mainCurriculumLessonIds: List<Int> = configuredLessonIds
    val lastMainCurriculumLessonId: Int? = mainCurriculumLessonIds.lastOrNull()

    fun isStandaloneHomeLesson(lessonId: Int): Boolean = lessonId in standaloneHomeLessonIds

    fun orderedLessons(allLessons: List<Lesson>): List<Lesson> {
        if (allLessons.isEmpty()) return emptyList()
        val byId = allLessons.associateBy { it.id }
        val intro = byId[INTRO_LESSON_ID]
        val distinctConfiguredIds = configuredLessonIds.distinct()
        val excludedIds = distinctConfiguredIds.toSet() + standaloneHomeLessonIds.toSet()
        val remaining = allLessons
            .filter { it.id !in excludedIds }
            .sortedWith(compareBy({ it.order ?: Int.MAX_VALUE }, { it.id }))
        return buildList {
            if (intro != null) add(intro)
            addAll(distinctConfiguredIds.mapNotNull { byId[it] })
            addAll(remaining)
        }
    }
}

sealed interface ContentBlock {
    data class SectionHeading(val title: String) : ContentBlock
    data class NumberedCard(val number: String, val title: String, val body: String) : ContentBlock
    data class KeyValueCard(val term: String, val definition: String) : ContentBlock
    data class VerseBlock(val lines: List<String>) : ContentBlock
    data class QuotedParagraph(val text: String) : ContentBlock
    data class SourceNote(val text: String) : ContentBlock
    data class BodyParagraph(val text: String) : ContentBlock
}

data class ParsedEntryDefinition(
    val summary: String,
    val quotes: List<String>
)

fun parseEntryDefinition(definition: String): ParsedEntryDefinition {
    val segments = definition.split("|||").map { it.trim() }.filter { it.isNotEmpty() }
    if (segments.isEmpty()) return ParsedEntryDefinition(summary = "", quotes = emptyList())
    val summary = segments.first()
    val quotes = segments.drop(1).map { raw ->
        val hasOuterQuotes = (raw.startsWith("\"") && raw.endsWith("\"")) ||
            (raw.startsWith("“") && raw.endsWith("”"))
        if (hasOuterQuotes && raw.length > 2) raw.substring(1, raw.length - 1).trim() else raw
    }
    return ParsedEntryDefinition(summary = summary, quotes = quotes)
}

fun ContentBlock.readingWeight(): Float = when (this) {
    is ContentBlock.SectionHeading -> 36f
    is ContentBlock.NumberedCard -> (title.length + body.length).coerceAtLeast(80).toFloat()
    is ContentBlock.KeyValueCard -> (term.length + definition.length).coerceAtLeast(95).toFloat()
    is ContentBlock.VerseBlock -> lines.sumOf { it.length }.coerceAtLeast(60).toFloat()
    is ContentBlock.QuotedParagraph -> text.length.coerceAtLeast(60).toFloat()
    is ContentBlock.SourceNote -> text.length.coerceAtLeast(60).toFloat() * 0.75f
    is ContentBlock.BodyParagraph -> text.length.coerceAtLeast(60).toFloat()
}

fun StructuredBlock.toContentBlock(): ContentBlock = when (this) {
    is StructuredBlock.Heading -> ContentBlock.SectionHeading(text)
    is StructuredBlock.NumberedCard -> ContentBlock.NumberedCard(number, title, body)
    is StructuredBlock.KeyValueCard -> ContentBlock.KeyValueCard(term, definition)
    is StructuredBlock.Verse -> ContentBlock.VerseBlock(lines)
    is StructuredBlock.Quote -> ContentBlock.QuotedParagraph(text)
    is StructuredBlock.SourceNote -> ContentBlock.SourceNote(text)
    is StructuredBlock.Paragraph -> ContentBlock.BodyParagraph(text)
}

private val ParagraphSplitRegex = Regex("\\n\\s*\\n")
private val WhitespaceCollapseRegex = Regex("\\s+")
private val DefinitionPrefixRegex = Regex("^([\\p{L}\\p{N}\\s()/&\\-–—]{1,45}):\\s+(\\S.*)$")
private val NumberedColonItemRegex = Regex("^(\\d+)\\.\\s+([\\p{L}\\p{N}\\s()/&\\-–—]{1,65}):\\s+(\\S.*)$", RegexOption.DOT_MATCHES_ALL)
private val NumberedNewlineItemRegex = Regex("^(\\d+)\\.\\s+([\\p{L}\\p{N}\\s()/&\\-–—]{1,65})\\R+(\\S.*)$", RegexOption.DOT_MATCHES_ALL)
private val StandaloneHeadingRegex = Regex("^([\\p{L}\\p{N}\\s()/&\\-–—]{3,75}):?$")
private val StanzaRegex = Regex("^(?:(?:\\d+\\.)?\\d+(?:–\\d+)?\\.?|[IVXLCDM]+(?:–[IVXLCDM]+)?)\\.\\s+\\S.*$", RegexOption.DOT_MATCHES_ALL)

private fun isQuotedText(text: String): Boolean {
    val trimmed = text.trimStart()
    return trimmed.startsWith("\"") || trimmed.startsWith("“")
}

fun parseContentBlocks(content: String): List<ContentBlock> {
    if (content.isBlank()) return emptyList()
    return content.split(ParagraphSplitRegex).flatMap { raw ->
        val trimmedRaw = raw.trim()
        if (trimmedRaw.isEmpty()) return@flatMap emptyList()
        if (trimmedRaw.startsWith("Source & Study Note:") || trimmedRaw.startsWith("Source and Translation Note", ignoreCase = true)) {
            return@flatMap listOf(ContentBlock.SourceNote(trimmedRaw))
        }
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return@flatMap emptyList()
        if (lines.size == 1 && lines[0].endsWith(':') && lines[0].length in 4..76 && lines[0].count { it == ' ' } <= 9) {
            StandaloneHeadingRegex.matchEntire(lines[0])?.let {
                return@flatMap listOf(ContentBlock.SectionHeading(it.groupValues[1].trim()))
            }
        }
        if (lines.all { isQuotedText(it) }) {
            return@flatMap lines.map { ContentBlock.QuotedParagraph(it) }
        }
        if (lines[0][0].isDigit()) {
            val match = NumberedColonItemRegex.matchEntire(trimmedRaw)
                ?: NumberedNewlineItemRegex.matchEntire(trimmedRaw)
            match?.let {
                return@flatMap listOf(
                    ContentBlock.NumberedCard(
                        it.groupValues[1],
                        it.groupValues[2].trim().replace(WhitespaceCollapseRegex, " "),
                        it.groupValues[3].trim()
                    )
                )
            }
        }
        if (lines.size >= 2 && StanzaRegex.matches(trimmedRaw) || lines.size >= 3 && lines.all { it.length <= 75 }) {
            return@flatMap listOf(ContentBlock.VerseBlock(lines))
        }
        val firstLine = lines[0]
        val colonIndex = firstLine.indexOf(':')
        if (colonIndex in 1..45 && firstLine.substring(0, colonIndex).count { it == ' ' } <= 4) {
            DefinitionPrefixRegex.matchEntire(firstLine)?.let { match ->
                val term = match.groupValues[1].trim().replace(WhitespaceCollapseRegex, " ")
                val body = buildList {
                    match.groupValues[2].trim().takeIf { it.isNotEmpty() }?.let(::add)
                    for (i in 1 until lines.size) add(lines[i])
                }.joinToString("\n")
                if (term.isNotEmpty() && body.isNotEmpty()) return@flatMap listOf(ContentBlock.KeyValueCard(term, body))
            }
        }
        listOf(ContentBlock.BodyParagraph(trimmedRaw))
    }
}

fun buildLessonContentBlocks(lesson: Lesson): List<ContentBlock> {
    if (lesson.blocks.isNotEmpty()) {
        return lesson.blocks.map { it.toContentBlock() }
    }
    return parseContentBlocks(lesson.content)
}

internal object CurriculumAssetStore {
    private const val TAG = "CurriculumAssetStore"
    private const val CURRICULUM_ASSET_PATH = "curriculum.json"

    @Volatile
    private var cachedLessons: List<Lesson>? = null

    @Volatile
    private var cachedBlocksByLessonId: Map<Int, List<ContentBlock>> = emptyMap()

    @Volatile
    private var cachedWeightsByLessonId: Map<Int, List<Float>> = emptyMap()

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
        classDiscriminator = "type"
    }

    suspend fun getCurriculum(context: Context, forceRefresh: Boolean = false): List<Lesson> {
        if (!forceRefresh) cachedLessons?.let { return it }
        return withContext(Dispatchers.IO) {
            if (!forceRefresh) cachedLessons?.let { return@withContext it }
            val decoded = runCatching {
                val rawJson = context.assets.open(CURRICULUM_ASSET_PATH).bufferedReader().use { it.readText() }
                jsonParser.decodeFromString<List<Lesson>>(rawJson)
            }.onFailure { Log.e(TAG, "Failed to load $CURRICULUM_ASSET_PATH", it) }.getOrDefault(emptyList())
            if (decoded.isNotEmpty()) {
                val blocksMap = decoded.associate { it.id to buildLessonContentBlocks(it) }
                cachedBlocksByLessonId = blocksMap
                cachedWeightsByLessonId = blocksMap.mapValues { (_, blocks) -> blocks.map { it.readingWeight() } }
                cachedLessons = decoded
            }
            decoded
        }
    }

    fun getCachedCurriculum(): List<Lesson> = cachedLessons.orEmpty()
    fun getCachedContentBlocks(lessonId: Int): List<ContentBlock>? = cachedBlocksByLessonId[lessonId]
    fun getCachedBlockWeights(lessonId: Int): List<Float>? = cachedWeightsByLessonId[lessonId]

    suspend fun getContentBlocks(lesson: Lesson): List<ContentBlock> =
        cachedBlocksByLessonId[lesson.id] ?: withContext(Dispatchers.Default) {
            cachedBlocksByLessonId[lesson.id] ?: buildLessonContentBlocks(lesson).also { blocks ->
                cachedBlocksByLessonId = cachedBlocksByLessonId + (lesson.id to blocks)
                cachedWeightsByLessonId = cachedWeightsByLessonId + (lesson.id to blocks.map { it.readingWeight() })
            }
        }
}

val UnconditionedLightColorScheme = lightColorScheme(
    primary = Color(0xFF47608B), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7EDF6), onPrimaryContainer = Color(0xFF1A2942),
    secondary = Color(0xFF566378), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBEEF3), onSecondaryContainer = Color(0xFF1F2735),
    background = Color(0xFFF3F5F8), onBackground = Color(0xFF161A22),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF161A22),
    surfaceVariant = Color(0xFFF8F9FB), onSurfaceVariant = Color(0xFF5A6475),
    outline = Color(0xFFC2CBD8), outlineVariant = Color(0xFFD9DFE8)
)

val UnconditionedDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9CB4DE), onPrimary = Color(0xFF14243D),
    primaryContainer = Color(0xFF283A57), onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Color(0xFFBAC4D6), onSecondary = Color(0xFF242E3D),
    secondaryContainer = Color(0xFF2C3442), onSecondaryContainer = Color(0xFFDCE2ED),
    background = Color(0xFF101318), onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF171B22), onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF1E242E), onSurfaceVariant = Color(0xFF9CA6B8),
    outline = Color(0xFF434D5E), outlineVariant = Color(0xFF2D3542)
)

val CardShape = RoundedCornerShape(14.dp)

@Composable
fun cardBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

data class HierarchyCardStyle(
    val containerColor: Color,
    val border: BorderStroke,
    val accentColor: Color? = null
)

@Composable
fun orientationCardStyle(isDark: Boolean): HierarchyCardStyle {
    val containerColor = if (isDark) Color(0xFF192332) else Color(0xFFEBF2F8)
    val borderColor = if (isDark) {
        Color(0xFF7FA6C9).copy(alpha = 0.35f)
    } else {
        Color(0xFF47608B).copy(alpha = 0.30f)
    }
    val accentColor = if (isDark) Color(0xFF86BBD8) else Color(0xFF3B5B7A)
    return HierarchyCardStyle(
        containerColor = containerColor,
        border = BorderStroke(1.dp, borderColor),
        accentColor = accentColor
    )
}

@Composable
fun moduleHeaderStyle(isDark: Boolean, isExpanded: Boolean): HierarchyCardStyle {
    val containerColor = if (isDark) {
        if (isExpanded) Color(0xFF222630) else Color(0xFF1D212A)
    } else {
        if (isExpanded) Color(0xFFE8ECF2) else Color(0xFFEDF0F4)
    }
    val borderColor = if (isDark) {
        if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color(0xFF343B4A)
    } else {
        if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color(0xFFD5DCE6)
    }
    val accentColor = if (isExpanded) MaterialTheme.colorScheme.primary else null
    return HierarchyCardStyle(
        containerColor = containerColor,
        border = BorderStroke(1.dp, borderColor),
        accentColor = accentColor
    )
}

@Composable
fun lessonCardStyle(isDark: Boolean, isCompleted: Boolean): HierarchyCardStyle {
    val containerColor = if (isDark) {
        if (isCompleted) Color(0xFF1A1F28) else Color(0xFF151920)
    } else {
        if (isCompleted) Color(0xFFFAFBFD) else Color(0xFFFFFFFF)
    }
    val borderColor = if (isDark) Color(0xFF29303D) else Color(0xFFDFE4EC)
    return HierarchyCardStyle(
        containerColor = containerColor,
        border = BorderStroke(1.dp, borderColor),
        accentColor = null
    )
}

enum class ReadingFontSize(val key: String, val label: String, val bodyFontSize: TextUnit, val titleFontSize: TextUnit) {
    SMALL("small", "Small", 13.sp, 15.sp),
    DEFAULT("default", "Default", 14.sp, 16.sp),
    LARGE("large", "Large", 16.sp, 18.sp),
    EXTRA_LARGE("extra_large", "Extra Large", 18.sp, 21.sp);

    companion object {
        fun fromKey(key: String?): ReadingFontSize = entries.find { it.key == key } ?: DEFAULT
    }
}

enum class ReadingLineSpacing(val key: String, val label: String, val lineHeight: TextUnit, val paragraphSpacing: Dp) {
    COMPACT("compact", "Compact", 18.sp, 8.dp),
    COMFORTABLE("comfortable", "Comfortable", 21.sp, 12.dp),
    SPACIOUS("spacious", "Spacious", 25.sp, 16.dp);

    companion object {
        fun fromKey(key: String?): ReadingLineSpacing = entries.find { it.key == key } ?: COMFORTABLE
    }
}

@Serializable
data class LessonProgress(
    val index: Int = 0,
    val offset: Int = 0,
    val completed: Boolean = false
)

fun computeLessonProgressFraction(
    blocks: List<ContentBlock>,
    index: Int,
    offset: Int,
    completed: Boolean,
    weights: List<Float>? = null,
    layoutInfo: LazyListLayoutInfo? = null
): Float? {
    if (completed) return 1f
    if (blocks.isEmpty()) return null
    val safeIndex = index.coerceIn(0, blocks.lastIndex)
    val safeOffset = offset.coerceAtLeast(0)
    if (safeIndex == 0 && safeOffset == 0) return null

    val resolvedWeights = weights?.takeIf { it.size == blocks.size } ?: blocks.map { it.readingWeight() }
    val totalWeight = resolvedWeights.sum().coerceAtLeast(1f)
    val completedWeight = resolvedWeights.take(safeIndex).sum()
    val currentWeight = resolvedWeights[safeIndex]

    val visibleItem = layoutInfo?.visibleItemsInfo?.firstOrNull { it.index == safeIndex }
    val scrolledPx = (-safeOffset).coerceAtLeast(0).toFloat()
    val itemHeightPx = visibleItem?.size?.coerceAtLeast(1)?.toFloat()
    val subItemFraction = if (itemHeightPx != null && scrolledPx > 0f) {
        (scrolledPx / itemHeightPx).coerceIn(0f, 0.999f)
    } else if (safeOffset != 0) {
        0.5f
    } else {
        0f
    }

    return ((completedWeight + currentWeight * subItemFraction) / totalWeight).coerceIn(0f, 0.99f)
}

fun estimateLessonProgressFraction(lesson: Lesson, progress: LessonProgress?): Float? {
    if (progress == null || progress.completed) return null
    val blocks = CurriculumAssetStore.getCachedContentBlocks(lesson.id)
        ?: if (lesson.content.isEmpty() && lesson.blocks.isEmpty()) emptyList() else buildLessonContentBlocks(lesson)
    val weights = CurriculumAssetStore.getCachedBlockWeights(lesson.id)
    return computeLessonProgressFraction(
        blocks = blocks,
        index = progress.index,
        offset = progress.offset,
        completed = progress.completed,
        weights = weights
    )
}

const val PREFS_NAME = "bodhibytes_prefs"
const val KEY_BOOKMARKED_IDS = "bookmarked_ids"
const val KEY_LAST_READ_LESSON_ID = "last_read_lesson_id"
const val KEY_LAST_READ_SCROLL_INDEX = "last_read_scroll_index"
const val KEY_LAST_READ_SCROLL_OFFSET = "last_read_scroll_offset"
const val KEY_LESSON_PROGRESS_MAP = "lesson_progress_map"
const val KEY_OPENED_MODULE_KEYS = "opened_module_keys"
const val KEY_COLLAPSED_MODULE_KEYS = "collapsed_module_keys"
const val KEY_DARK_MODE = "dark_mode"
const val KEY_READING_FONT_SIZE = "reading_font_size"
const val KEY_READING_LINE_SPACING = "reading_line_spacing"
const val KEY_KEEP_SCREEN_AWAKE = "keep_screen_awake"

private val progressJsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val progressMapSerializer = MapSerializer(Int.serializer(), LessonProgress.serializer())

private fun decodeProgressMap(
    sharedPreferences: SharedPreferences,
    codec: Json = progressJsonCodec
): Map<Int, LessonProgress> {
    val rawJson = sharedPreferences.getString(KEY_LESSON_PROGRESS_MAP, null)
    if (!rawJson.isNullOrBlank()) {
        val decodedMap: Map<Int, LessonProgress>? = runCatching {
            codec.decodeFromString(progressMapSerializer, rawJson)
        }.getOrNull()

        if (decodedMap != null && decodedMap.isNotEmpty()) {
            return decodedMap.mapValues { (_, p) ->
                LessonProgress(
                    index = p.index.coerceAtLeast(0),
                    offset = p.offset.coerceAtLeast(0),
                    completed = p.completed
                )
            }
        }

        val legacyParsed = rawJson.split(';').mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size != 4) return@mapNotNull null
            val id = parts[0].toIntOrNull() ?: return@mapNotNull null
            val index = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
            val offset = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
            val completed = parts[3].toBooleanStrictOrNull() ?: false
            id to LessonProgress(index = index, offset = offset, completed = completed)
        }.toMap()
        if (legacyParsed.isNotEmpty()) return legacyParsed
    }

    val legacyId = sharedPreferences.getInt(KEY_LAST_READ_LESSON_ID, -1).takeIf { it != -1 } ?: return emptyMap()
    val legacyIndex = sharedPreferences.getInt(KEY_LAST_READ_SCROLL_INDEX, 0).coerceAtLeast(0)
    val legacyOffset = sharedPreferences.getInt(KEY_LAST_READ_SCROLL_OFFSET, 0).coerceAtLeast(0)
    return mapOf(legacyId to LessonProgress(index = legacyIndex, offset = legacyOffset, completed = false))
}

@Stable
class BodhiBytesAppState(
    private val sharedPreferences: SharedPreferences,
    initialLoadingCurriculum: Boolean = false
) {
    var lessonListScrollIndex by mutableIntStateOf(0)
    var lessonListScrollOffset by mutableIntStateOf(0)
    var lessonListScrollResetToken by mutableIntStateOf(0)
    var openedModuleKeys by mutableStateOf(readStringSet(KEY_OPENED_MODULE_KEYS))
        private set
    var collapsedModuleKeys by mutableStateOf(readStringSet(KEY_COLLAPSED_MODULE_KEYS))
        private set
    var curriculumRetryToken by mutableIntStateOf(0)
    var isLoadingCurriculum by mutableStateOf(initialLoadingCurriculum)
    var bookmarksScrollIndex by mutableIntStateOf(0)
    var bookmarksScrollOffset by mutableIntStateOf(0)

    var lessonProgressById by mutableStateOf(decodeProgressMap(sharedPreferences))
        private set

    var lastReadLessonId by mutableStateOf(
        sharedPreferences.getInt(KEY_LAST_READ_LESSON_ID, -1).takeIf { it != -1 }
    )
        private set

    var isDarkMode by mutableStateOf(sharedPreferences.getBoolean(KEY_DARK_MODE, false))
        private set
    var readingFontSize by mutableStateOf(ReadingFontSize.fromKey(sharedPreferences.getString(KEY_READING_FONT_SIZE, ReadingFontSize.DEFAULT.key)))
        private set
    var readingLineSpacing by mutableStateOf(ReadingLineSpacing.fromKey(sharedPreferences.getString(KEY_READING_LINE_SPACING, ReadingLineSpacing.COMFORTABLE.key)))
        private set
    var keepScreenAwake by mutableStateOf(sharedPreferences.getBoolean(KEY_KEEP_SCREEN_AWAKE, true))
        private set
    var bookmarkedLessonIds by mutableStateOf(readIntSet(KEY_BOOKMARKED_IDS))
        private set

    private fun readStringSet(key: String): Set<String> =
        sharedPreferences.getStringSet(key, emptySet()).orEmpty().toSet()

    private fun writeStringSet(key: String, values: Set<String>) {
        sharedPreferences.edit().putStringSet(key, values).apply()
    }

    private fun readIntSet(key: String): Set<Int> =
        sharedPreferences.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    private fun writeIntSet(key: String, values: Set<Int>) {
        sharedPreferences.edit().putStringSet(key, values.map { it.toString() }.toSet()).apply()
    }

    fun markModuleOpened(moduleKey: String) {
        if (moduleKey in openedModuleKeys) return
        val nextOpened = openedModuleKeys + moduleKey
        openedModuleKeys = nextOpened
        writeStringSet(KEY_OPENED_MODULE_KEYS, nextOpened)
    }

    fun setModuleCollapsed(moduleKey: String, collapsed: Boolean) {
        val nextCollapsed = if (collapsed) {
            collapsedModuleKeys + moduleKey
        } else {
            collapsedModuleKeys - moduleKey
        }
        if (nextCollapsed != collapsedModuleKeys) {
            collapsedModuleKeys = nextCollapsed
            writeStringSet(KEY_COLLAPSED_MODULE_KEYS, nextCollapsed)
        }
    }

    fun collapseAllModules() {
        val allModuleKeys = CurriculumStructure.modules.map { it.key }.toSet()
        if (openedModuleKeys.isNotEmpty() || collapsedModuleKeys != allModuleKeys) {
            openedModuleKeys = emptySet()
            collapsedModuleKeys = allModuleKeys
            sharedPreferences.edit()
                .putStringSet(KEY_OPENED_MODULE_KEYS, emptySet())
                .putStringSet(KEY_COLLAPSED_MODULE_KEYS, allModuleKeys)
                .apply()
        }
    }

    fun syncOpenedModulesFromActivity(allLessons: List<Lesson>) {
        if (allLessons.isEmpty()) return
        val activeLessonIds = buildSet {
            lastReadLessonId?.let(::add)
            addAll(bookmarkedLessonIds)
            lessonProgressById.forEach { (id, progress) ->
                if (progress.completed || progress.index > 0 || progress.offset > 0) add(id)
            }
        }
        if (activeLessonIds.isEmpty()) return

        val lessonToModuleKey = buildMap {
            CurriculumStructure.modules.forEach { module ->
                module.lessonIds.forEach { lessonId -> put(lessonId, module.key) }
            }
        }
        val inferredKeys = activeLessonIds.mapNotNull { lessonToModuleKey[it] }.toSet()
        if (inferredKeys.isNotEmpty() && !openedModuleKeys.containsAll(inferredKeys)) {
            val nextOpened = openedModuleKeys + inferredKeys
            openedModuleKeys = nextOpened
            writeStringSet(KEY_OPENED_MODULE_KEYS, nextOpened)
        }
    }

    private fun persistProgress(activeLessonId: Int?, progressMap: Map<Int, LessonProgress>) {
        lastReadLessonId = activeLessonId
        lessonProgressById = progressMap
        val encodedJson = progressJsonCodec.encodeToString(progressMapSerializer, progressMap)
        sharedPreferences.edit().apply {
            if (activeLessonId == null) {
                remove(KEY_LAST_READ_LESSON_ID)
            } else {
                putInt(KEY_LAST_READ_LESSON_ID, activeLessonId)
            }
            putString(KEY_LESSON_PROGRESS_MAP, encodedJson)
            apply()
        }
    }

    fun progressFor(lessonId: Int): LessonProgress =
        lessonProgressById[lessonId] ?: LessonProgress()

    fun updateLessonListScroll(index: Int, offset: Int) {
        if (lessonListScrollIndex != index || lessonListScrollOffset != offset) {
            lessonListScrollIndex = index; lessonListScrollOffset = offset
        }
    }

    fun resetLessonListScrollToTop() {
        lessonListScrollIndex = 0
        lessonListScrollOffset = 0
        lessonListScrollResetToken += 1
    }

    fun updateBookmarksScroll(index: Int, offset: Int) {
        if (bookmarksScrollIndex != index || bookmarksScrollOffset != offset) {
            bookmarksScrollIndex = index; bookmarksScrollOffset = offset
        }
    }

    fun recordLessonOpened(lessonId: Int) {
        val current = lessonProgressById[lessonId]
        val nextMap = if (current == null) {
            lessonProgressById + (lessonId to LessonProgress(index = 0, offset = 0, completed = false))
        } else {
            lessonProgressById
        }
        if (lastReadLessonId != lessonId || current == null) {
            persistProgress(activeLessonId = lessonId, progressMap = nextMap)
        }
    }

    fun updateLessonScroll(lessonId: Int, index: Int, offset: Int) {
        val safeIndex = index.coerceAtLeast(0)
        val safeOffset = offset.coerceAtLeast(0)
        val existing = lessonProgressById[lessonId]
        val updated = LessonProgress(
            index = safeIndex,
            offset = safeOffset,
            completed = existing?.completed == true && safeIndex == 0 && safeOffset == 0
        )
        if (existing != updated || lastReadLessonId != lessonId) {
            persistProgress(
                activeLessonId = lessonId,
                progressMap = lessonProgressById + (lessonId to updated)
            )
        }
    }

    fun markLessonCompleted(lessonId: Int, completed: Boolean = true) {
        val existing = lessonProgressById[lessonId]
        val updated = if (completed) {
            LessonProgress(index = 0, offset = 0, completed = true)
        } else {
            LessonProgress(index = existing?.index ?: 0, offset = existing?.offset ?: 0, completed = false)
        }
        val nextActive = if (completed && lastReadLessonId == lessonId) null else lastReadLessonId
        if (existing != updated || nextActive != lastReadLessonId) {
            persistProgress(
                activeLessonId = nextActive,
                progressMap = lessonProgressById + (lessonId to updated)
            )
        }
    }

    fun markLessonFinished(lessonId: Int) {
        markLessonCompleted(lessonId = lessonId, completed = true)
    }

    fun clearReadingProgress() {
        val resetMap = lessonProgressById.mapValues { (_, progress) ->
            if (progress.completed) progress else LessonProgress(index = 0, offset = 0, completed = false)
        }
        persistProgress(activeLessonId = null, progressMap = resetMap)
    }

    fun resetAllLessonProgress() {
        persistProgress(activeLessonId = null, progressMap = emptyMap())
    }

    fun updateDarkMode(enabled: Boolean) {
        if (isDarkMode != enabled) { isDarkMode = enabled; sharedPreferences.edit().putBoolean(KEY_DARK_MODE, enabled).apply() }
    }

    fun updateReadingFontSize(size: ReadingFontSize) {
        if (readingFontSize != size) { readingFontSize = size; sharedPreferences.edit().putString(KEY_READING_FONT_SIZE, size.key).apply() }
    }

    fun updateReadingLineSpacing(spacing: ReadingLineSpacing) {
        if (readingLineSpacing != spacing) { readingLineSpacing = spacing; sharedPreferences.edit().putString(KEY_READING_LINE_SPACING, spacing.key).apply() }
    }

    fun updateKeepScreenAwake(enabled: Boolean) {
        if (keepScreenAwake != enabled) { keepScreenAwake = enabled; sharedPreferences.edit().putBoolean(KEY_KEEP_SCREEN_AWAKE, enabled).apply() }
    }

    fun toggleBookmark(lessonId: Int) {
        bookmarkedLessonIds = if (lessonId in bookmarkedLessonIds) bookmarkedLessonIds - lessonId else bookmarkedLessonIds + lessonId
        writeIntSet(KEY_BOOKMARKED_IDS, bookmarkedLessonIds)
    }
}

@Composable
fun rememberBodhiBytesAppState(context: Context, initialLoadingCurriculum: Boolean = false): BodhiBytesAppState {
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    return remember(prefs) { BodhiBytesAppState(prefs, initialLoadingCurriculum) }
}

sealed interface AppScreen {
    data object List : AppScreen
    data class Detail(val lessonId: Int) : AppScreen
    data object Bookmarks : AppScreen
    data object Settings : AppScreen
    data object Feedback : AppScreen
    data object About : AppScreen
}

private val appScreenSaver: Saver<AppScreen, List<String>> = Saver(
    save = { screen ->
        when (screen) {
            is AppScreen.Detail -> listOf("detail", screen.lessonId.toString())
            else -> listOf(screen.javaClass.simpleName.substringBefore("$").lowercase())
        }
    },
    restore = { saved ->
        when (saved.firstOrNull()) {
            "detail" -> saved.getOrNull(1)?.toIntOrNull()?.let(AppScreen::Detail) ?: AppScreen.List
            "bookmarks" -> AppScreen.Bookmarks
            "settings" -> AppScreen.Settings
            "feedback" -> AppScreen.Feedback
            "about" -> AppScreen.About
            else -> AppScreen.List
        }
    }
)

private data class DrawerNavEntry(val label: String, val icon: ImageVector, val isSelected: (AppScreen) -> Boolean, val onSelect: () -> Unit)

@Composable
fun BodhiBytesApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val initialLessons = remember { CurriculumAssetStore.getCachedCurriculum() }
    val appState = rememberBodhiBytesAppState(context, initialLessons.isEmpty())
    var allLessons by remember { mutableStateOf(initialLessons) }

    LaunchedEffect(context, appState.curriculumRetryToken) {
        val forceRefresh = appState.curriculumRetryToken > 0
        if (allLessons.isEmpty() || forceRefresh) appState.isLoadingCurriculum = true
        val loaded = CurriculumAssetStore.getCurriculum(context, forceRefresh)
        if (loaded.isNotEmpty() || allLessons.isEmpty()) {
            allLessons = loaded
        }
        appState.isLoadingCurriculum = false
    }

    var currentScreen by rememberSaveable(stateSaver = appScreenSaver) { mutableStateOf<AppScreen>(AppScreen.List) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isTopBarSearchActive by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(allLessons, currentScreen, appState.lastReadLessonId, appState.bookmarkedLessonIds, appState.lessonProgressById) {
        if (currentScreen !is AppScreen.List) {
            appState.syncOpenedModulesFromActivity(allLessons)
        }
    }

    fun navigateToHome() {
        appState.collapseAllModules()
        currentScreen = AppScreen.List
    }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen && currentScreen is AppScreen.List && (isTopBarSearchActive || searchQuery.isNotEmpty())) {
        searchQuery = ""
        isTopBarSearchActive = false
    }
    BackHandler(enabled = !drawerState.isOpen && currentScreen !is AppScreen.List) {
        navigateToHome()
    }

    val lessonsById = remember(allLessons) { allLessons.associateBy { it.id } }
    val orderedLessons = remember(allLessons) { CurriculumStructure.orderedLessons(allLessons) }
    val lastReadLesson = remember(lessonsById, appState.lastReadLessonId) { appState.lastReadLessonId?.let { id -> lessonsById[id] } }

    fun navigateAndClose(screen: AppScreen) {
        scope.launch { drawerState.close() }
        if (screen is AppScreen.List) {
            appState.collapseAllModules()
        }
        currentScreen = screen
    }
    fun openLesson(lesson: Lesson, recordOpened: Boolean = false) {
        if (recordOpened) appState.recordLessonOpened(lesson.id)
        currentScreen = AppScreen.Detail(lesson.id)
    }
    fun returnToHomeTop() {
        searchQuery = ""
        isTopBarSearchActive = false
        appState.resetLessonListScrollToTop()
        navigateToHome()
    }

    val mainNavItems = listOf(
        DrawerNavEntry("Home / Curriculum", Icons.Default.Home, { it is AppScreen.List }) { navigateAndClose(AppScreen.List) },
        DrawerNavEntry("Bookmarks", Icons.Default.Favorite, { it is AppScreen.Bookmarks }) { navigateAndClose(AppScreen.Bookmarks) },
        DrawerNavEntry("Settings", Icons.Default.Settings, { it is AppScreen.Settings }) { navigateAndClose(AppScreen.Settings) },
        DrawerNavEntry("Feedback & Support", Icons.Default.Email, { it is AppScreen.Feedback }) { navigateAndClose(AppScreen.Feedback) }
    )

    MaterialTheme(colorScheme = if (appState.isDarkMode) UnconditionedDarkColorScheme else UnconditionedLightColorScheme) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surface) {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Image(painterResource(R.mipmap.ic_launcher), "App Icon", Modifier.size(36.dp))
                        Text("BodhiBytes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    mainNavItems.forEach { entry ->
                        NavigationDrawerItem(
                            icon = { Icon(entry.icon, entry.label) },
                            label = { Text(entry.label) },
                            selected = entry.isSelected(currentScreen),
                            onClick = entry.onSelect,
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Info, "About") }, label = { Text("About") },
                        selected = currentScreen is AppScreen.About, onClick = { navigateAndClose(AppScreen.About) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, "Exit") }, label = { Text("Exit") }, selected = false,
                        onClick = { scope.launch { drawerState.close(); activity?.finishAffinity() } },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        ) {
            when (val screen = currentScreen) {
                AppScreen.List -> key(appState.lessonListScrollResetToken) {
                    LessonListScreen(
                        initialIndex = appState.lessonListScrollIndex, initialOffset = appState.lessonListScrollOffset,
                        openedModuleKeys = appState.openedModuleKeys,
                        collapsedModuleKeys = appState.collapsedModuleKeys,
                        searchQuery = searchQuery,
                        isSearchActive = isTopBarSearchActive || searchQuery.isNotEmpty(),
                        onSearchActiveChanged = { active ->
                            isTopBarSearchActive = active
                            if (!active) searchQuery = ""
                        },
                        onSearchQueryChanged = { query ->
                            searchQuery = query
                            if (query.isNotEmpty()) isTopBarSearchActive = true
                            if (query.trim().isNotEmpty() && currentScreen !is AppScreen.List) navigateToHome()
                        },
                        lastReadLesson = lastReadLesson,
                        lessonProgressById = appState.lessonProgressById,
                        isDarkMode = appState.isDarkMode, isLoadingCurriculum = appState.isLoadingCurriculum,
                        allLessons = allLessons,
                        onRetryCurriculum = { appState.curriculumRetryToken += 1 },
                        onModuleHeaderClicked = { moduleKey, currentlyExpanded ->
                            if (currentlyExpanded) {
                                appState.setModuleCollapsed(moduleKey, collapsed = true)
                            } else {
                                appState.markModuleOpened(moduleKey)
                                appState.setModuleCollapsed(moduleKey, collapsed = false)
                            }
                        },
                        onScrollChanged = appState::updateLessonListScroll,
                        onLessonSelected = { openLesson(it, recordOpened = true) },
                        onContinueReadingClick = { openLesson(it, recordOpened = true) },
                        onClearReadingProgress = appState::clearReadingProgress,
                        onToggleLessonCompleted = { id, done -> appState.markLessonCompleted(id, done) },
                        onMenuClick = { scope.launch { drawerState.open() } }
                    )
                }
                is AppScreen.Detail -> {
                    val activeLesson = lessonsById[screen.lessonId]
                    if (activeLesson != null) {
                        val currentIndex = orderedLessons.indexOfFirst { it.id == activeLesson.id }
                        val nextLesson = if (currentIndex in 0 until orderedLessons.lastIndex) orderedLessons[currentIndex + 1] else null
                        val savedProgress = appState.progressFor(activeLesson.id)
                        val resumeIndex = if (savedProgress.completed) 0 else savedProgress.index
                        val resumeOffset = if (savedProgress.completed) 0 else savedProgress.offset
                        key(activeLesson.id) {
                            LessonDetailScreen(
                                lesson = activeLesson,
                                nextLesson = nextLesson,
                                isBookmarked = activeLesson.id in appState.bookmarkedLessonIds,
                                isCompleted = savedProgress.completed,
                                initialScrollIndex = resumeIndex,
                                initialScrollOffset = resumeOffset,
                                readingFontSize = appState.readingFontSize, readingLineSpacing = appState.readingLineSpacing,
                                keepScreenAwake = appState.keepScreenAwake,
                                onScrollChanged = { idx, off -> appState.updateLessonScroll(activeLesson.id, idx, off) },
                                onReachedBottom = { appState.markLessonCompleted(activeLesson.id, completed = true) },
                                onToggleCompleted = { done -> appState.markLessonCompleted(activeLesson.id, completed = done) },
                                onBookmarkClick = { appState.toggleBookmark(activeLesson.id) },
                                onBackClick = { navigateToHome() },
                                onContinueReadingClick = { target -> openLesson(target, recordOpened = true) },
                                onReturnToHomeClick = { returnToHomeTop() }
                            )
                        }
                    } else if (!appState.isLoadingCurriculum) {
                        LaunchedEffect(screen.lessonId, appState.isLoadingCurriculum) {
                            navigateToHome()
                        }
                    }
                }
                AppScreen.Bookmarks -> BookmarksScreen(
                    bookmarkedIds = appState.bookmarkedLessonIds,
                    allLessons = allLessons.ifEmpty { orderedLessons },
                    lessonProgressById = appState.lessonProgressById,
                    initialIndex = appState.bookmarksScrollIndex, initialOffset = appState.bookmarksScrollOffset,
                    onScrollChanged = appState::updateBookmarksScroll,
                    onLessonSelected = { openLesson(it, recordOpened = true) },
                    onToggleLessonCompleted = { id, done -> appState.markLessonCompleted(id, done) },
                    onBackClick = { navigateToHome() }
                )
                AppScreen.Settings -> SettingsScreen(
                    isDarkMode = appState.isDarkMode, readingFontSize = appState.readingFontSize,
                    readingLineSpacing = appState.readingLineSpacing, keepScreenAwake = appState.keepScreenAwake,
                    onDarkModeChanged = appState::updateDarkMode, onReadingFontSizeChanged = appState::updateReadingFontSize,
                    onReadingLineSpacingChanged = appState::updateReadingLineSpacing,
                    onKeepScreenAwakeChanged = appState::updateKeepScreenAwake,
                    onResetLessonProgress = appState::resetAllLessonProgress,
                    onBackClick = { navigateToHome() }
                )
                AppScreen.Feedback -> FeedbackScreen { navigateToHome() }
                AppScreen.About -> AboutScreen { navigateToHome() }
            }
        }
    }
}
