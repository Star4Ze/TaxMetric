package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TaxiTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Общий проигрыватель короткого звука щелчка барабана (часы, минуты, заказы)
 * на базе SoundPool с минимальной задержкой и кэшированием AudioManager.
 */
private object WheelTickSoundPlayer {
    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var cachedAudioManager: AudioManager? = null

    @Volatile
    private var soundId: Int = 0

    @Volatile
    private var isLoaded: Boolean = false

    @Volatile
    private var lastPlayElapsedMs: Long = 0L

    fun preload(context: Context) {
        if (soundPool != null) return
        synchronized(this) {
            if (soundPool != null) return
            runCatching {
                val appContext = context.applicationContext
                cachedAudioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0 && sampleId == soundId) {
                        isLoaded = true
                    }
                }
                soundId = pool.load(appContext, R.raw.wheel_tick, 1)
                soundPool = pool
            }
        }
    }

    fun play(context: Context) {
        preload(context)
        val audioManager = cachedAudioManager
        if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayElapsedMs < 28L) return
        lastPlayElapsedMs = now

        val pool = soundPool
        val id = soundId
        if (pool != null && id != 0 && isLoaded) {
            runCatching {
                pool.play(id, 0.85f, 0.85f, 1, 0, 1.0f)
            }
        }
    }
}

