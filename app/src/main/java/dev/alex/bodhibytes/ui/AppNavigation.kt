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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.alex.bodhibytes.R
import dev.alex.bodhibytes.data.CurriculumStructure
import dev.alex.bodhibytes.data.Lesson
import dev.alex.bodhibytes.data.LessonRepository
import dev.alex.bodhibytes.data.Quiz
import kotlinx.coroutines.launch

// region Theme & Typography

val UnconditionedLightColorScheme = lightColorScheme(
    primary = Color(0xFF47608B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7EDF6),
    onPrimaryContainer = Color(0xFF1A2942),
    secondary = Color(0xFF566378),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBEEF3),
    onSecondaryContainer = Color(0xFF1F2735),
    background = Color(0xFFF3F5F8),
    onBackground = Color(0xFF161A22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161A22),
    surfaceVariant = Color(0xFFF8F9FB),
    onSurfaceVariant = Color(0xFF5A6475),
    outline = Color(0xFFC2CBD8),
    outlineVariant = Color(0xFFD9DFE8)
)

val UnconditionedDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9CB4DE),
    onPrimary = Color(0xFF14243D),
    primaryContainer = Color(0xFF283A57),
    onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Color(0xFFBAC4D6),
    onSecondary = Color(0xFF242E3D),
    secondaryContainer = Color(0xFF2C3442),
    onSecondaryContainer = Color(0xFFDCE2ED),
    background = Color(0xFF101318),
    onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF171B22),
    onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF1E242E),
    onSurfaceVariant = Color(0xFF9CA6B8),
    outline = Color(0xFF434D5E),
    outlineVariant = Color(0xFF2D3542)
)

val CardShape = RoundedCornerShape(14.dp)

@Composable
fun cardBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

enum class ReadingFontSize(
    val key: String,
    val label: String,
    val bodyFontSize: TextUnit,
    val titleFontSize: TextUnit
) {
    SMALL("small", "Small", 13.sp, 15.sp),
    DEFAULT("default", "Default", 14.sp, 16.sp),
    LARGE("large", "Large", 16.sp, 18.sp),
    EXTRA_LARGE("extra_large", "Extra Large", 18.sp, 21.sp);

    companion object {
        fun fromKey(key: String?): ReadingFontSize {
            return entries.find { it.key == key } ?: DEFAULT
        }
    }
}

enum class ReadingLineSpacing(
    val key: String,
    val label: String,
    val lineHeight: TextUnit,
    val paragraphSpacing: Dp
) {
    COMPACT("compact", "Compact", 18.sp, 8.dp),
    COMFORTABLE("comfortable", "Comfortable", 21.sp, 12.dp),
    SPACIOUS("spacious", "Spacious", 25.sp, 16.dp);

    companion object {
        fun fromKey(key: String?): ReadingLineSpacing {
            return entries.find { it.key == key } ?: COMFORTABLE
        }
    }
}

// endregion

// region App State & Preferences

