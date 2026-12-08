package dev.alex.bodhibytes.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
                is StructuredBlock.KeyValueCard -> "${block.term}:${block.definition}"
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
            title = "Grief, Compassion & Social Trust",
            summary = "Working through regret and grief, practicing loving-kindness and compassion, and sustaining cooperation and social trust.",
            lessonIds = listOf(11, 12, 13, 14)
        ),
        CurriculumModuleSpec(
            key = "interdependence_and_bodhisattva_way",
            title = "Interdependence & The Bodhisattva Way",
            summary = "Dependent arising, human cooperation, Nāgārjuna and Āryadeva on emptiness, handling disruption, inner grounding, and the Six Perfections.",
            lessonIds = listOf(15, 16, 17, 18, 19, 20)
        )
    )

    private val configuredLessonIds: List<Int> = modules.flatMap { it.lessonIds }

    val mainCurriculumLessonIds: List<Int> = configuredLessonIds
    val lastMainCurriculumLessonId: Int? = mainCurriculumLessonIds.lastOrNull()

    fun orderedLessons(allLessons: List<Lesson>): List<Lesson> {
        if (allLessons.isEmpty()) return emptyList()
        val byId = allLessons.associateBy { it.id }
        val distinctConfiguredIds = configuredLessonIds.distinct()
        val remaining = allLessons
            .filter { it.id !in distinctConfiguredIds }
            .sortedWith(compareBy({ it.order ?: Int.MAX_VALUE }, { it.id }))
        return distinctConfiguredIds.mapNotNull { byId[it] } + remaining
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

object LessonRepository {
    private const val TAG = "LessonRepository"
    private const val CURRICULUM_ASSET_PATH = "curriculum.json"
    @Volatile private var cachedLessons: List<Lesson>? = null
    @Volatile private var cachedBlocksByLessonId: Map<Int, List<ContentBlock>> = emptyMap()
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
                cachedBlocksByLessonId = decoded.associate { it.id to buildLessonContentBlocks(it) }
                cachedLessons = decoded
            }
            decoded
        }
    }

    fun getCachedCurriculum(): List<Lesson> = cachedLessons.orEmpty()
    fun getCachedContentBlocks(lessonId: Int): List<ContentBlock>? = cachedBlocksByLessonId[lessonId]

    suspend fun getContentBlocks(lesson: Lesson): List<ContentBlock> =
        cachedBlocksByLessonId[lesson.id] ?: withContext(Dispatchers.Default) {
            cachedBlocksByLessonId[lesson.id] ?: buildLessonContentBlocks(lesson).also {
                cachedBlocksByLessonId = cachedBlocksByLessonId + (lesson.id to it)
            }
        }
}