/**
 * Компактный вертикальный барабан-колесо для выбора числа (часы, минуты, заказы).
 * - Оптимизирован под 120 Гц: масштаб и прозрачность вычисляются исключительно в фазе отрисовки
 *   (Modifier.graphicsLayer) без рекомпозиций элементов во время прокрутки.
 * - Тактильный отклик (haptic) и короткий звук щелчка при смене значения.
 * - Поддерживает зацикленную прокрутку ([circular] = true).
 * - Нажатие на центральное значение открывает диалог ручного ввода.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelNumberPicker(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    manualInputMax: Int = range.last,
    formatValue: (Int) -> String = { it.toString() },
    testTagPrefix: String = "wheel"
) {
    val colors = TaxiTheme.colors
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(context) {
        WheelTickSoundPlayer.preload(context)
    }

    val itemHeight = 30.dp
    val itemHeightPx = remember(density) { with(density) { itemHeight.toPx() }.coerceAtLeast(1f) }
    val pickerHeight = itemHeight * 3 // Compact 90dp total drum height

    val values = remember(range) { range.toList() }
    val formattedLabels = remember(range) { values.map { formatValue(it) } }
    val size = values.size.coerceAtLeast(1)
    val useCircular = circular && size > 1

    val totalItems = if (useCircular) size * 200 else size
    val midBase = if (useCircular) (totalItems / 2) - ((totalItems / 2) % size) else 0

    val clampedValueOffset = (value - range.first).coerceIn(0, size - 1)
    val initialIndex = midBase + clampedValueOffset

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    var showManualDialog by remember { mutableStateOf(false) }
    var lastEmittedValue by remember { mutableIntStateOf(value) }
    var isInitialized by remember { mutableStateOf(false) }

    fun indexToValue(index: Int): Int {
        val mod = ((index % size) + size) % size
        return values[mod]
    }

    fun currentCenteredIndex(): Int {
        val fractional = listState.firstVisibleItemIndex +
            (listState.firstVisibleItemScrollOffset / itemHeightPx)
        return fractional.roundToInt().coerceIn(0, totalItems - 1)
    }

    // Synchronize external value changes (e.g. manual dialog input or 24h minute clamp)
    LaunchedEffect(value, range) {
        if (value in range) {
            val currentIdx = currentCenteredIndex()
            val currentVal = indexToValue(currentIdx)
            if (currentVal != value && !listState.isScrollInProgress) {
                val targetIdx = if (useCircular) {
                    val baseBlock = currentIdx - (currentIdx % size)
                    (baseBlock + (value - range.first)).coerceIn(0, totalItems - 1)
                } else {
                    (value - range.first).coerceIn(0, size - 1)
                }
                listState.scrollToItem(targetIdx)
            }
            lastEmittedValue = value
        }
    }

    // Emit value + sound + haptic on centered index changes WITHOUT triggering item recompositions
    LaunchedEffect(listState, range, itemHeightPx) {
        snapshotFlow { currentCenteredIndex() }
            .distinctUntilChanged()
            .collect { idx ->
                val newVal = indexToValue(idx)
                if (!isInitialized) {
                    isInitialized = true
                    lastEmittedValue = newVal
                    return@collect
                }
                if (newVal != lastEmittedValue) {
                    lastEmittedValue = newVal
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    WheelTickSoundPlayer.play(context)
                    latestOnValueChange(newVal)
                }
            }
    }

    // Silently recenter circular list when idle if user scrolled near either boundary
    if (useCircular) {
        LaunchedEffect(listState, range) {
            snapshotFlow { listState.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling ->
                    if (!scrolling) {
                        val cur = currentCenteredIndex()
                        val edgeMargin = size * 10
                        if (cur < edgeMargin || cur > totalItems - edgeMargin) {
                            val mod = ((cur % size) + size) % size
                            listState.scrollToItem(midBase + mod)
                        }
                    }
                }
        }
    }

    val textStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 26.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pickerHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.cardTonal)
                .testTag("${testTagPrefix}_picker"),
            contentAlignment = Alignment.Center
        ) {
            // Center highlight band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.cardSurface)
            )

            if (value > range.last) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clickable { showManualDialog = true }
                        .testTag("${testTagPrefix}_manual_trigger"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatValue(value),
                        style = textStyle,
                        color = colors.primaryText,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    flingBehavior = flingBehavior,
                    contentPadding = PaddingValues(vertical = itemHeight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pickerHeight),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(
                        count = totalItems,
                        key = { it },
                        contentType = { "wheel_digit" }
                    ) { index ->
                        val mod = ((index % size) + size) % size
                        val labelText = formattedLabels[mod]

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clickable {
                                    val centered = currentCenteredIndex()
                                    if (index == centered) {
                                        showManualDialog = true
                                    } else {
                                        scope.launch {
                                            listState.animateScrollToItem(index)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = labelText,
                                style = textStyle,
                                color = colors.primaryText,
                                modifier = Modifier.graphicsLayer {
                                    val centerFloat = listState.firstVisibleItemIndex +
                                        (listState.firstVisibleItemScrollOffset / itemHeightPx)
                                    val dist = abs(index - centerFloat).coerceIn(0f, 2f)
                                    val scale = if (dist <= 1f) {
                                        1.0f - 0.42f * dist
                                    } else {
                                        0.58f - 0.14f * (dist - 1f)
                                    }
                                    val alphaVal = if (dist <= 1f) {
                                        1.0f - 0.66f * dist
                                    } else {
                                        0.34f - 0.24f * (dist - 1f)
                                    }
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = alphaVal
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        var textInput by remember(value) { mutableStateOf(if (value == 0) "" else value.toString()) }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = label.ifBlank { "Ввод значения" },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { raw ->
                            textInput = raw.filter { it.isDigit() }.take(4)
                            errorText = null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("Значение (${range.first}–$manualInputMax)") },
                        isError = errorText != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_manual_input")
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.trendNegative
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = if (textInput.isBlank()) range.first else textInput.toIntOrNull()
                        if (parsed == null || parsed !in range.first..manualInputMax) {
                            errorText = "Допустимо от ${range.first} до $manualInputMax"
                        } else {
                            latestOnValueChange(parsed)
                            if (parsed in range) {
                                scope.launch {
                                    val targetIdx = if (useCircular) {
                                        val cur = currentCenteredIndex()
                                        val base = cur - (cur % size)
                                        (base + (parsed - range.first)).coerceIn(0, totalItems - 1)
                                    } else {
                                        (parsed - range.first).coerceIn(0, size - 1)
                                    }
                                    listState.scrollToItem(targetIdx)
                                }
                            }
                            showManualDialog = false
                        }
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_manual_confirm")
                ) {
                    Text("Готово", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }
}