const val PREFS_NAME = "bodhibytes_prefs"
const val KEY_COMPLETED_QUIZ_LESSON_IDS = "completed_quiz_lesson_ids"
const val KEY_BOOKMARKED_IDS = "bookmarked_ids"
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
    var lessonListExpandedKeys by mutableStateOf(emptySet<String>())
    var scrollToLibraryToken by mutableIntStateOf(0)
    var curriculumRetryToken by mutableIntStateOf(0)
    var isLoadingCurriculum by mutableStateOf(initialLoadingCurriculum)

    var bookmarksScrollIndex by mutableIntStateOf(0)
    var bookmarksScrollOffset by mutableIntStateOf(0)

    var isDarkMode by mutableStateOf(
        sharedPreferences.getBoolean(KEY_DARK_MODE, false)
    )
        private set

    var readingFontSize by mutableStateOf(
        ReadingFontSize.fromKey(
            sharedPreferences.getString(KEY_READING_FONT_SIZE, ReadingFontSize.DEFAULT.key)
        )
    )
        private set

    var readingLineSpacing by mutableStateOf(
        ReadingLineSpacing.fromKey(
            sharedPreferences.getString(
                KEY_READING_LINE_SPACING,
                ReadingLineSpacing.COMFORTABLE.key
            )
        )
    )
        private set

    var keepScreenAwake by mutableStateOf(
        sharedPreferences.getBoolean(KEY_KEEP_SCREEN_AWAKE, true)
    )
        private set

    var bookmarkedLessonIds by mutableStateOf(
        (sharedPreferences.getStringSet(KEY_BOOKMARKED_IDS, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    )
        private set

    var completedQuizLessonIds by mutableStateOf(
        (sharedPreferences.getStringSet(KEY_COMPLETED_QUIZ_LESSON_IDS, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    )
        private set

    fun updateLessonListScroll(index: Int, offset: Int) {
        if (lessonListScrollIndex != index || lessonListScrollOffset != offset) {
            lessonListScrollIndex = index
            lessonListScrollOffset = offset
        }
    }

    fun updateBookmarksScroll(index: Int, offset: Int) {
        if (bookmarksScrollIndex != index || bookmarksScrollOffset != offset) {
            bookmarksScrollIndex = index
            bookmarksScrollOffset = offset
        }
    }

    fun updateDarkMode(enabled: Boolean) {
        if (isDarkMode == enabled) return
        isDarkMode = enabled
        sharedPreferences.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun updateReadingFontSize(size: ReadingFontSize) {
        if (readingFontSize == size) return
        readingFontSize = size
        sharedPreferences.edit().putString(KEY_READING_FONT_SIZE, size.key).apply()
    }

    fun updateReadingLineSpacing(spacing: ReadingLineSpacing) {
        if (readingLineSpacing == spacing) return
        readingLineSpacing = spacing
        sharedPreferences.edit().putString(KEY_READING_LINE_SPACING, spacing.key).apply()
    }

    fun updateKeepScreenAwake(enabled: Boolean) {
        if (keepScreenAwake == enabled) return
        keepScreenAwake = enabled
        sharedPreferences.edit().putBoolean(KEY_KEEP_SCREEN_AWAKE, enabled).apply()
    }

    fun toggleBookmark(lessonId: Int) {
        val updated = if (bookmarkedLessonIds.contains(lessonId)) {
            bookmarkedLessonIds - lessonId
        } else {
            bookmarkedLessonIds + lessonId
        }
        bookmarkedLessonIds = updated
        sharedPreferences.edit()
            .putStringSet(KEY_BOOKMARKED_IDS, updated.map { it.toString() }.toSet())
            .apply()
    }

    fun handleQuizCompleted(completedLessonId: Int) {
        val updatedCompleted = completedQuizLessonIds + completedLessonId
        completedQuizLessonIds = updatedCompleted
        sharedPreferences.edit()
            .putStringSet(
                KEY_COMPLETED_QUIZ_LESSON_IDS,
                updatedCompleted.map { it.toString() }.toSet()
            )
            .apply()
    }
}

@Composable
fun rememberBodhiBytesAppState(
    context: Context,
    initialLoadingCurriculum: Boolean = false
): BodhiBytesAppState {
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    return remember(prefs) {
        BodhiBytesAppState(
            sharedPreferences = prefs,
            initialLoadingCurriculum = initialLoadingCurriculum
        )
    }
}

// endregion

// region Navigation & App Shell

sealed interface AppScreen {
    object List : AppScreen
    data class Detail(val lesson: Lesson) : AppScreen
    data class QuizScreenState(val quiz: Quiz, val lesson: Lesson) : AppScreen
    object Bookmarks : AppScreen
    object Settings : AppScreen
    object Feedback : AppScreen
    object About : AppScreen
}

private fun appScreenSaver(lessonsProvider: () -> List<Lesson>): Saver<AppScreen, List<String>> =
    Saver(
        save = { screen ->
            when (screen) {
                AppScreen.List -> listOf("list")
                is AppScreen.Detail -> listOf("detail", screen.lesson.id.toString())
                is AppScreen.QuizScreenState -> listOf("quiz", screen.lesson.id.toString())
                AppScreen.Bookmarks -> listOf("bookmarks")
                AppScreen.Settings -> listOf("settings")
                AppScreen.Feedback -> listOf("feedback")
                AppScreen.About -> listOf("about")
            }
        },
        restore = { saved ->
            val lessons = lessonsProvider()
            when (saved.firstOrNull()) {
                "detail" -> {
                    val lessonId = saved.getOrNull(1)?.toIntOrNull()
                    val lesson = lessons.find { it.id == lessonId }
                    if (lesson != null) AppScreen.Detail(lesson) else AppScreen.List
                }
                "quiz" -> {
                    val lessonId = saved.getOrNull(1)?.toIntOrNull()
                    val lesson = lessons.find { it.id == lessonId }
                    val quiz = lesson?.quiz
                    if (lesson != null && quiz != null) {
                        AppScreen.QuizScreenState(quiz, lesson)
                    } else if (lesson != null) {
                        AppScreen.Detail(lesson)
                    } else {
                        AppScreen.List
                    }
                }
                "bookmarks" -> AppScreen.Bookmarks
                "settings" -> AppScreen.Settings
                "feedback" -> AppScreen.Feedback
                "about" -> AppScreen.About
                else -> AppScreen.List
            }
        }
    )

@Composable
fun BodhiBytesApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val initialLessons = remember { LessonRepository.getCachedCurriculum() }
    val appState = rememberBodhiBytesAppState(
        context = context,
        initialLoadingCurriculum = initialLessons.isEmpty()
    )

    var allLessons by remember {
        mutableStateOf(initialLessons)
    }

    LaunchedEffect(context, appState.curriculumRetryToken) {
        val forceRefresh = appState.curriculumRetryToken > 0
        if (allLessons.isEmpty() || forceRefresh) {
            appState.isLoadingCurriculum = true
        }
        val loaded = LessonRepository.getCurriculum(
            context = context,
            forceRefresh = forceRefresh
        )
        if (loaded.isNotEmpty() || allLessons.isEmpty()) {
            allLessons = loaded
        }
        appState.isLoadingCurriculum = false
    }

    val screenSaver = remember(allLessons) { appScreenSaver { allLessons } }
    var currentScreen by rememberSaveable(stateSaver = screenSaver) {
        mutableStateOf<AppScreen>(AppScreen.List)
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch {
            drawerState.close()
        }
    }

    BackHandler(enabled = !drawerState.isOpen && currentScreen !is AppScreen.List) {
        currentScreen = when (val screen = currentScreen) {
            is AppScreen.QuizScreenState -> AppScreen.Detail(screen.lesson)
            else -> AppScreen.List
        }
    }

    val orderedLessons = remember(allLessons) {
        CurriculumStructure.orderedLessons(allLessons)
    }

    MaterialTheme(
        colorScheme = if (appState.isDarkMode) UnconditionedDarkColorScheme else UnconditionedLightColorScheme
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher),
                            contentDescription = "App Icon",
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "BodhiBytes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home / Curriculum") },
                        selected = currentScreen is AppScreen.List,
                        onClick = {
                            scope.launch { drawerState.close() }
                            currentScreen = AppScreen.List
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Favorite, contentDescription = "Bookmarks") },
                        label = { Text("Bookmarks") },
                        selected = currentScreen is AppScreen.Bookmarks,
                        onClick = {
                            scope.launch { drawerState.close() }
                            currentScreen = AppScreen.Bookmarks
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                        selected = currentScreen is AppScreen.Settings,
                        onClick = {
                            scope.launch { drawerState.close() }
                            currentScreen = AppScreen.Settings
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Email, contentDescription = "Feedback") },
                        label = { Text("Feedback & Support") },
                        selected = currentScreen is AppScreen.Feedback,
                        onClick = {
                            scope.launch { drawerState.close() }
                            currentScreen = AppScreen.Feedback
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { query ->
                            searchQuery = query
                            if (query.trim().isNotEmpty() && currentScreen !is AppScreen.List) {
                                currentScreen = AppScreen.List
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        singleLine = true,
                        shape = CardShape,
                        placeholder = {
                            Text(
                                text = "Search lessons, terms, or texts…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Info, contentDescription = "About") },
                        label = { Text("About") },
                        selected = currentScreen is AppScreen.About,
                        onClick = {
                            scope.launch { drawerState.close() }
                            currentScreen = AppScreen.About
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Exit") },
                        label = { Text("Exit") },
                        selected = false,
                        onClick = {
                            scope.launch {
                                drawerState.close()
                                activity?.finishAffinity()
                            }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        ) {
            when (val screen = currentScreen) {
                is AppScreen.List -> {
                    LessonListScreen(
                        initialIndex = appState.lessonListScrollIndex,
                        initialOffset = appState.lessonListScrollOffset,
                        expandedKeys = appState.lessonListExpandedKeys,
                        searchQuery = searchQuery,
                        onSearchQueryChanged = { searchQuery = it },
                        completedQuizLessonIds = appState.completedQuizLessonIds,
                        isDarkMode = appState.isDarkMode,
                        isLoadingCurriculum = appState.isLoadingCurriculum,
                        allLessons = allLessons,
                        scrollToLibraryToken = appState.scrollToLibraryToken,
                        onScrollToLibraryHandled = { appState.scrollToLibraryToken = 0 },
                        onRetryCurriculum = { appState.curriculumRetryToken += 1 },
                        onExpandedKeysChanged = { appState.lessonListExpandedKeys = it },
                        onScrollChanged = { index, offset ->
                            appState.updateLessonListScroll(index, offset)
                        },
                        onLessonSelected = { lesson ->
                            currentScreen = AppScreen.Detail(lesson)
                        },
                        onMenuClick = { scope.launch { drawerState.open() } }
                    )
                }

                is AppScreen.Detail -> {
                    LessonDetailScreen(
                        lesson = screen.lesson,
                        isBookmarked = appState.bookmarkedLessonIds.contains(screen.lesson.id),
                        readingFontSize = appState.readingFontSize,
                        readingLineSpacing = appState.readingLineSpacing,
                        keepScreenAwake = appState.keepScreenAwake,
                        onBookmarkClick = { appState.toggleBookmark(screen.lesson.id) },
                        onBackClick = { currentScreen = AppScreen.List },
                        onQuizClick = {
                            screen.lesson.quiz?.let { quiz ->
                                currentScreen = AppScreen.QuizScreenState(quiz, screen.lesson)
                            }
                        }
                    )
                }

                is AppScreen.QuizScreenState -> {
                    val isLastMainLesson = screen.lesson.id == CurriculumStructure.lastMainCurriculumLessonId
                    val currentIndex = orderedLessons.indexOfFirst { it.id == screen.lesson.id }
                    val nextLesson = if (!isLastMainLesson && currentIndex != -1 && currentIndex + 1 < orderedLessons.size) {
                        orderedLessons[currentIndex + 1]
                    } else {
                        null
                    }

                    QuizScreen(
                        quiz = screen.quiz,
                        lesson = screen.lesson,
                        nextLesson = nextLesson,
                        showGoToLibrary = isLastMainLesson,
                        readingFontSize = appState.readingFontSize,
                        readingLineSpacing = appState.readingLineSpacing,
                        onQuizCompleted = { appState.handleQuizCompleted(it) },
                        onBackClick = { currentScreen = AppScreen.Detail(screen.lesson) },
                        onHomeClick = { currentScreen = AppScreen.List },
                        onNextLessonClick = { targetLesson: Lesson ->
                            currentScreen = AppScreen.Detail(targetLesson)
                        },
                        onGoToLibraryClick = {
                            appState.scrollToLibraryToken += 1
                            currentScreen = AppScreen.List
                        }
                    )
                }

                is AppScreen.Bookmarks -> {
                    BookmarksScreen(
                        bookmarkedIds = appState.bookmarkedLessonIds,
                        completedQuizLessonIds = appState.completedQuizLessonIds,
                        allLessons = allLessons.ifEmpty { orderedLessons },
                        initialIndex = appState.bookmarksScrollIndex,
                        initialOffset = appState.bookmarksScrollOffset,
                        onScrollChanged = { index, offset ->
                            appState.updateBookmarksScroll(index, offset)
                        },
                        onLessonSelected = { lesson ->
                            currentScreen = AppScreen.Detail(lesson)
                        },
                        onBackClick = { currentScreen = AppScreen.List }
                    )
                }

                is AppScreen.Settings -> {
                    SettingsScreen(
                        isDarkMode = appState.isDarkMode,
                        readingFontSize = appState.readingFontSize,
                        readingLineSpacing = appState.readingLineSpacing,
                        keepScreenAwake = appState.keepScreenAwake,
                        onDarkModeChanged = { appState.updateDarkMode(it) },
                        onReadingFontSizeChanged = { appState.updateReadingFontSize(it) },
                        onReadingLineSpacingChanged = { appState.updateReadingLineSpacing(it) },
                        onKeepScreenAwakeChanged = { appState.updateKeepScreenAwake(it) },
                        onBackClick = { currentScreen = AppScreen.List }
                    )
                }

                is AppScreen.Feedback -> {
                    FeedbackScreen(onBackClick = { currentScreen = AppScreen.List })
                }

                is AppScreen.About -> {
                    AboutScreen(onBackClick = { currentScreen = AppScreen.List })
                }
            }
        }
    }
}

// endregion
