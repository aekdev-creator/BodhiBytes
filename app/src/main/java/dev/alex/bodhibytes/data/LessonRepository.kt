package dev.alex.bodhibytes.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Question(
    val id: Int,
    val text: String,
    val options: List<String>,
    val correctOptionIndex: Int,
    val explanation: String
)

@Serializable
data class Quiz(val id: Int, val title: String, val questions: List<Question>)

@Serializable
data class Lesson(
    val id: Int,
    val title: String,
    val summary: String,
    val content: String,
    val quiz: Quiz? = null,
    val category: String? = null,
    val order: Int? = null
)

data class CurriculumModuleSpec(
    val key: String,
    val title: String,
    val summary: String,
    val lessonIds: List<Int>,
    val isLibraryCollection: Boolean = false,
    val subModules: List<CurriculumModuleSpec> = emptyList()
)

object CurriculumStructure {
    val modules: List<CurriculumModuleSpec> = listOf(
        CurriculumModuleSpec("glossary", "Buddhist Words and Their Meanings", "", listOf(1)),
        CurriculumModuleSpec("path", "The Path", "Foundational stages of the path, ethics, and core principles guiding practice.", listOf(2, 3, 4, 5, 6)),
        CurriculumModuleSpec("three_marks", "The Three Marks of Existence", "Exploring impermanence, unsatisfactoriness, and non-self across conditioned experience.", listOf(7, 8, 9, 10)),
        CurriculumModuleSpec("compassion_karma", "Compassion, Karma & Practice", "Contemplating mortality, cause and effect, bodhicitta, the six perfections, and Tsongkhapa.", listOf(11, 12, 13, 14, 15)),
        CurriculumModuleSpec("interdependence_wisdom", "Interdependence & Wisdom (Emptiness)", "Insight into interdependence, emptiness, Nāgārjuna, and Āryadeva.", listOf(16, 17, 18, 19, 20, 21)),
        CurriculumModuleSpec(
            key = "library",
            title = "Library",
            summary = "Source texts and classical Buddhist works.",
            lessonIds = emptyList(),
            isLibraryCollection = true,
            subModules = listOf(
                CurriculumModuleSpec(
                    "three_principal_aspects",
                    "The Three Principal Aspects of the Path by Tsongkhapa",
                    "Lam gyi gtso bo rnam gsum by Tsongkhapa: determination to be free, supreme bodhicitta, and the wisdom realizing dependent arising and emptiness.",
                    listOf(32)
                ),
                CurriculumModuleSpec(
                    "bodhicaryavatara",
                    "A Guide to the Bodhisattva's Way of Life by Śāntideva",
                    "Bodhicaryāvatāra — Chapters 1 to 10 on the awakening mind, ethics, patience, effort, meditation, wisdom, and dedication.",
                    listOf(22, 23, 24, 25, 26, 27, 28, 29, 30, 31)
                )
            )
        )
    )

    val mainCurriculumLessonIds: List<Int> = modules
        .filter { !it.isLibraryCollection && it.key != "glossary" }
        .flatMap { it.lessonIds }

    val lastMainCurriculumLessonId: Int? = mainCurriculumLessonIds.lastOrNull()

    fun orderedLessons(allLessons: List<Lesson>): List<Lesson> {
        if (allLessons.isEmpty()) return emptyList()
        val byId = allLessons.associateBy { it.id }
        val configuredIds = buildList {
            modules.forEach { mod ->
                addAll(mod.lessonIds)
                mod.subModules.forEach { addAll(it.lessonIds) }
            }
        }.distinct()

        val ordered = configuredIds.mapNotNull { byId[it] }
        val remaining = allLessons
            .filter { it.id !in configuredIds }
            .sortedWith(compareBy({ it.order ?: Int.MAX_VALUE }, { it.id }))
        return ordered + remaining
    }
}

sealed interface ContentBlock {
    data class SectionHeading(val title: String) : ContentBlock
    data class NumberedCard(val number: String, val title: String, val body: String) : ContentBlock
    data class KeyValueCard(val term: String, val definition: String) : ContentBlock
    data class VerseBlock(val lines: List<String>) : ContentBlock
    data class SourceNote(val text: String) : ContentBlock
    data class BodyParagraph(val text: String) : ContentBlock
}

