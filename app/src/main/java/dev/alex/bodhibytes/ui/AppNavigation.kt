package dev.alex.bodhibytes.ui

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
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
import dev.alex.bodhibytes.data.ContentBlock
import dev.alex.bodhibytes.data.CurriculumStructure
import dev.alex.bodhibytes.data.Lesson
import dev.alex.bodhibytes.data.LessonRepository
import dev.alex.bodhibytes.data.buildLessonContentBlocks
import kotlinx.coroutines.launch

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

data class LessonProgress(
    val index: Int = 0,
    val offset: Int = 0,
    val completed: Boolean = false
)

private const val SUB_ITEM_OFFSET_SCALE_PX = 600f

private fun ContentBlock.weight(): Float = when (this) {
    is ContentBlock.SectionHeading -> 36f
    is ContentBlock.NumberedCard -> (title.length + body.length).coerceAtLeast(80).toFloat()
    is ContentBlock.KeyValueCard -> (term.length + definition.length).coerceAtLeast(70).toFloat()
    is ContentBlock.VerseBlock -> lines.sumOf { it.length }.coerceAtLeast(60).toFloat()
    is ContentBlock.QuotedParagraph -> text.length.coerceAtLeast(60).toFloat()
    is ContentBlock.SourceNote -> text.length.coerceAtLeast(60).toFloat() * 0.75f
    is ContentBlock.BodyParagraph -> text.length.coerceAtLeast(60).toFloat()
}

fun computeLessonProgressFraction(
    blocks: List<ContentBlock>,
    index: Int,
    offset: Int,
    completed: Boolean
): Float? {
    if (completed) return 1f
    if (blocks.isEmpty()) return null
    val safeIndex = index.coerceIn(0, blocks.lastIndex)
    val safeOffset = offset.coerceAtLeast(0)
    if (safeIndex == 0 && safeOffset == 0) return null

    val weights = blocks.map { it.weight() }
    val totalWeight = weights.sum().coerceAtLeast(1f)
    val completedWeight = weights.take(safeIndex).sum()
    val currentWeight = weights[safeIndex]
    val boundedSubItemFraction = if (safeOffset <= 0) {
        0f
    } else {
        (safeOffset.toFloat() / (safeOffset.toFloat() + SUB_ITEM_OFFSET_SCALE_PX)).coerceIn(0f, 0.999f)
    }
    return ((completedWeight + currentWeight * boundedSubItemFraction) / totalWeight).coerceIn(0f, 0.99f)
}

