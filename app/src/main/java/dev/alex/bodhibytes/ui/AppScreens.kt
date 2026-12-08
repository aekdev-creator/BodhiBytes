package dev.alex.bodhibytes.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.alex.bodhibytes.R
import kotlin.math.abs

@Composable
private fun ScreenLabel(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = color)
}

@Composable
private fun SurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke = cardBorder(),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = CardShape, border = border, elevation = CardDefaults.cardElevation(0.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor), content = content
    )
}

@Composable
private fun BackTopBar(title: String, onBackClick: () -> Unit) {
    BodhiBytesTopBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
    )
}

private data class ModuleSectionUi(
    val spec: CurriculumModuleSpec,
    val lessons: List<Lesson>
)

@Composable
private fun ModuleSectionHeaderCard(
    module: CurriculumModuleSpec,
    lessonCount: Int,
    completedCount: Int,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    val countLabel = if (completedCount > 0) {
        "$completedCount OF $lessonCount COMPLETED"
    } else if (lessonCount == 1) {
        "1 LESSON"
    } else {
        "$lessonCount LESSONS"
    }
    SurfaceCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        onClick = onToggleExpanded
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ScreenLabel(countLabel)
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (module.summary.isNotBlank()) {
                    Text(
                        text = module.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse ${module.title}" else "Expand ${module.title}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LessonListScreen(
    initialIndex: Int, initialOffset: Int,
    openedModuleKeys: Set<String> = emptySet(),
    collapsedModuleKeys: Set<String> = emptySet(),
    searchQuery: String = "",
    isSearchActive: Boolean = false,
    onSearchActiveChanged: (Boolean) -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    lastReadLesson: Lesson? = null,
    lessonProgressById: Map<Int, LessonProgress> = emptyMap(),
    isDarkMode: Boolean = false, isLoadingCurriculum: Boolean = false,
    allLessons: List<Lesson> = remember { CurriculumAssetStore.getCachedCurriculum() },
    onRetryCurriculum: () -> Unit = {},
    onModuleHeaderClicked: (moduleKey: String, currentlyExpanded: Boolean) -> Unit,
    onScrollChanged: (Int, Int) -> Unit,
    onLessonSelected: (Lesson) -> Unit, onContinueReadingClick: (Lesson) -> Unit = {},
    onClearReadingProgress: () -> Unit = {},
    onToggleLessonCompleted: (Int, Boolean) -> Unit = { _, _ -> },
    onMenuClick: () -> Unit
) {
    val trimmedQuery = searchQuery.trim()
    val searchFocusRequester = remember { FocusRequester() }
    val filteredLessons = remember(allLessons, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else allLessons.filter {
            it.title.contains(trimmedQuery, true) ||
                it.summary.contains(trimmedQuery, true) ||
                it.searchableText().contains(trimmedQuery, true)
        }
    }
    val introLesson = remember(allLessons) {
        allLessons.find { it.id == CurriculumStructure.INTRO_LESSON_ID }
    }
    val moduleSections = remember(allLessons) {
        if (allLessons.isEmpty()) emptyList()
        else {
            val byId = allLessons.associateBy { it.id }
            val configuredIds = CurriculumStructure.modules.flatMap { it.lessonIds }.toSet()
            val sections = CurriculumStructure.modules.mapNotNull { spec ->
                val lessons = spec.lessonIds.distinct().mapNotNull { byId[it] }
                if (lessons.isEmpty()) null else ModuleSectionUi(spec, lessons)
            }
            val ungrouped = allLessons
                .filter { it.id !in configuredIds && !CurriculumStructure.isStandaloneHomeLesson(it.id) }
                .sortedWith(compareBy({ it.order ?: Int.MAX_VALUE }, { it.id }))
            if (ungrouped.isEmpty()) sections
            else sections + ModuleSectionUi(
                spec = CurriculumModuleSpec(
                    key = "additional_lessons",
                    title = "Additional Lessons",
                    summary = "Extra lessons outside the primary modules.",
                    lessonIds = ungrouped.map { it.id }
                ),
                lessons = ungrouped
            )
        }
    }

    val listState = rememberLazyListState(initialIndex, initialOffset)

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            searchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(listState, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { (i, o) -> onScrollChanged(i, o) }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = {
                    if (isSearchActive) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp)
                                .focusRequester(searchFocusRequester),
                            singleLine = true,
                            shape = CardShape,
                            placeholder = {
                                Text(
                                    "Search lessons or terms…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(painterResource(R.mipmap.ic_launcher), "App Icon", Modifier.size(28.dp))
                            Text("BodhiBytes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                },
                navigationIcon = {
                    if (isSearchActive) {
                        IconButton(onClick = { onSearchActiveChanged(false) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close Search")
                        }
                    } else {
                        IconButton(onClick = onMenuClick) {
                            Icon(Icons.Default.Menu, "Open Navigation Drawer")
                        }
                    }
                },
                actions = {
                    if (isSearchActive) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Default.Close, "Clear Search")
                            }
                        }
                    } else {
                        IconButton(onClick = { onSearchActiveChanged(true) }) {
                            Icon(Icons.Default.Search, "Search Lessons")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (trimmedQuery.isNotEmpty()) {
                item(key = "search_results_header") {
                    ScreenLabel(if (filteredLessons.size == 1) "1 MATCH" else "${filteredLessons.size} MATCHES")
                }
                if (filteredLessons.isEmpty()) {
                    item(key = "search_empty_state") {
                        SurfaceCard {
                            Text("No lessons matched \"$trimmedQuery\".", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
                        }
                    }
                } else {
                    filteredLessons.forEach { lesson ->
                        val progress = lessonProgressById[lesson.id]
                        val completed = progress?.completed == true
                        item(key = "search_lesson_${lesson.id}") {
                            LessonCard(
                                lesson = lesson,
                                showSummary = false,
                                isExpandedLesson = false,
                                isCompleted = completed,
                                progressFraction = estimateLessonProgressFraction(lesson, progress),
                                onToggleCompleted = { onToggleLessonCompleted(lesson.id, !completed) }
                            ) { onLessonSelected(lesson) }
                        }
                    }
                }
            } else {
                if (lastReadLesson != null) {
                    item(key = "continue_reading_card") {
                        ContinueReadingCard(lastReadLesson, { onContinueReadingClick(lastReadLesson) }, onClearReadingProgress, isDarkMode)
                    }
                }
                if (introLesson != null) {
                    val introProgress = lessonProgressById[introLesson.id]
                    val introCompleted = introProgress?.completed == true
                    item(key = "home_intro_lesson_${introLesson.id}") {
                        LessonCard(
                            lesson = introLesson,
                            showSummary = false,
                            isExpandedLesson = false,
                            isCompleted = introCompleted,
                            progressFraction = estimateLessonProgressFraction(introLesson, introProgress),
                            onToggleCompleted = { onToggleLessonCompleted(introLesson.id, !introCompleted) }
                        ) { onLessonSelected(introLesson) }
                    }
                }
                if (allLessons.isEmpty() && !isLoadingCurriculum) {
                    item(key = "curriculum_empty_retry_card") {
                        SurfaceCard {
                            Column(Modifier.fillMaxWidth().padding(18.dp), Arrangement.spacedBy(10.dp)) {
                                ScreenLabel("CURRICULUM UNAVAILABLE")
                                Text("Lessons couldn't be loaded right now. Try loading the curriculum again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(onClick = onRetryCurriculum, shape = CircleShape) { Text("Retry") }
                            }
                        }
                    }
                }
                moduleSections.forEach { section ->
                    val moduleKey = section.spec.key
                    val isExpanded = moduleKey in openedModuleKeys && moduleKey !in collapsedModuleKeys
                    val completedInModule = section.lessons.count { lessonProgressById[it.id]?.completed == true }
                    item(key = "module_header_$moduleKey") {
                        ModuleSectionHeaderCard(
                            module = section.spec,
                            lessonCount = section.lessons.size,
                            completedCount = completedInModule,
                            isExpanded = isExpanded,
                            onToggleExpanded = { onModuleHeaderClicked(moduleKey, isExpanded) }
                        )
                    }
                    if (isExpanded) {
                        section.lessons.forEach { lesson ->
                            val progress = lessonProgressById[lesson.id]
                            val completed = progress?.completed == true
                            item(key = "home_lesson_${moduleKey}_${lesson.id}") {
                                LessonCard(
                                    lesson = lesson,
                                    showSummary = false,
                                    isExpandedLesson = false,
                                    isCompleted = completed,
                                    progressFraction = estimateLessonProgressFraction(lesson, progress),
                                    onToggleCompleted = { onToggleLessonCompleted(lesson.id, !completed) }
                                ) { onLessonSelected(lesson) }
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
    nextLesson: Lesson? = null,
    isBookmarked: Boolean,
    isCompleted: Boolean = false,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    readingFontSize: ReadingFontSize = ReadingFontSize.DEFAULT,
    readingLineSpacing: ReadingLineSpacing = ReadingLineSpacing.COMFORTABLE,
    keepScreenAwake: Boolean = true,
    onScrollChanged: (Int, Int) -> Unit = { _, _ -> },
    onReachedBottom: () -> Unit = {},
    onToggleCompleted: (Boolean) -> Unit = {},
    onBookmarkClick: () -> Unit,
    onBackClick: () -> Unit,
    onContinueReadingClick: (Lesson) -> Unit = {},
    onReturnToHomeClick: () -> Unit = {}
) {
    val context = LocalContext.current
    DisposableEffect(keepScreenAwake) {
        val window = (context as? Activity)?.window; val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (keepScreenAwake) window?.addFlags(flag) else window?.clearFlags(flag)
        onDispose { window?.clearFlags(flag) }
    }
    var contentBlocks by remember(lesson.id, lesson.content, lesson.blocks) {
        mutableStateOf(
            CurriculumAssetStore.getCachedContentBlocks(lesson.id)
                ?: if (lesson.content.isEmpty() && lesson.blocks.isEmpty()) emptyList() else buildLessonContentBlocks(lesson)
        )
    }
    LaunchedEffect(lesson.id, lesson.content, lesson.blocks) {
        if (CurriculumAssetStore.getCachedContentBlocks(lesson.id) == null) contentBlocks = CurriculumAssetStore.getContentBlocks(lesson)
    }
    val blockWeights = remember(lesson.id, contentBlocks) {
        CurriculumAssetStore.getCachedBlockWeights(lesson.id) ?: contentBlocks.map { it.readingWeight() }
    }
    val detailListState = rememberLazyListState(initialScrollIndex, initialScrollOffset)
    var liveProgress by remember(lesson.id, isCompleted, initialScrollIndex, initialScrollOffset, contentBlocks, blockWeights) {
        mutableStateOf(
            computeLessonProgressFraction(
                blocks = contentBlocks,
                index = initialScrollIndex,
                offset = initialScrollOffset,
                completed = isCompleted,
                weights = blockWeights
            )
        )
    }

    LaunchedEffect(detailListState, lesson.id, contentBlocks, blockWeights, isCompleted) {
        var lastPersistedIndex = initialScrollIndex
        var lastPersistedOffset = initialScrollOffset
        var markedFinishedThisSession = isCompleted

        snapshotFlow {
            val layoutInfo = detailListState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
            val atBottom = layoutInfo.totalItemsCount > 0 &&
                lastVisible != null &&
                lastVisible.index >= layoutInfo.totalItemsCount - 1 &&
                (lastVisible.offset + lastVisible.size) <= layoutInfo.viewportEndOffset + 24
            Triple(detailListState.firstVisibleItemIndex, detailListState.firstVisibleItemScrollOffset, atBottom)
        }.collect { (index, offset, atBottom) ->
            val layoutInfo = detailListState.layoutInfo
            liveProgress = computeLessonProgressFraction(
                blocks = contentBlocks,
                index = index,
                offset = offset,
                completed = atBottom,
                weights = blockWeights,
                layoutInfo = layoutInfo
            )
            if (atBottom) {
                if (!markedFinishedThisSession) {
                    markedFinishedThisSession = true
                    onReachedBottom()
                }
                lastPersistedIndex = 0
                lastPersistedOffset = 0
            } else {
                markedFinishedThisSession = false
                if (index != lastPersistedIndex || abs(offset - lastPersistedOffset) >= 120) {
                    lastPersistedIndex = index
                    lastPersistedOffset = offset
                    onScrollChanged(index, offset)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BodhiBytesTopBar(
                title = { Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { onToggleCompleted(!isCompleted) }) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = if (isCompleted) "Mark as Incomplete" else "Mark as Completed",
                            tint = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onBookmarkClick) {
                        Icon(
                            if (isBookmarked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            if (isBookmarked) "Remove Bookmark" else "Add Bookmark",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                progress = liveProgress
            )
        }
    ) { innerPadding ->
        LazyColumn(state = detailListState, modifier = Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(readingLineSpacing.paragraphSpacing)) {
            items(contentBlocks.size) { index ->
                when (val block = contentBlocks[index]) {
                    is ContentBlock.SectionHeading -> Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), Arrangement.spacedBy(6.dp)) {
                        Text(block.title, fontSize = readingFontSize.titleFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    }
                    is ContentBlock.NumberedCard -> SurfaceCard {
                        Row(Modifier.fillMaxWidth().padding(14.dp), Arrangement.spacedBy(12.dp)) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(26.dp)) {
                                Box(contentAlignment = Alignment.Center) { Text(block.number, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                            }
                            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                                Text(block.title, fontSize = readingFontSize.bodyFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(block.body, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    is ContentBlock.KeyValueCard -> SurfaceCard {
                        Column(Modifier.fillMaxWidth().padding(14.dp), Arrangement.spacedBy(4.dp)) {
                            Text(block.term, fontSize = readingFontSize.bodyFontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(block.definition, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    is ContentBlock.VerseBlock -> Surface(Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surfaceVariant, border = cardBorder()) {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)).background(MaterialTheme.colorScheme.primary))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
                                block.lines.forEach { Text(it, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface) }
                            }
                        }
                    }
                    is ContentBlock.QuotedParagraph -> Text(
                        block.text,
                        fontSize = readingFontSize.bodyFontSize,
                        lineHeight = readingLineSpacing.lineHeight,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp)
                    )
                    is ContentBlock.SourceNote -> Surface(Modifier.fillMaxWidth().padding(top = 4.dp), RoundedCornerShape(10.dp), MaterialTheme.colorScheme.surfaceVariant.copy(0.7f), border = cardBorder()) {
                        Text(block.text, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                    }
                    is ContentBlock.BodyParagraph -> Text(block.text, fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                }
            }
            if (lesson.searchableText().isNotBlank() || lesson.summary.isNotBlank()) {
                item(key = "lesson_footer_navigation_button") {
                    Spacer(Modifier.height(8.dp))
                    if (nextLesson != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onReturnToHomeClick,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text(
                                    "Return Home",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onContinueReadingClick(nextLesson) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                            ) {
                                Text(
                                    "Continue Reading",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = onReturnToHomeClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                        ) {
                            Text(
                                "Return to Home",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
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
        val stroke = 1.8.dp.toPx(); val inset = size.width * 0.14f; val boxTop = size.height * 0.28f; val boxRight = size.width * 0.72f; val boxBottom = size.height - inset
        val join = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(Path().apply { moveTo(size.width * 0.48f, boxTop); lineTo(inset, boxTop); lineTo(inset, boxBottom); lineTo(boxRight, boxBottom); lineTo(boxRight, size.height * 0.52f) }, tint, style = join)
        val arrowTop = inset; val arrowRight = size.width - inset; val head = size.width * 0.26f
        drawLine(tint, Offset(size.width * 0.48f, size.height * 0.52f), Offset(arrowRight, arrowTop), stroke, StrokeCap.Round)
        drawPath(Path().apply { moveTo(arrowRight - head, arrowTop); lineTo(arrowRight, arrowTop); lineTo(arrowRight, arrowTop + head) }, tint, style = join)
    }
}

@Composable
fun BookmarksScreen(
    bookmarkedIds: Set<Int>, allLessons: List<Lesson>,
    lessonProgressById: Map<Int, LessonProgress> = emptyMap(),
    initialIndex: Int, initialOffset: Int, onScrollChanged: (Int, Int) -> Unit,
    onLessonSelected: (Lesson) -> Unit,
    onToggleLessonCompleted: (Int, Boolean) -> Unit = { _, _ -> },
    onBackClick: () -> Unit
) {
    val bookmarkedLessons = remember(bookmarkedIds, allLessons) { allLessons.filter { it.id in bookmarkedIds } }
    val listState = rememberLazyListState(initialIndex, initialOffset)
    LaunchedEffect(listState) { snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { (i, o) -> onScrollChanged(i, o) } }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackTopBar("Bookmarks", onBackClick) }) { innerPadding ->
        if (bookmarkedLessons.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("No bookmarked lessons yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                bookmarkedLessons.forEach { lesson ->
                    val progress = lessonProgressById[lesson.id]
                    val completed = progress?.completed == true
                    item(key = lesson.id) {
                        LessonCard(
                            lesson = lesson,
                            showSummary = false,
                            isExpandedLesson = false,
                            isCompleted = completed,
                            progressFraction = estimateLessonProgressFraction(lesson, progress),
                            onToggleCompleted = { onToggleLessonCompleted(lesson.id, !completed) }
                        ) { onLessonSelected(lesson) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isDarkMode: Boolean, readingFontSize: ReadingFontSize, readingLineSpacing: ReadingLineSpacing, keepScreenAwake: Boolean,
    onDarkModeChanged: (Boolean) -> Unit, onReadingFontSizeChanged: (ReadingFontSize) -> Unit,
    onReadingLineSpacingChanged: (ReadingLineSpacing) -> Unit, onKeepScreenAwakeChanged: (Boolean) -> Unit, onBackClick: () -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackTopBar("Settings", onBackClick) }) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                SurfaceCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(14.dp)) {
                        ScreenLabel("APPEARANCE")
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
                SurfaceCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                        ScreenLabel("READING TYPOGRAPHY")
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
                            Column(Modifier.padding(14.dp), Arrangement.spacedBy(readingLineSpacing.paragraphSpacing)) {
                                ScreenLabel("PREVIEW")
                                Text("Mindfulness is the gentle awareness of the present moment, observed with clarity, patience, and compassion.", fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurface)
                                Text("Adjusting text size and spacing helps keep longer contemplative readings comfortable to read.", fontSize = readingFontSize.bodyFontSize, lineHeight = readingLineSpacing.lineHeight, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { BackTopBar("Feedback & Support", onBackClick) }) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
            SurfaceCard {
                Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp)) {
                    ScreenLabel("CONTACT & SUPPORT")
                    Text("Get in Touch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Have suggestions for new lessons, spotted a typo, or need assistance with the app? Visit our GitHub support page to open an issue anytime.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { linkError = null; runCatching { uriHandler.openUri(url) }.onFailure { linkError = "Unable to open browser. Visit $url." } },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { ExternalLinkIcon(); Spacer(Modifier.width(8.dp)); Text("Open GitHub Support") }
                    linkError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private data class AboutFeatureHighlight(
    val title: String,
    val description: String
)

private val RetroCreditsBg = Color(0xFF070709)
private val RetroPanelBg = Color(0xFF101218)
private val RetroBrickLight = Color(0xFFD8DCE6)
private val RetroBrickMid = Color(0xFF8C93A4)
private val RetroBrickDark = Color(0xFF474C59)
private val RetroCyan = Color(0xFF4FC3F7)
private val RetroGreen = Color(0xFF66BB6A)
private val RetroAmber = Color(0xFFFFB74D)
private val RetroCoral = Color(0xFFFF7043)

@Composable
private fun RetroBrickBorderFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val brickThickness = 12.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(RetroCreditsBg)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val bw = 18.dp.toPx()
            val bh = brickThickness.toPx()
            val mortar = 1.6.dp.toPx()

            fun drawBrick(x: Float, y: Float, w: Float, h: Float) {
                drawRect(color = RetroBrickDark, topLeft = Offset(x, y), size = androidx.compose.ui.geometry.Size(w, h))
                drawRect(
                    color = RetroBrickMid,
                    topLeft = Offset(x + mortar, y + mortar),
                    size = androidx.compose.ui.geometry.Size(
                        (w - mortar * 2f).coerceAtLeast(0f),
                        (h - mortar * 2f).coerceAtLeast(0f)
                    )
                )
                drawLine(
                    color = RetroBrickLight,
                    start = Offset(x + mortar, y + mortar),
                    end = Offset((x + w - mortar).coerceAtLeast(x + mortar), y + mortar),
                    strokeWidth = mortar
                )
                drawLine(
                    color = RetroBrickLight,
                    start = Offset(x + mortar, y + mortar),
                    end = Offset(x + mortar, (y + h - mortar).coerceAtLeast(y + mortar)),
                    strokeWidth = mortar
                )
            }

            var rowIdx = 0
            for (y in listOf(0f, (size.height - bh).coerceAtLeast(0f))) {
                val offsetX = if (rowIdx % 2 == 1) -(bw * 0.5f) else 0f
                var x = offsetX
                while (x < size.width) {
                    drawBrick(x, y, bw, bh)
                    x += bw
                }
                rowIdx++
            }

            var y = bh
            var sideRow = 1
            while (y < size.height - bh) {
                val h = bh.coerceAtMost((size.height - bh - y).coerceAtLeast(0f))
                val shift = if (sideRow % 2 == 1) 2.dp.toPx() else 0f
                drawBrick(shift, y, bw * 0.68f, h)
                drawBrick((size.width - bw * 0.68f - shift).coerceAtLeast(0f), y, bw * 0.68f, h)
                y += bh
                sideRow++
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            content = content
        )
    }
}

@Composable
private fun RetroCreditsSectionHeader(
    label: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = accentColor
        )
        Text(
            text = ".".repeat(28),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            color = accentColor.copy(alpha = 0.65f),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun AboutScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current

    val versionName = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION") context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0"
        }.getOrDefault("1.0")
    }

    val totalLessonCount = CurriculumStructure.mainCurriculumLessonIds.distinct().size

    val highlights = remember(totalLessonCount) {
        listOf(
            AboutFeatureHighlight(
                title = "Structured Lessons",
                description = "Browse $totalLessonCount lessons covering the Buddha's early teachings, the Fire Sermon, the Eightfold Path, the Five Precepts, and mental training."
            )
        )
    }

    val underTheHoodText = remember {
        "Built with Kotlin and Jetpack Compose using Material 3 components and custom Canvas drawing, BodhiBytes decodes bundled JSON curriculum data and loads lessons locally with in-memory caching, persistent reading progress and scroll positions, dark mode and typography customization, and an optional keep-screen-awake setting during reading."
    }

    Scaffold(
        containerColor = RetroCreditsBg,
        topBar = {
            BackTopBar("About BodhiBytes", onBackClick)
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(RetroCreditsBg)
                .padding(innerPadding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "about_header_card") {
                RetroBrickBorderFrame {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RetroPanelBg, RoundedCornerShape(6.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = RetroCreditsBg,
                                border = BorderStroke(1.5.dp, RetroAmber)
                            ) {
                                Image(
                                    painter = painterResource(R.mipmap.ic_launcher),
                                    contentDescription = "BodhiBytes Logo",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .padding(4.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "BodhiBytes",
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = RetroCyan
                                )
                                Text(
                                    text = "Version $versionName",
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RetroGreen
                                )
                            }
                        }

                        HorizontalDivider(color = RetroBrickDark)

                        Text(
                            text = "BodhiBytes is an offline study companion offering clear, structured lessons on Buddhist philosophy, ethics, compassion, and wisdom.",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RetroBrickLight
                        )
                        Text(
                            text = "Lessons load locally from bundled JSON curriculum data for calm, self-paced reading.",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RetroAmber
                        )
                    }
                }
            }

            item(key = "about_what_to_expect_card") {
                RetroBrickBorderFrame {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RetroPanelBg, RoundedCornerShape(6.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RetroCreditsSectionHeader(
                            label = "WHAT'S IN THE APP",
                            accentColor = RetroCoral
                        )

                        highlights.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(color = RetroBrickDark)
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = RetroGreen
                                )
                                Text(
                                    text = item.description,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RetroBrickLight
                                )
                            }
                        }

                        HorizontalDivider(color = RetroBrickDark)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Under the Hood",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RetroCyan
                            )
                            Text(
                                text = underTheHoodText,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RetroBrickLight
                            )
                        }
                    }
                }
            }
        }
    }
}
