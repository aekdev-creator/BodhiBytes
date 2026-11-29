package dev.alex.bodhibytes.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.alex.bodhibytes.R
import dev.alex.bodhibytes.data.ContentBlock
import dev.alex.bodhibytes.data.CurriculumModuleSpec
import dev.alex.bodhibytes.data.CurriculumStructure
import dev.alex.bodhibytes.data.Lesson
import dev.alex.bodhibytes.data.LessonRepository
import dev.alex.bodhibytes.data.Quiz
import dev.alex.bodhibytes.data.parseContentBlocks

data class LessonModule(val title: String, val lessons: List<Lesson>, val summary: String = "")

sealed interface HomeItem {
    data class RegularModule(val module: LessonModule) : HomeItem
    data class NestedModule(val module: LessonModule, val subModules: List<LessonModule>) : HomeItem
    data class StandaloneLesson(val lesson: Lesson, val isReady: Boolean = true) : HomeItem
}

private fun buildModuleSummary(title: String, lessons: List<Lesson>, explicitSummary: String = ""): String =
    explicitSummary.ifBlank {
        if (lessons.isEmpty()) "No lessons in $title yet."
        else "${lessons.size} ${if (lessons.size == 1) "reading" else "readings"} in $title."
    }

private fun specToLessonModule(spec: CurriculumModuleSpec, lessonsById: Map<Int, Lesson>): LessonModule =
    LessonModule(spec.title, spec.lessonIds.mapNotNull { lessonsById[it] }, spec.summary)

@Composable
private fun ExpandChevronIcon(expanded: Boolean, contentDescription: String, tint: Color, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "expand_chevron_rotation")
    Canvas(
        modifier = modifier.size(24.dp).graphicsLayer { rotationZ = rotation }
            .semantics { this.contentDescription = contentDescription }
    ) {
        val stroke = 2.dp.toPx()
        val inset = size.width * 0.28f
        val topY = size.height * 0.38f
        val botY = size.height * 0.62f
        val midX = size.width * 0.5f
        drawLine(tint, Offset(inset, topY), Offset(midX, botY), stroke, StrokeCap.Round)
        drawLine(tint, Offset(midX, botY), Offset(size.width - inset, topY), stroke, StrokeCap.Round)
    }
}