private val ParagraphSplitRegex = Regex("\\n\\s*\\n")
private val WhitespaceCollapseRegex = Regex("\\s+")
private val DefinitionPrefixRegex = Regex("^([\\p{L}\\p{N}\\s()/&\\-–—]{1,45}):\\s+(\\S.*)$")
private val NumberedItemRegex = Regex("^(\\d+)\\.\\s+([\\p{L}\\p{N}\\s()/&\\-–—]{1,65}):\\s+(\\S.*)$", RegexOption.DOT_MATCHES_ALL)
private val StandaloneHeadingRegex = Regex("^([\\p{L}\\p{N}\\s()/&\\-–—]{3,75}):$")
private val StanzaRegex = Regex("^(?:(?:\\d+\\.)?\\d+(?:–\\d+)?\\.?|[IVXLCDM]+(?:–[IVXLCDM]+)?)\\.\\s+\\S.*$", RegexOption.DOT_MATCHES_ALL)

fun parseContentBlocks(content: String): List<ContentBlock> {
    if (content.isBlank()) return emptyList()

    return content.split(ParagraphSplitRegex).mapNotNull { raw ->
        val paragraph = raw.trim()
        if (paragraph.isEmpty()) return@mapNotNull null

        if (paragraph.startsWith("Source & Study Note:") ||
            paragraph.startsWith("Source and Translation Note", ignoreCase = true)
        ) {
            return@mapNotNull ContentBlock.SourceNote(paragraph)
        }

        val lines = paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return@mapNotNull null

        if (lines.size == 1 && lines[0].endsWith(':') && lines[0].length in 4..76 && lines[0].count { it == ' ' } <= 9) {
            StandaloneHeadingRegex.matchEntire(lines[0])?.let {
                return@mapNotNull ContentBlock.SectionHeading(it.groupValues[1].trim())
            }
        }

        val firstLine = lines[0]
        if (firstLine[0].isDigit()) {
            NumberedItemRegex.matchEntire(paragraph)?.let {
                return@mapNotNull ContentBlock.NumberedCard(
                    number = it.groupValues[1],
                    title = it.groupValues[2].trim().replace(WhitespaceCollapseRegex, " "),
                    body = it.groupValues[3].trim()
                )
            }
        }

        if (lines.size >= 2 && StanzaRegex.matches(paragraph) || lines.size >= 3 && lines.all { it.length <= 75 }) {
            return@mapNotNull ContentBlock.VerseBlock(lines)
        }

        val colonIndex = firstLine.indexOf(':')
        if (colonIndex in 1..45 && firstLine.substring(0, colonIndex).count { it == ' ' } <= 4) {
            DefinitionPrefixRegex.matchEntire(firstLine)?.let { match ->
                val term = match.groupValues[1].trim().replace(WhitespaceCollapseRegex, " ")
                val remainder = match.groupValues[2].trim()
                val body = buildString {
                    if (remainder.isNotEmpty()) append(remainder)
                    for (i in 1 until lines.size) {
                        if (isNotEmpty()) append('\n')
                        append(lines[i])
                    }
                }
                if (term.isNotEmpty() && body.isNotEmpty()) {
                    return@mapNotNull ContentBlock.KeyValueCard(term = term, definition = body)
                }
            }
        }

        ContentBlock.BodyParagraph(paragraph)
    }
}

object LessonRepository {
    private const val TAG = "LessonRepository"
    private const val CURRICULUM_ASSET_PATH = "curriculum.json"

    @Volatile private var cachedLessons: List<Lesson>? = null
    @Volatile private var cachedBlocksByLessonId: Map<Int, List<ContentBlock>> = emptyMap()

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun getCurriculum(context: Context, forceRefresh: Boolean = false): List<Lesson> {
        if (!forceRefresh) cachedLessons?.let { return it }

        return withContext(Dispatchers.IO) {
            if (!forceRefresh) cachedLessons?.let { return@withContext it }

            val decoded = runCatching {
                val rawJson = context.assets.open(CURRICULUM_ASSET_PATH).bufferedReader().use { it.readText() }
                jsonParser.decodeFromString<List<Lesson>>(rawJson)
            }.onFailure { Log.e(TAG, "Failed to load $CURRICULUM_ASSET_PATH", it) }
                .getOrDefault(emptyList())

            if (decoded.isNotEmpty()) {
                cachedBlocksByLessonId = decoded.associate { it.id to parseContentBlocks(it.content) }
                cachedLessons = decoded
            }
            decoded
        }
    }

    fun getCachedCurriculum(): List<Lesson> = cachedLessons.orEmpty()
    fun getCachedContentBlocks(lessonId: Int): List<ContentBlock>? = cachedBlocksByLessonId[lessonId]

    suspend fun getContentBlocks(lesson: Lesson): List<ContentBlock> {
        cachedBlocksByLessonId[lesson.id]?.let { return it }
        return withContext(Dispatchers.Default) {
            cachedBlocksByLessonId[lesson.id] ?: parseContentBlocks(lesson.content).also { parsed ->
                cachedBlocksByLessonId = cachedBlocksByLessonId + (lesson.id to parsed)
            }
        }
    }
}
