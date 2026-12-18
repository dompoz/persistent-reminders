package com.pinktakhyper.persist.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.R
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.ui.common.DatePickerSheet
import com.pinktakhyper.persist.ui.common.Pictogram
import com.pinktakhyper.persist.ui.common.TimePickerDialog
import com.pinktakhyper.persist.ui.common.styleIcon
import com.pinktakhyper.persist.ui.theme.Band
import com.pinktakhyper.persist.ui.theme.TimeStyle
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val hm = DateTimeFormatter.ofPattern("HH:mm")
private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

private val steps = listOf(OnboardingStep.NAME, OnboardingStep.WHEN, OnboardingStep.STAGES, OnboardingStep.REVIEW)

private val nameIdeas = listOf("Take my pills", "Drink a glass of water", "Meditate")

/**
 * First-run walkthrough: a welcome slide that can be skipped, then four short steps that
 * create a real task with at least one escalation stage. [onFinish] runs after Skip or Save.
 */
@Composable
fun OnboardingScreen(vm: OnboardingViewModel, onFinish: () -> Unit) {
    val step by vm.step.collectAsState()
    val loaded by vm.loaded.collectAsState()

    BackHandler(enabled = step != OnboardingStep.WELCOME) { vm.back() }
    BackHandler(enabled = step == OnboardingStep.WELCOME && !vm.replay) { vm.skip(onFinish) }

    if (!loaded) {
        Box(Modifier.fillMaxSize().background(Band.colors.ground))
        return
    }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val sign = if (forward) 1 else -1
            (slideInHorizontally(tween(300)) { sign * it / 6 } + fadeIn(tween(300)))
                .togetherWith(slideOutHorizontally(tween(200)) { -sign * it / 6 } + fadeOut(tween(200)))
        },
        label = "onboarding-step",
    ) { current ->
        if (current == OnboardingStep.WELCOME) {
            Welcome(
                replay = vm.replay,
                onStart = vm::start,
                onSkip = { vm.skip(onFinish) },
            )
        } else {
            StepScaffold(vm, current, onFinish)
        }
    }
}