@Composable
private fun ExpandableModuleCard(
    tag: String,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onToggle),
        shape = CardShape,
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            ExpandChevronIcon(
                expanded = expanded,
                contentDescription = if (expanded) "Collapse Module" else "Expand Module",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun LessonListScreen(
    initialIndex: Int,
    initialOffset: Int,
    expandedKeys: Set<String>,
    searchQuery: String = "",
    onSearchQueryChanged: (String) -> Unit = {},
    completedQuizLessonIds: Set<Int> = emptySet(),
    lastReadLesson: Lesson? = null,
    isDarkMode: Boolean = false,
    isLoadingCurriculum: Boolean = false,
    allLessons: List<Lesson> = remember { LessonRepository.getCachedCurriculum() },
    scrollToLibraryToken: Int = 0,
    onScrollToLibraryHandled: () -> Unit = {},
    onRetryCurriculum: () -> Unit = {},
    onExpandedKeysChanged: (Set<String>) -> Unit,
    onScrollChanged: (Int, Int) -> Unit,
    onLessonSelected: (Lesson) -> Unit,
    onContinueReadingClick: (Lesson) -> Unit = {},
    onClearReadingProgress: () -> Unit = {},
    onMenuClick: () -> Unit
) {
    val trimmedQuery = searchQuery.trim()
    val filteredLessons = remember(allLessons, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else allLessons.filter {
            it.title.contains(trimmedQuery, true) || it.summary.contains(trimmedQuery, true) || it.content.contains(trimmedQuery, true)
        }
    }

    val welcomeLesson = remember { Lesson(0, "Welcome to BodhiBytes", "", "") }
    val homeItems = remember(allLessons) {
        val byId = allLessons.associateBy { it.id }
        CurriculumStructure.modules.map { spec ->
            when {
                spec.key == "glossary" -> {
                    val id = spec.lessonIds.firstOrNull() ?: 1
                    val loaded = byId[id]
                    HomeItem.StandaloneLesson(loaded ?: Lesson(id, spec.title, spec.summary, ""), loaded != null)
                }
                spec.isLibraryCollection -> HomeItem.NestedModule(
                    specToLessonModule(spec, byId),
                    spec.subModules.map { specToLessonModule(it, byId) }
                )
                else -> HomeItem.RegularModule(specToLessonModule(spec, byId))
            }
        }
    }

    val libraryHomeIndex = homeItems.indexOfFirst { it is HomeItem.NestedModule && it.module.title == "Library" }
    val libraryParentKey = if (libraryHomeIndex >= 0) "nested_$libraryHomeIndex" else null
    val listState = rememberLazyListState(initialIndex, initialOffset)
    var isJumpingToLibrary by remember { mutableStateOf(false) }

    fun toggleKey(key: String) {
        onExpandedKeysChanged(if (key in expandedKeys) expandedKeys - key else expandedKeys + key)
    }

    LaunchedEffect(scrollToLibraryToken, libraryParentKey) {
        if (scrollToLibraryToken > 0) {
            isJumpingToLibrary = true
            onSearchQueryChanged("")
            if (libraryParentKey != null) onExpandedKeysChanged(expandedKeys + libraryParentKey)
            withFrameNanos { }
            listState.scrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0), Int.MAX_VALUE)
            onScrollChanged(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            isJumpingToLibrary = false
            onScrollToLibraryHandled()
        }
    }

    LaunchedEffect(listState, isJumpingToLibrary, trimmedQuery) {
        if (isJumpingToLibrary || trimmedQuery.isNotEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> onScrollChanged(i, o) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(painterResource(R.mipmap.ic_launcher), "App Icon", Modifier.size(28.dp))
                        Text("BodhiBytes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onMenuClick) { Icon(Icons.Default.Menu, "Open Navigation Drawer") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (trimmedQuery.isNotEmpty()) {
                item(key = "search_results_header") {
                    val count = filteredLessons.size
                    Text(
                        if (count == 1) "1 MATCH" else "$count MATCHES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (filteredLessons.isEmpty()) {
                    item(key = "search_empty_state") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            border = cardBorder(),
                            elevation = CardDefaults.cardElevation(0.dp),
                            colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                        ) {
                            Text("No lessons or texts matched \"$trimmedQuery\".", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
                        }
                    }
                } else {
                    items(filteredLessons, key = { "search_lesson_${it.id}" }) { lesson ->
                        LessonCard(lesson, lesson.id in completedQuizLessonIds, showSummary = true, isExpandedLesson = false) { onLessonSelected(lesson) }
                    }
                }
            } else {
                item(key = "welcome_lesson_card") { WelcomeCard(welcomeLesson, isDarkMode) }

                if (allLessons.isEmpty() && !isLoadingCurriculum) {
                    item(key = "curriculum_empty_retry_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            border = cardBorder(),
                            elevation = CardDefaults.cardElevation(0.dp),
                            colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("CURRICULUM UNAVAILABLE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                                Text("Lessons couldn't be loaded right now. Try loading the curriculum again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(onClick = onRetryCurriculum, shape = CircleShape) { Text("Retry") }
                            }
                        }
                    }
                }

                homeItems.forEachIndexed { index, item ->
                    when (item) {
                        is HomeItem.RegularModule -> {
                            val key = "regular_$index"
                            val expanded = key in expandedKeys
                            item(key = key) {
                                ExpandableModuleCard(
                                    tag = "MODULE · ${item.module.lessons.size} LESSONS",
                                    title = item.module.title,
                                    summary = buildModuleSummary(item.module.title, item.module.lessons, item.module.summary),
                                    expanded = expanded,
                                    onToggle = { toggleKey(key) }
                                )
                            }
                            if (expanded) {
                                items(item.module.lessons, key = { "lesson_${it.id}" }) { lesson ->
                                    Box(Modifier.padding(start = 12.dp)) {
                                        LessonCard(lesson, lesson.id in completedQuizLessonIds, showSummary = true, isExpandedLesson = true) { onLessonSelected(lesson) }
                                    }
                                }
                            }
                        }

                        is HomeItem.NestedModule -> {
                            val parentKey = "nested_$index"
                            val parentExpanded = parentKey in expandedKeys
                            val parentSummary = item.module.summary.ifBlank {
                                if (item.subModules.isEmpty()) "No items in ${item.module.title} yet."
                                else "${item.subModules.size} ${if (item.subModules.size == 1) "work" else "works"} in ${item.module.title}."
                            }
                            item(key = parentKey) {
                                ExpandableModuleCard("COLLECTION", item.module.title, parentSummary, parentExpanded, { toggleKey(parentKey) })
                            }
                            if (parentExpanded) {
                                items(item.module.lessons, key = { "nested_${index}_lesson_${it.id}" }) { lesson ->
                                    Box(Modifier.padding(start = 12.dp)) {
                                        LessonCard(lesson, lesson.id in completedQuizLessonIds, showSummary = true, isExpandedLesson = true) { onLessonSelected(lesson) }
                                    }
                                }
                                item.subModules.forEachIndexed { subIndex, sub ->
                                    val subKey = "nested_${index}_sub_$subIndex"
                                    val subExpanded = subKey in expandedKeys
                                    val sectionWord = if (sub.lessons.size == 1) "SECTION" else "SECTIONS"
                                    item(key = subKey) {
                                        ExpandableModuleCard(
                                            tag = "TEXT · ${sub.lessons.size} $sectionWord",
                                            title = sub.title,
                                            summary = buildModuleSummary(sub.title, sub.lessons, sub.summary),
                                            expanded = subExpanded,
                                            onToggle = { toggleKey(subKey) },
                                            modifier = Modifier.padding(start = 12.dp)
                                        )
                                    }
                                    if (subExpanded) {
                                        items(sub.lessons, key = { "nested_${index}_sub_${subIndex}_lesson_${it.id}" }) { lesson ->
                                            Box(Modifier.padding(start = 24.dp)) {
                                                LessonCard(lesson, lesson.id in completedQuizLessonIds, showSummary = true, isExpandedLesson = true) { onLessonSelected(lesson) }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is HomeItem.StandaloneLesson -> {
                            val container = if (isDarkMode) Color(0xFF221F1A) else Color(0xFFF7F3EA)
                            val labelColor = if (isDarkMode) Color(0xFFD6A66B) else Color(0xFF8C5A2B)
                            val borderColor = if (isDarkMode) Color(0xFF473E31) else Color(0xFFE3D8C3)
                            item(key = "standalone_lesson_${item.lesson.id}") {
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable(enabled = item.isReady) { onLessonSelected(item.lesson) },
                                    shape = CardShape,
                                    border = BorderStroke(1.dp, borderColor),
                                    elevation = CardDefaults.cardElevation(0.dp),
                                    colors = CardDefaults.cardColors(containerColor = container)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                        Text("GLOSSARY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = labelColor)
                                        Spacer(Modifier.height(6.dp))
                                        Text(item.lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }

                            if (lastReadLesson != null) {
                                item(key = "continue_reading_card") {
                                    ContinueReadingCard(
                                        lesson = lastReadLesson,
                                        onResumeClick = { onContinueReadingClick(lastReadLesson) },
                                        onClearClick = onClearReadingProgress
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonDetailScreen(
    lesson: Lesson,
    isBookmarked: Boolean,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    readingFontSize: ReadingFontSize = ReadingFontSize.DEFAULT,
    readingLineSpacing: ReadingLineSpacing = ReadingLineSpacing.COMFORTABLE,
    keepScreenAwake: Boolean = true,
    onScrollChanged: (Int, Int) -> Unit = { _, _ -> },
    onBookmarkClick: () -> Unit,
    onBackClick: () -> Unit,
    onQuizClick: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(keepScreenAwake) {
        val window = (context as? Activity)?.window
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (keepScreenAwake) window?.addFlags(flag) else window?.clearFlags(flag)
        onDispose { window?.clearFlags(flag) }
    }

    var contentBlocks by remember(lesson.id, lesson.content) {
        mutableStateOf(
            LessonRepository.getCachedContentBlocks(lesson.id)
                ?: if (lesson.content.isEmpty()) emptyList() else parseContentBlocks(lesson.content)
        )
    }
    LaunchedEffect(lesson.id, lesson.content) {
        if (LessonRepository.getCachedContentBlocks(lesson.id) == null) {
            contentBlocks = LessonRepository.getContentBlocks(lesson)
        }
    }

    val detailListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    LaunchedEffect(detailListState, lesson.id) {
        snapshotFlow { detailListState.firstVisibleItemIndex to detailListState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> onScrollChanged(index, offset) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = onBookmarkClick) {
                        Icon(
                            if (isBookmarked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            if (isBookmarked) "Remove Bookmark" else "Add Bookmark",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = detailListState,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(readingLineSpacing.paragraphSpacing)
        ) {
            if (lesson.summary.isNotBlank()) {
                item(key = "lesson_overview_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CardShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(0.25f)),
                        elevation = CardDefaults.cardElevation(0.dp),
                        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer.copy(0.45f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("LESSON OVERVIEW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                            Text(lesson.summary.trim(), fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            items(contentBlocks.size) { index ->
                when (val block = contentBlocks[index]) {
                    is ContentBlock.SectionHeading -> Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(block.title, fontSize = readingFontSize.titleFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.primary.copy(0.25f))
                    }
                    is ContentBlock.NumberedCard -> Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CardShape,
                        border = cardBorder(),
                        elevation = CardDefaults.cardElevation(0.dp),
                        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(26.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(block.number, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(block.title, fontSize = readingFontSize.bodyFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(block.body, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    is ContentBlock.KeyValueCard -> Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CardShape,
                        border = cardBorder(),
                        elevation = CardDefaults.cardElevation(0.dp),
                        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(block.term, fontSize = readingFontSize.bodyFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(block.definition, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    is ContentBlock.VerseBlock -> Surface(Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surfaceVariant, border = cardBorder()) {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)).background(MaterialTheme.colorScheme.primary))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                block.lines.forEach { line ->
                                    Text(line, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    is ContentBlock.SourceNote -> Surface(Modifier.fillMaxWidth().padding(top = 4.dp), RoundedCornerShape(10.dp), MaterialTheme.colorScheme.surfaceVariant.copy(0.7f), border = cardBorder()) {
                        Text(block.text, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                    }
                    is ContentBlock.BodyParagraph -> Text(block.text, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                }
            }

            if (lesson.quiz != null) {
                item(key = "lesson_quiz_button") {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onQuizClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    ) {
                        Text("Take Lesson Quiz", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun QuizScreen(
    quiz: Quiz,
    lesson: Lesson,
    nextLesson: Lesson? = null,
    showGoToLibrary: Boolean = false,
    readingFontSize: ReadingFontSize = ReadingFontSize.DEFAULT,
    readingLineSpacing: ReadingLineSpacing = ReadingLineSpacing.COMFORTABLE,
    onQuizCompleted: (Int) -> Unit = {},
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit = {},
    onNextLessonClick: (Lesson) -> Unit = {},
    onGoToLibraryClick: () -> Unit = {}
) {
    var currentQuestionIndex by rememberSaveable(quiz.id) { mutableIntStateOf(0) }
    var selectedOptionIndex by rememberSaveable(quiz.id) { mutableStateOf<Int?>(null) }
    var score by rememberSaveable(quiz.id) { mutableIntStateOf(0) }
    var isQuizFinished by rememberSaveable(quiz.id) { mutableStateOf(false) }

    val totalQuestions = quiz.questions.size
    val currentQuestion = quiz.questions.getOrNull(currentQuestionIndex)
    val rawProgress = if (totalQuestions == 0 || isQuizFinished) 1f
    else (currentQuestionIndex + if (selectedOptionIndex != null) 1 else 0).toFloat() / totalQuestions
    val animatedProgress by animateFloatAsState(rawProgress, label = "quiz_progress")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text(quiz.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                progress = animatedProgress
            )
        }
    ) { innerPadding ->
        if (isQuizFinished || currentQuestion == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("QUIZ COMPLETE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        Text("You scored $score out of $totalQuestions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Lesson: ${lesson.title}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = { score = 0; currentQuestionIndex = 0; selectedOptionIndex = null; isQuizFinished = false }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                            Text("Retake Quiz")
                        }
                        if (showGoToLibrary) {
                            Button(onClick = onGoToLibraryClick, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                Text("Go to Library", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else if (nextLesson != null) {
                            Button(onClick = { onNextLessonClick(nextLesson) }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                Text("Next Lesson: ${nextLesson.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(onClick = onBackClick, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(46.dp)) { Text("Back to Lesson") }
                        OutlinedButton(onClick = onHomeClick, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(46.dp)) { Text("Return to Home") }
                    }
                }
            }
        } else {
            val hasAnswered = selectedOptionIndex != null
            val isCorrect = selectedOptionIndex == currentQuestion.correctOptionIndex

            LazyColumn(Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("QUESTION ${currentQuestionIndex + 1} OF $totalQuestions", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(currentQuestion.text, style = MaterialTheme.typography.titleMedium.copy(fontSize = readingFontSize.titleFontSize, lineHeight = readingLineSpacing.lineHeight), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }

                items(currentQuestion.options.size) { optionIndex ->
                    val isSelected = selectedOptionIndex == optionIndex
                    val isCorrectOption = optionIndex == currentQuestion.correctOptionIndex
                    val container = when {
                        !hasAnswered -> MaterialTheme.colorScheme.surface
                        isCorrectOption -> MaterialTheme.colorScheme.primaryContainer
                        isSelected -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val fg = when {
                        !hasAnswered -> MaterialTheme.colorScheme.onSurface
                        isCorrectOption -> MaterialTheme.colorScheme.onPrimaryContainer
                        isSelected -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val border = when {
                        !hasAnswered -> cardBorder()
                        isCorrectOption -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                        else -> cardBorder()
                    }
                    val tag = when {
                        !hasAnswered -> null
                        isSelected && isCorrectOption -> "Your choice · Correct"
                        isSelected -> "Your choice"
                        isCorrectOption -> "Correct answer"
                        else -> null
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !hasAnswered) {
                            selectedOptionIndex = optionIndex
                            if (isCorrectOption) score += 1
                        },
                        shape = CardShape,
                        border = border,
                        elevation = CardDefaults.cardElevation(0.dp),
                        colors = CardDefaults.cardColors(container)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            Text(
                                currentQuestion.options[optionIndex],
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight),
                                fontWeight = if (isSelected || (hasAnswered && isCorrectOption)) FontWeight.SemiBold else FontWeight.Normal,
                                color = fg,
                                modifier = Modifier.weight(1f)
                            )
                            if (tag != null) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isCorrectOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (hasAnswered) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            border = cardBorder(),
                            elevation = CardDefaults.cardElevation(0.dp),
                            colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (isCorrect) "Correct" else "Not quite",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                Text(currentQuestion.explanation, style = MaterialTheme.typography.bodyMedium.copy(fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                if (currentQuestionIndex + 1 < totalQuestions) {
                                    currentQuestionIndex += 1
                                    selectedOptionIndex = null
                                } else {
                                    onQuizCompleted(lesson.id)
                                    isQuizFinished = true
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (currentQuestionIndex + 1 < totalQuestions) "Next Question" else "Finish Quiz", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalLinkIcon(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier.size(18.dp)) {
        val stroke = 1.8.dp.toPx()
        val inset = size.width * 0.14f
        val boxTop = size.height * 0.28f
        val boxRight = size.width * 0.72f
        val boxBottom = size.height - inset
        val join = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(Path().apply {
            moveTo(size.width * 0.48f, boxTop); lineTo(inset, boxTop); lineTo(inset, boxBottom)
            lineTo(boxRight, boxBottom); lineTo(boxRight, size.height * 0.52f)
        }, tint, style = join)
        val arrowTop = inset
        val arrowRight = size.width - inset
        val head = size.width * 0.26f
        drawLine(tint, Offset(size.width * 0.48f, size.height * 0.52f), Offset(arrowRight, arrowTop), stroke, StrokeCap.Round)
        drawPath(Path().apply {
            moveTo(arrowRight - head, arrowTop); lineTo(arrowRight, arrowTop); lineTo(arrowRight, arrowTop + head)
        }, tint, style = join)
    }
}

@Composable
fun BookmarksScreen(
    bookmarkedIds: Set<Int>,
    completedQuizLessonIds: Set<Int> = emptySet(),
    allLessons: List<Lesson>,
    initialIndex: Int,
    initialOffset: Int,
    onScrollChanged: (Int, Int) -> Unit,
    onLessonSelected: (Lesson) -> Unit,
    onBackClick: () -> Unit
) {
    val bookmarkedLessons = remember(bookmarkedIds, allLessons) { allLessons.filter { it.id in bookmarkedIds } }
    val listState = rememberLazyListState(initialIndex, initialOffset)
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> onScrollChanged(i, o) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text("Bookmarks", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        if (bookmarkedLessons.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("No bookmarked lessons yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(bookmarkedLessons, key = { it.id }) { lesson ->
                    LessonCard(lesson, lesson.id in completedQuizLessonIds, showSummary = true, isExpandedLesson = false) { onLessonSelected(lesson) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isDarkMode: Boolean,
    readingFontSize: ReadingFontSize,
    readingLineSpacing: ReadingLineSpacing,
    keepScreenAwake: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    onReadingFontSizeChanged: (ReadingFontSize) -> Unit,
    onReadingLineSpacingChanged: (ReadingLineSpacing) -> Unit,
    onKeepScreenAwakeChanged: (Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text("Settings", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Dark Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Switch between light and dark app themes", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(isDarkMode, onDarkModeChanged)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Keep Screen Awake", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Prevent screen timeout while reading lessons", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(keepScreenAwake, onKeepScreenAwakeChanged)
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("READING TYPOGRAPHY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Text Size", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReadingFontSize.entries.forEach { FilterChip(readingFontSize == it, { onReadingFontSizeChanged(it) }, { Text(it.label) }) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Line Spacing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReadingLineSpacing.entries.forEach { FilterChip(readingLineSpacing == it, { onReadingLineSpacingChanged(it) }, { Text(it.label) }) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Surface(Modifier.fillMaxWidth(), RoundedCornerShape(10.dp), MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(readingLineSpacing.paragraphSpacing)) {
                                Text("PREVIEW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                                Text("Mindfulness is the gentle awareness of the present moment, observed with clarity, patience, and compassion.", fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface)
                                Text("Adjusting text size and spacing helps keep longer contemplative texts comfortable to read.", fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeedbackScreen(onBackClick: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val url = "https://github.com/aekdev-creator/BodhiBytes/issues"
    var linkError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text("Feedback & Support", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                border = cardBorder(),
                elevation = CardDefaults.cardElevation(0.dp),
                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("CONTACT & SUPPORT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Get in Touch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Have suggestions for new lessons, spotted a typo, or need assistance with the app? Visit our GitHub support page to open an issue anytime.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = {
                            linkError = null
                            runCatching { uriHandler.openUri(url) }.onFailure { linkError = "Unable to open browser. Visit $url." }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExternalLinkIcon()
                        Spacer(Modifier.width(8.dp))
                        Text("Open GitHub Support")
                    }
                    linkError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val repoUrl = "https://github.com/aekdev-creator/BodhiBytes"
    val issuesUrl = "$repoUrl/issues"
    var linkError by remember { mutableStateOf<String?>(null) }

    val versionName = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0"
        }.getOrDefault("1.0")
    }

    fun openLink(url: String) {
        linkError = null
        runCatching { uriHandler.openUri(url) }.onFailure { linkError = "Unable to open browser. Visit $url." }
    }

    val highlights = listOf(
        "Structured Modules & Texts" to "Step-by-step lessons covering core concepts, ethical foundations, and curated contemplative readings.",
        "Lesson Quizzes & Glossary" to "Check your understanding with short quizzes and look up key terms whenever you need a quick refresher.",
        "Tailored Reading Experience" to "Save bookmarks and customize text size, line spacing, dark mode, and screen wake behavior."
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text("About BodhiBytes", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item(key = "about_header_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(R.mipmap.ic_launcher), "BodhiBytes Logo", Modifier.size(48.dp))
                            Column {
                                Text("BodhiBytes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Version $versionName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("BodhiBytes offers clear, structured introductions to foundational Buddhist philosophy, ethics, mindfulness, and classical contemplative texts.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Designed for quiet, distraction-free reading and reflection.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "about_what_to_expect_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("WHAT YOU'LL FIND", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        highlights.forEachIndexed { idx, (title, desc) ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item(key = "about_study_note_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("STUDY & REFLECTION NOTE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Buddhism spans diverse traditions, languages, and historical periods. BodhiBytes serves as an approachable study companion rather than a substitute for direct engagement with primary texts, teachers, or practice communities.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "about_project_links_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = cardBorder(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("PROJECT & SUPPORT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Explore the project repository or report typos, lesson suggestions, and issues on GitHub.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { openLink(repoUrl) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ExternalLinkIcon()
                            Spacer(Modifier.width(8.dp))
                            Text("View on GitHub")
                        }
                        OutlinedButton(onClick = { openLink(issuesUrl) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Report an Issue or Suggestion")
                        }
                        linkError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}