fun estimateLessonProgressFraction(lesson: Lesson, progress: LessonProgress?): Float? {
    if (progress == null || progress.completed) return null
    val blocks = LessonRepository.getCachedContentBlocks(lesson.id)
        ?: if (lesson.content.isEmpty() && lesson.blocks.isEmpty()) emptyList() else buildLessonContentBlocks(lesson)
    return computeLessonProgressFraction(
        blocks = blocks,
        index = progress.index,
        offset = progress.offset,
        completed = progress.completed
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

    var lessonProgressById by mutableStateOf(readLessonProgressMap())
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
            allLessons.forEach { lesson ->
                if (lesson.id !in this) put(lesson.id, "additional_lessons")
            }
        }
        val inferredKeys = activeLessonIds.mapNotNull { lessonToModuleKey[it] }.toSet()
        if (inferredKeys.isNotEmpty() && !openedModuleKeys.containsAll(inferredKeys)) {
            val nextOpened = openedModuleKeys + inferredKeys
            openedModuleKeys = nextOpened
            writeStringSet(KEY_OPENED_MODULE_KEYS, nextOpened)
        }
    }

    private fun readLessonProgressMap(): Map<Int, LessonProgress> {
        val raw = sharedPreferences.getString(KEY_LESSON_PROGRESS_MAP, null)
        if (!raw.isNullOrBlank()) {
            val parsed = raw.split(';').mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size != 4) return@mapNotNull null
                val id = parts[0].toIntOrNull() ?: return@mapNotNull null
                val index = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
                val offset = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
                val completed = parts[3].toBooleanStrictOrNull() ?: false
                id to LessonProgress(index = index, offset = offset, completed = completed)
            }.toMap()
            if (parsed.isNotEmpty()) return parsed
        }

        val legacyId = sharedPreferences.getInt(KEY_LAST_READ_LESSON_ID, -1).takeIf { it != -1 } ?: return emptyMap()
        val legacyIndex = sharedPreferences.getInt(KEY_LAST_READ_SCROLL_INDEX, 0).coerceAtLeast(0)
        val legacyOffset = sharedPreferences.getInt(KEY_LAST_READ_SCROLL_OFFSET, 0).coerceAtLeast(0)
        return mapOf(legacyId to LessonProgress(index = legacyIndex, offset = legacyOffset, completed = false))
    }

    private fun persistProgress(activeLessonId: Int?, progressMap: Map<Int, LessonProgress>) {
        lastReadLessonId = activeLessonId
        lessonProgressById = progressMap
        val encoded = progressMap.entries.joinToString(";") { (id, p) ->
            "$id:${p.index}:${p.offset}:${p.completed}"
        }
        sharedPreferences.edit().apply {
            if (activeLessonId == null) {
                remove(KEY_LAST_READ_LESSON_ID)
            } else {
                putInt(KEY_LAST_READ_LESSON_ID, activeLessonId)
            }
            putString(KEY_LESSON_PROGRESS_MAP, encoded)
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
    val initialLessons = remember { LessonRepository.getCachedCurriculum() }
    val appState = rememberBodhiBytesAppState(context, initialLessons.isEmpty())
    var allLessons by remember { mutableStateOf(initialLessons) }

    LaunchedEffect(context, appState.curriculumRetryToken) {
        val forceRefresh = appState.curriculumRetryToken > 0
        if (allLessons.isEmpty() || forceRefresh) appState.isLoadingCurriculum = true
        val loaded = LessonRepository.getCurriculum(context, forceRefresh)
        if (loaded.isNotEmpty() || allLessons.isEmpty()) {
            allLessons = loaded
            appState.syncOpenedModulesFromActivity(loaded)
        }
        appState.isLoadingCurriculum = false
    }

    LaunchedEffect(allLessons, appState.lastReadLessonId, appState.bookmarkedLessonIds, appState.lessonProgressById) {
        appState.syncOpenedModulesFromActivity(allLessons)
    }

    var currentScreen by rememberSaveable(stateSaver = appScreenSaver) { mutableStateOf<AppScreen>(AppScreen.List) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isTopBarSearchActive by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen && currentScreen is AppScreen.List && (isTopBarSearchActive || searchQuery.isNotEmpty())) {
        searchQuery = ""
        isTopBarSearchActive = false
    }
    BackHandler(enabled = !drawerState.isOpen && currentScreen !is AppScreen.List) {
        currentScreen = AppScreen.List
    }

    val orderedLessons = remember(allLessons) { CurriculumStructure.orderedLessons(allLessons) }
    val lastReadLesson = remember(allLessons, appState.lastReadLessonId) { appState.lastReadLessonId?.let { id -> allLessons.find { it.id == id } } }

    fun navigateAndClose(screen: AppScreen) { scope.launch { drawerState.close() }; currentScreen = screen }
    fun openLesson(lesson: Lesson, recordOpened: Boolean = false) {
        if (recordOpened) appState.recordLessonOpened(lesson.id)
        currentScreen = AppScreen.Detail(lesson.id)
    }
    fun returnToHomeTop() {
        searchQuery = ""
        isTopBarSearchActive = false
        appState.resetLessonListScrollToTop()
        currentScreen = AppScreen.List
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
                            if (query.trim().isNotEmpty() && currentScreen !is AppScreen.List) currentScreen = AppScreen.List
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
                    val activeLesson = allLessons.find { it.id == screen.lessonId }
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
                                onBackClick = { currentScreen = AppScreen.List },
                                onContinueReadingClick = { target -> openLesson(target, recordOpened = true) },
                                onReturnToHomeClick = { returnToHomeTop() }
                            )
                        }
                    } else if (!appState.isLoadingCurriculum) {
                        LaunchedEffect(screen.lessonId, appState.isLoadingCurriculum) {
                            currentScreen = AppScreen.List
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
                    onBackClick = { currentScreen = AppScreen.List }
                )
                AppScreen.Settings -> SettingsScreen(
                    isDarkMode = appState.isDarkMode, readingFontSize = appState.readingFontSize,
                    readingLineSpacing = appState.readingLineSpacing, keepScreenAwake = appState.keepScreenAwake,
                    onDarkModeChanged = appState::updateDarkMode, onReadingFontSizeChanged = appState::updateReadingFontSize,
                    onReadingLineSpacingChanged = appState::updateReadingLineSpacing,
                    onKeepScreenAwakeChanged = appState::updateKeepScreenAwake,
                    onBackClick = { currentScreen = AppScreen.List }
                )
                AppScreen.Feedback -> FeedbackScreen { currentScreen = AppScreen.List }
                AppScreen.About -> AboutScreen { currentScreen = AppScreen.List }
            }
        }
    }
}