@Composable
private fun Welcome(replay: Boolean, onStart: () -> Unit, onSkip: () -> Unit) {
    val ink = Band.colors.ink
    Column(
        Modifier
            .fillMaxSize()
            .background(Band.colors.ground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_launcher_monochrome),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(168.dp).offset(x = (-56).dp).padding(bottom = 8.dp),
        )
        Text(
            "Bindii",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Reminders that stick.",
            style = MaterialTheme.typography.headlineSmall,
            color = ink,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            "Each reminder can start quietly and get harder to ignore. If it's still not done, it pops up again every time you unlock your phone.",
            style = MaterialTheme.typography.bodyLarge,
            color = ink,
            modifier = Modifier.padding(top = 20.dp).widthIn(max = 520.dp),
        )
        Text(
            if (replay) "Walk through setting up a reminder. It takes about a minute."
            else "Let's set up your first one. It takes about a minute.",
            style = MaterialTheme.typography.bodyLarge,
            color = ink,
            modifier = Modifier.padding(top = 12.dp).widthIn(max = 520.dp),
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
        ) {
            Text(if (replay) "Set up a reminder" else "Set up my first reminder", style = MaterialTheme.typography.titleMedium)
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = ink),
        ) {
            Text("Skip for now", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepScaffold(vm: OnboardingViewModel, step: OnboardingStep, onFinish: () -> Unit) {
    val showErrors by vm.showErrors.collectAsState()
    val draft by vm.draft.collectAsState()
    val error = if (showErrors) vm.errorFor(step) else null
    val number = steps.indexOf(step) + 1

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(if (vm.replay) "New reminder" else "Your first reminder") },
                    navigationIcon = {
                        IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    },
                    actions = {
                        TextButton(onClick = { vm.skip(onFinish) }) { Text("Skip") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                StepMeter(number, steps.size)
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    val last = step == OnboardingStep.REVIEW
                    val needsStage = step == OnboardingStep.STAGES && draft.escalations.isEmpty() && draft.canAddEscalation(vm.dayStart)
                    Button(
                        onClick = {
                            when {
                                last -> vm.save(onFinish)
                                needsStage -> vm.addEscalation()
                                else -> vm.next()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Band.colors.ground, contentColor = Band.colors.ink),
                    ) {
                        if (needsStage) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            when {
                                last -> "Save reminder"
                                needsStage -> "Add a stage"
                                else -> "Next"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        var stageCount by remember { mutableStateOf(draft.escalations.size) }
        LaunchedEffect(draft.escalations.size) {
            if (step == OnboardingStep.STAGES && draft.escalations.size > stageCount) scroll.animateScrollTo(scroll.maxValue)
            stageCount = draft.escalations.size
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(bottom = 24.dp),
        ) {
            when (step) {
                OnboardingStep.NAME -> NameStep(vm, draft, error)
                OnboardingStep.WHEN -> WhenStep(vm, draft, error)
                OnboardingStep.STAGES -> StagesStep(vm, draft, showErrors, error)
                OnboardingStep.REVIEW -> ReviewStep(vm, draft, showErrors)
                OnboardingStep.WELCOME -> Unit
            }
        }
    }
}

/** Four flat segments in the sign colour: where you are and how far is left. */
@Composable
private fun StepMeter(current: Int, total: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Step $current of $total" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(if (i < current) Band.colors.ground else MaterialTheme.colorScheme.outlineVariant),
            )
        }
        Text(
            "$current of $total",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun StepHeading(title: String, body: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp).semantics { heading() },
    )
    Text(
        body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
    )
}

@Composable
private fun StepError(text: String?) {
    if (text == null) return
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite; error(text) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameStep(vm: OnboardingViewModel, draft: OnboardingDraft, error: String?) {
    val focus = remember { FocusRequester() }

    StepHeading("What do you want to remember?", "This is the headline of the notification, so keep it short.")
    OutlinedTextField(
        value = draft.name,
        onValueChange = { v -> vm.update { it.copy(name = v) } },
        label = { Text("Name") },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { vm.next() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .focusRequester(focus)
            .semantics { error?.let { error(it) } },
    )
    Text(
        "Or start from one of these",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
    )
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        nameIdeas.forEach { idea ->
            SuggestionChip(
                onClick = { vm.update { it.copy(name = idea) } },
                label = { Text(idea) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun WhenStep(vm: OnboardingViewModel, draft: OnboardingDraft, error: String?) {
    var pickTime by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    StepHeading("When should it start?", "Pick the time of the first reminder. You can change any of this later.")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        val options = listOf(Repeat.DAILY to "Every day", Repeat.ONCE to "Just once")
        options.forEachIndexed { i, (option, label) ->
            SegmentedButton(
                selected = draft.repeat == option,
                onClick = { vm.update { it.copy(repeat = option) } },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
                label = { Text(label) },
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    ValueRow("Time", draft.time.format(hm), Icons.Rounded.Schedule, isError = error != null && draft.repeat == Repeat.ONCE) { pickTime = true }
    if (draft.repeat == Repeat.ONCE) {
        ValueRow("Day", draft.date.format(dayFmt), Icons.Rounded.CalendarToday, isError = error != null) { pickDate = true }
    }
    StepError(error)
    if (error == null) {
        vm.firstReminderLine()?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }

    if (pickTime) {
        TimePickerDialog(draft.time, "First reminder at", { t -> vm.update { it.copy(time = t) } }, { pickTime = false })
    }
    if (pickDate) {
        DatePickerSheet(draft.date, { d -> vm.update { it.copy(date = d) } }, { pickDate = false })
    }
}

@Composable
private fun ValueRow(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, isError: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalButton(
            onClick = onClick,
            modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 168.dp).semantics { contentDescription = "Change $label, $value" },
            colors = if (isError) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
            else ButtonDefaults.filledTonalButtonColors(),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StagesStep(vm: OnboardingViewModel, draft: OnboardingDraft, showErrors: Boolean, error: String?) {
    val stageErrors = if (showErrors) OnboardingValidation.escalationErrors(draft, vm.dayStart) else emptyMap()

    StepHeading(
        "Make it stick",
        "Start gently, then push harder while it's still not done. Each stage replaces the one before.",
    )

    StageBlock(
        number = 1,
        clock = draft.time,
        style = draft.firstStyle,
        onStyle = { s -> vm.update { it.copy(firstStyle = s) } },
        onRemove = null,
    ) {}

    draft.escalations.forEachIndexed { index, esc ->
        val previous = draft.escalations.getOrNull(index - 1)?.afterMinutes ?: 0
        StageBlock(
            number = index + 2,
            clock = draft.time.plusMinutes(esc.afterMinutes.toLong()),
            style = esc.style,
            onStyle = { s -> vm.updateEscalation(index, esc.copy(style = s)) },
            onRemove = { vm.removeEscalation(index) },
            error = stageErrors[index],
            interval = esc.intervalMinutes.takeIf { esc.style == StageStyle.UNLOCK_INTERVAL },
            onInterval = { m -> vm.updateEscalation(index, esc.copy(intervalMinutes = m)) },
        ) {
            AfterChoices(
                selected = esc.afterMinutes,
                isAvailable = { after -> after > previous && fits(draft.time, after, vm.dayStart) },
                onPick = { after -> vm.updateEscalation(index, esc.copy(afterMinutes = after)) },
            )
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 16.dp))
    val canAdd = draft.canAddEscalation(vm.dayStart)
    if (draft.escalations.isEmpty()) {
        Text(
            if (canAdd) "One notification is easy to swipe away and forget. Add a stage that pops up when you next unlock your phone."
            else "There's no room for a second stage before your day ends at ${vm.dayStart.format(hm)}. Go back and pick an earlier time.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        )
    } else if (canAdd) {
        OutlinedButton(
            onClick = { vm.addEscalation() },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 48.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add another stage")
        }
    }
    if (stageErrors.isEmpty()) StepError(error)
}

private fun fits(time: LocalTime, after: Int, dayStart: LocalTime): Boolean {
    val into = ((time.hour * 60 + time.minute) - (dayStart.hour * 60 + dayStart.minute) + 1440) % 1440
    return into + after <= 1439
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AfterChoices(selected: Int, isAvailable: (Int) -> Boolean, onPick: (Int) -> Unit) {
    Text(
        "If it's still not done after",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OnboardingDraft.AFTER_CHOICES.forEach { after ->
            FilterChip(
                selected = selected == after,
                onClick = { onPick(after) },
                enabled = selected == after || isAvailable(after),
                label = { Text(afterLabel(after)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

private fun afterLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes == 60 -> "1 hour"
    else -> "${minutes / 60} hours"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageBlock(
    number: Int,
    clock: LocalTime,
    style: StageStyle,
    onStyle: (StageStyle) -> Unit,
    onRemove: (() -> Unit)?,
    error: String? = null,
    interval: Int? = null,
    onInterval: (Int) -> Unit = {},
    timing: @Composable () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Pictogram(styleIcon(style), size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Text("Stage $number", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(clock.format(hm), style = TimeStyle, modifier = Modifier.padding(end = if (onRemove == null) 12.dp else 0.dp))
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Delete, contentDescription = "Remove stage $number") }
            }
        }
        Column(Modifier.padding(end = 12.dp)) {
            timing()
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                val styles = StageStyle.entries
                styles.forEachIndexed { i, option ->
                    SegmentedButton(
                        selected = style == option,
                        onClick = { onStyle(option) },
                        shape = SegmentedButtonDefaults.itemShape(i, styles.size),
                        icon = {},
                        label = { Text(styleName(option), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            Text(
                styleLine(style),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (interval != null) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15).forEach { m ->
                        FilterChip(
                            selected = interval == m,
                            onClick = { onInterval(m) },
                            label = { Text("Every $m min") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp).semantics { error(it) })
            }
        }
    }
}

private fun styleName(style: StageStyle) = when (style) {
    StageStyle.QUIET -> "Quiet"
    StageStyle.UNLOCK -> "Unlock"
    StageStyle.UNLOCK_INTERVAL -> "Repeat"
}

private fun styleLine(style: StageStyle) = when (style) {
    StageStyle.QUIET -> "Silent notification, no pop-up."
    StageStyle.UNLOCK -> "Pops up every time you unlock the phone."
    StageStyle.UNLOCK_INTERVAL -> "Pops up on unlock, and again every few minutes while the screen stays on."
}

private fun planLine(style: StageStyle, interval: Int) = when (style) {
    StageStyle.QUIET -> "Silent notification"
    StageStyle.UNLOCK -> "Pops up on every unlock"
    StageStyle.UNLOCK_INTERVAL -> "Pops up on unlock, then every $interval min"
}

@Composable
private fun ReviewStep(vm: OnboardingViewModel, draft: OnboardingDraft, showErrors: Boolean) {
    val ink = Band.colors.ink
    StepHeading("Ready to go", "Here's how this reminder will behave. Mark it done from the notification to stop it for the day.")

    Column(
        Modifier
            .fillMaxWidth()
            .background(Band.colors.ground)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pictogram(styleIcon(draft.firstStyle))
            Spacer(Modifier.width(12.dp))
            Text(
                if (draft.repeat == Repeat.DAILY) "Every day · ${draft.time.format(hm)}" else "Once · ${draft.date.format(dayFmt)} at ${draft.time.format(hm)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ink,
            )
        }
        Text(
            draft.name.trim(),
            style = MaterialTheme.typography.displaySmall,
            color = ink,
            modifier = Modifier.padding(top = 14.dp),
        )
    }

    draft.stages().forEachIndexed { index, stage ->
        val minutes = stage.startMinutes ?: 0
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(LocalTime.of(minutes / 60, minutes % 60).format(hm), style = TimeStyle, modifier = Modifier.widthIn(min = 64.dp))
            Spacer(Modifier.width(8.dp))
            Pictogram(styleIcon(stage.style), size = 28.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Stage ${index + 1}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(planLine(stage.style, stage.intervalMinutes), style = MaterialTheme.typography.bodyLarge)
            }
        }
        HorizontalDivider(Modifier.padding(start = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }

    vm.firstReminderLine()?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
        )
    }
    Text(
        "If you don't respond, it's marked missed at the end of the day. You can edit the plan or add more times from the Tasks tab.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
    )
    StepError(
        listOf(OnboardingStep.NAME, OnboardingStep.WHEN, OnboardingStep.STAGES)
            .firstNotNullOfOrNull { vm.errorFor(it) }
            ?.takeIf { showErrors },
    )
}
