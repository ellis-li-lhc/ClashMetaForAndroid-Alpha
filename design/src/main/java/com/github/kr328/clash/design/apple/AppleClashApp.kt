package com.github.kr328.clash.design.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.earth.EarthGeoCatalog
import com.github.kr328.clash.design.earth.EarthLocation
import com.github.kr328.clash.design.earth.EarthMapContainerView
import com.github.kr328.clash.design.earth.EarthPin
import com.github.kr328.clash.service.model.Profile

@Composable
fun AppleClashApp(
    state: AppleUiState,
    callbacks: AppleUiCallbacks,
) {
    val palette = remember(state.isDark) { applePalette(state.isDark) }
    var activeTab by remember { mutableStateOf(AppleTab.Earth) }
    var sheetExpanded by remember { mutableStateOf(true) }
    var lastFlownLocationCode by remember { mutableStateOf("") }

    // Resolve active exit node & map pins from real Clash proxies
    val selectedProxy = remember(state.currentGroupProxies, state.currentGroupNow) {
        state.currentGroupProxies.firstOrNull { it.name == state.currentGroupNow }
            ?: state.currentGroupProxies.firstOrNull()
    }

    val exitLocation = remember(selectedProxy, state.currentGroupNow) {
        EarthGeoCatalog.resolveLocation(state.currentGroupNow)
            ?: selectedProxy?.let { EarthGeoCatalog.resolveLocation(it.name) }
            ?: EarthGeoCatalog.DEFAULT_EXIT
    }

    val earthPins = remember(state.currentGroupProxies, state.currentGroupNow) {
        val byCity = LinkedHashMap<String, EarthPin>()
        for (proxy in state.currentGroupProxies) {
            val loc = EarthGeoCatalog.resolveLocation(proxy.name) ?: continue
            val isSel = proxy.name == state.currentGroupNow
            if (isSel || !byCity.containsKey(loc.code)) {
                byCity[loc.code] = EarthPin(
                    id = proxy.name,
                    name = proxy.name,
                    location = loc,
                    delayMs = proxy.delay,
                    isSelected = isSel,
                )
            }
        }
        byCity.values.toList()
    }

    val earthAlpha by animateFloatAsState(
        targetValue = if (activeTab == AppleTab.Earth) 1f else 0.14f,
        label = "earthAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // 1. Full-bleed OpenGL ES 2K Satellite 3D Earth (always alive underneath, dimmed on sub-tabs)
        EarthGlobeHost(
            isDark = state.isDark,
            isRunning = state.clashRunning,
            sheetExpanded = sheetExpanded,
            showLabels = activeTab == AppleTab.Earth,
            exitLocation = exitLocation,
            pins = earthPins,
            shouldFlyToExit = exitLocation.code != lastFlownLocationCode,
            onFlew = { lastFlownLocationCode = exitLocation.code },
            onPinTapped = { pin ->
                if (state.clashRunning && state.currentGroupSelectable) {
                    callbacks.onSelectProxy(state.selectedGroupIndex, pin.id)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .alpha(earthAlpha)
        )

        // Subtle ambient frosted glow behind sub-tabs
        if (activeTab != AppleTab.Earth) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (state.isDark) {
                                listOf(Color(0xD8050812), Color(0xEB070C18))
                            } else {
                                listOf(Color(0xD9EAF2FC), Color(0xECF3F6FB))
                            }
                        )
                    )
            )
        }

        // 2. Active Tab Content + Floating Liquid Glass Bottom Dock
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    AppleTab.Earth -> EarthHomeTab(
                        state = state,
                        palette = palette,
                        exitLocation = exitLocation,
                        selectedProxy = selectedProxy,
                        sheetExpanded = sheetExpanded,
                        onToggleSheet = { sheetExpanded = !sheetExpanded },
                        onJumpToProxy = { activeTab = AppleTab.Proxy },
                        callbacks = callbacks,
                    )
                    AppleTab.Proxy -> ProxyTab(
                        state = state,
                        palette = palette,
                        callbacks = callbacks,
                    )
                    AppleTab.Profiles -> ProfilesTab(
                        state = state,
                        palette = palette,
                        callbacks = callbacks,
                    )
                    AppleTab.Settings -> SettingsTab(
                        state = state,
                        palette = palette,
                        callbacks = callbacks,
                    )
                }
            }

            // Floating iOS 26 Liquid Glass Tab Bar
            FloatingGlassDock(
                activeTab = activeTab,
                palette = palette,
                onSelectTab = { activeTab = it },
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun EarthGlobeHost(
    isDark: Boolean,
    isRunning: Boolean,
    sheetExpanded: Boolean,
    showLabels: Boolean,
    exitLocation: EarthLocation,
    pins: List<EarthPin>,
    shouldFlyToExit: Boolean,
    onFlew: () -> Unit,
    onPinTapped: (EarthPin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var containerRef by remember { mutableStateOf<EarthMapContainerView?>(null) }
    val latestOnPinTapped by rememberUpdatedState(onPinTapped)

    DisposableEffect(lifecycleOwner, containerRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> containerRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> containerRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            EarthMapContainerView(ctx) { pin ->
                latestOnPinTapped(pin)
            }.also { containerRef = it }
        },
        update = { view ->
            view.showLabels = showLabels
            val r = view.glView.earthRenderer
            r.isDark = isDark
            r.isRunning = isRunning
            r.sheetExpanded = sheetExpanded
            r.updateRoute(
                origin = EarthGeoCatalog.LOCAL_ORIGIN,
                exit = exitLocation,
                allPins = pins,
                flyToRoute = shouldFlyToExit,
            )
            if (shouldFlyToExit) onFlew()
        }
    )
}

@Composable
private fun EarthHomeTab(
    state: AppleUiState,
    palette: ApplePalette,
    exitLocation: EarthLocation,
    selectedProxy: Proxy?,
    sheetExpanded: Boolean,
    onToggleSheet: () -> Unit,
    onJumpToProxy: () -> Unit,
    callbacks: AppleUiCallbacks,
) {
    val delayMs = selectedProxy?.delay ?: 0
    val delayText = delayLabel(delayMs)
    val (delayFg, delayBg) = delayColors(delayMs, palette)
    val routeLabel = "${EarthGeoCatalog.LOCAL_ORIGIN.city} → ${exitLocation.flag} ${exitLocation.city}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Floating Apple Maps Glass Pills (minimal: route pill + logs icon)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassSurface(
                palette = palette,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable { onJumpToProxy() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.clashRunning) palette.green else palette.subtext)
                    )
                    Text(
                        text = routeLabel,
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            LiquidGlassSurface(
                palette = palette,
                shape = CircleShape,
                modifier = Modifier
                    .size(38.dp)
                    .clickable { callbacks.onOpenLogs() }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = "日志",
                    tint = palette.text,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.Center)
                )
            }
        }

        // Collapsible Apple Maps Liquid Glass Dashboard Sheet
        LiquidGlassSurface(
            palette = palette,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sheet Grabber
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onToggleSheet() }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.text.copy(alpha = 0.28f))
                    )
                }

                // Active Node Status + Power Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when {
                                    state.clashRunning && state.currentGroupNow.isNotBlank() -> state.currentGroupNow
                                    state.activeProfile != null -> state.activeProfile.name
                                    else -> "Clash Meta"
                                },
                                color = palette.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (state.clashRunning && delayText.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(delayBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = delayText,
                                        color = delayFg,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        val subtitle = if (state.clashRunning) {
                            val dist = EarthGeoCatalog.haversineKm(EarthGeoCatalog.LOCAL_ORIGIN, exitLocation)
                            val proto = selectedProxy?.type?.ifBlank { "Mihomo" } ?: "Mihomo"
                            "$proto · ${exitLocation.city} · ${dist} km"
                        } else {
                            state.activeProfile?.let { "已选配置：${it.name} · 轻点右侧启动" }
                                ?: "尚未激活配置 · 请先在配置页导入订阅"
                        }
                        Text(
                            text = subtitle,
                            color = palette.subtext,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    val powerBrush = if (state.clashRunning) {
                        Brush.linearGradient(listOf(palette.blue, palette.blueEnd))
                    } else {
                        SolidColor(palette.muted)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(powerBrush)
                            .clickable { callbacks.onToggleStatus() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "开关",
                            tint = if (state.clashRunning) Color.White else palette.text,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (state.clashRunning) "已连接" else "连接",
                            color = if (state.clashRunning) Color.White else palette.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Expanded Dashboard Section: Live Speed Waveform + Mode Segmented Bar
                AnimatedVisibility(visible = sheetExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Traffic Waveform Container
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.muted)
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "↓ ${formatSpeed(if (state.clashRunning) state.downSpeedBps else 0L)}",
                                        color = palette.text,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "↑ ${formatSpeed(if (state.clashRunning) state.upSpeedBps else 0L)}",
                                        color = palette.subtext,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Text(
                                    text = state.forwardedText,
                                    color = palette.subtext,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            SpeedSparkline(
                                samples = state.speedHistory,
                                running = state.clashRunning,
                                accent = palette.blue,
                                muted = palette.subtext,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                            )
                        }

                        // iOS Segmented Mode Switcher
                        val modeItems = listOf(
                            TunnelState.Mode.Rule to "规则模式",
                            TunnelState.Mode.Global to "全局模式",
                            TunnelState.Mode.Direct to "直连模式",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.segBg)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            modeItems.forEach { (m, label) ->
                                val selected = state.mode == m
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) palette.segThumb else Color.Transparent)
                                        .clickable { callbacks.onPatchMode(m) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) palette.text else palette.subtext,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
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
private fun SpeedSparkline(
    samples: List<Float>,
    running: Boolean,
    accent: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val strokeColor = if (running) accent else muted.copy(alpha = 0.45f)
        val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(10f)
        val w = size.width
        val h = size.height
        val points = samples.mapIndexed { i, v ->
            val x = (i.toFloat() / (samples.size - 1)) * w
            val norm = if (running) (v / maxVal).coerceIn(0f, 1f) else 0.08f
            val y = h - norm * (h - 6.dp.toPx()) - 3.dp.toPx()
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val cx = (points[i - 1].x + points[i].x) * 0.5f
                cubicTo(cx, points[i - 1].y, cx, points[i].y, points[i].x, points[i].y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(strokeColor.copy(alpha = if (running) 0.30f else 0.08f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun ProxyTab(
    state: AppleUiState,
    palette: ApplePalette,
    callbacks: AppleUiCallbacks,
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredProxies = remember(state.currentGroupProxies, searchQuery, state.proxySortByDelay) {
        val base = if (searchQuery.isBlank()) {
            state.currentGroupProxies
        } else {
            val q = searchQuery.trim().lowercase()
            state.currentGroupProxies.filter {
                it.name.lowercase().contains(q) || it.type.lowercase().contains(q)
            }
        }
        if (state.proxySortByDelay) {
            base.sortedBy { if (it.delay <= 0) Int.MAX_VALUE else it.delay }
        } else {
            base
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Large iOS Title + Action Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "代理",
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassSurface(
                    palette = palette,
                    shape = CircleShape,
                    modifier = Modifier.clickable { callbacks.onToggleProxySort() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "排序",
                            tint = if (state.proxySortByDelay) palette.blue else palette.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (state.proxySortByDelay) "延迟" else "默认",
                            color = if (state.proxySortByDelay) palette.blue else palette.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                LiquidGlassSurface(
                    palette = palette,
                    shape = CircleShape,
                    modifier = Modifier.clickable { callbacks.onToggleProxyColumns() }
                ) {
                    Text(
                        text = "${state.proxyColumns}列",
                        color = palette.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.blue, palette.blueEnd)))
                        .clickable(enabled = state.clashRunning && !state.testingDelay) {
                            callbacks.onUrlTestGroup(state.selectedGroupIndex)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (state.testingDelay) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "延迟测试",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (!state.clashRunning) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(palette = palette, shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = palette.blue,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("核心未运行", color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("启动代理后即可在此切换策略组与节点", color = palette.subtext, fontSize = 13.sp)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(palette.blue, palette.blueEnd)))
                                .clickable { callbacks.onToggleStatus() }
                                .padding(horizontal = 20.dp, vertical = 9.dp)
                        ) {
                            Text("立即启动", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            return
        }

        // iOS Pill Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(CircleShape)
                .background(palette.muted)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.subtext,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) {
                    Text("搜索节点名称或协议...", color = palette.subtext, fontSize = 13.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.text, fontSize = 13.sp),
                    cursorBrush = SolidColor(palette.blue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "清除",
                    tint = palette.subtext,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { searchQuery = "" }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Horizontal Proxy Group Capsules
        if (state.proxyGroupNames.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                itemsIndexed(state.proxyGroupNames) { idx, name ->
                    val selected = idx == state.selectedGroupIndex
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.blue)
                                .clickable { callbacks.onSelectGroup(idx) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        LiquidGlassSurface(
                            palette = palette,
                            shape = CircleShape,
                            modifier = Modifier.clickable { callbacks.onSelectGroup(idx) }
                        ) {
                            Text(
                                text = name,
                                color = palette.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Node Cards Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(state.proxyColumns.coerceIn(1, 2)),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filteredProxies, key = { it.name }) { proxy ->
                val selected = proxy.name == state.currentGroupNow
                val (dFg, dBg) = delayColors(proxy.delay, palette)
                LiquidGlassSurface(
                    palette = palette,
                    shape = RoundedCornerShape(18.dp),
                    highlightedBorder = if (selected) palette.blue else null,
                    tintOverlay = if (selected) palette.blueSoft else null,
                    modifier = Modifier.clickable(enabled = state.currentGroupSelectable) {
                        callbacks.onSelectProxy(state.selectedGroupIndex, proxy.name)
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = proxy.title.ifBlank { proxy.name },
                                color = palette.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(palette.blue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = proxy.subtitle.ifBlank { proxy.type },
                                color = palette.subtext,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.muted)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            val dText = delayLabel(proxy.delay)
                            if (dText.isNotEmpty()) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = dText,
                                    color = dFg,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(dBg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilesTab(
    state: AppleUiState,
    palette: ApplePalette,
    callbacks: AppleUiCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "配置",
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassSurface(
                    palette = palette,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(enabled = !state.updatingProfiles) { callbacks.onUpdateAllProfiles() }
                ) {
                    if (state.updatingProfiles) {
                        CircularProgressIndicator(
                            color = palette.blue,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(16.dp)
                                .align(Alignment.Center)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "更新全部",
                            tint = palette.text,
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.Center)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.blue, palette.blueEnd)))
                        .clickable { callbacks.onCreateProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "新增配置",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (state.profiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LiquidGlassSurface(palette = palette, shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Layers, null, tint = palette.blue, modifier = Modifier.size(36.dp))
                        Text("暂无订阅配置", color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("点击右上角 + 导入 URL 或本地配置文件", color = palette.subtext, fontSize = 13.sp)
                    }
                }
            }
            return
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(state.profiles, key = { it.uuid.toString() }) { profile ->
                ProfileWalletCard(
                    profile = profile,
                    palette = palette,
                    callbacks = callbacks
                )
            }
        }
    }
}

@Composable
private fun ProfileWalletCard(
    profile: Profile,
    palette: ApplePalette,
    callbacks: AppleUiCallbacks,
) {
    val active = profile.active
    val used = profile.upload + profile.download
    val total = profile.total
    val ratio = if (total > 1L) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    val typeLabel = when (profile.type) {
        Profile.Type.Url -> "URL 订阅"
        Profile.Type.File -> "本地文件"
        Profile.Type.External -> "外部配置"
    }

    LiquidGlassSurface(
        palette = palette,
        shape = RoundedCornerShape(22.dp),
        highlightedBorder = if (active) palette.blue else null,
        tintOverlay = if (active) palette.blueSoft else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { callbacks.onSelectProfile(profile) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.name,
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "使用中",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.blue)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            val metaLine = buildString {
                append(typeLabel)
                val elapsed = formatElapsed(profile.updatedAt)
                if (elapsed.isNotEmpty()) append(" · 更新于 $elapsed")
                if (profile.pending) append(" · 未保存")
            }
            Text(text = metaLine, color = palette.subtext, fontSize = 12.sp)

            if (total > 1L) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatBytes(used)} / ${formatBytes(total)}",
                            color = palette.text,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        val exp = formatExpireDate(profile.expire)
                        if (exp.isNotEmpty()) {
                            Text(
                                text = "到期 $exp",
                                color = palette.subtext,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(palette.muted)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(ratio)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(palette.blue, palette.blueEnd)))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (profile.type != Profile.Type.File) {
                    ActionPill("更新", palette) { callbacks.onUpdateProfile(profile) }
                }
                ActionPill("编辑", palette) { callbacks.onEditProfile(profile) }
                if (profile.type == Profile.Type.Url && profile.source.isNotBlank()) {
                    ActionPill("二维码", palette) { callbacks.onShareProfileQr(profile) }
                }
                ActionPill("复制", palette) { callbacks.onDuplicateProfile(profile) }
                ActionPill("删除", palette, textColor = palette.red) { callbacks.onDeleteProfile(profile) }
            }
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    palette: ApplePalette,
    textColor: Color = palette.text,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = textColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.muted)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

@Composable
private fun SettingsTab(
    state: AppleUiState,
    palette: ApplePalette,
    callbacks: AppleUiCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "设置",
            color = palette.text,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 10.dp)
        )

        SettingsGroupSection(title = "外观与界面", palette = palette) {
            SettingsToggleRow(
                icon = Icons.Rounded.DarkMode,
                iconBg = Color(0xFF0A84FF),
                title = "暗夜灯光地球",
                subtitle = if (state.isDark) "NASA Black Marble 深色模式" else "NASA Blue Marble 浅色模式",
                checked = state.isDark,
                palette = palette,
                onCheckedChange = callbacks::onToggleDarkMode
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.Tune,
                iconBg = Color(0xFF34C759),
                title = "应用与通知",
                subtitle = "自动重启 · 通知栏流量 · 图标与外观",
                palette = palette,
                onClick = callbacks::onOpenAppSettings
            )
        }

        SettingsGroupSection(title = "核心与网络", palette = palette) {
            SettingsNavRow(
                icon = Icons.Rounded.Dns,
                iconBg = Color(0xFF32ADE6),
                title = "网络与 VPN",
                subtitle = "路由系统流量 · DNS 劫持 · 绕过局域网",
                palette = palette,
                onClick = callbacks::onOpenNetworkSettings
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.Security,
                iconBg = Color(0xFFFF9500),
                title = "分应用代理",
                subtitle = "按应用黑白名单控制流量走向",
                palette = palette,
                onClick = callbacks::onOpenAccessControl
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.Extension,
                iconBg = Color(0xFFAF52DE),
                title = "覆写配置",
                subtitle = "复合端口 · Fake-IP · Hosts · IPv6",
                palette = palette,
                onClick = callbacks::onOpenOverrideSettings
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.AutoAwesome,
                iconBg = Color(0xFF5856D6),
                title = "Meta 特性",
                subtitle = "GeoIP / GeoSite · Sniffer 域名嗅探",
                palette = palette,
                onClick = callbacks::onOpenMetaSettings
            )
            if (state.clashRunning && state.hasProviders) {
                SettingsDivider(palette)
                SettingsNavRow(
                    icon = Icons.Rounded.SwapVerticalCircle,
                    iconBg = Color(0xFF00C7BE),
                    title = "外部资源",
                    subtitle = "更新 Proxy / Rule Providers",
                    palette = palette,
                    onClick = callbacks::onOpenProviders
                )
            }
        }

        SettingsGroupSection(title = "工具与关于", palette = palette) {
            SettingsNavRow(
                icon = Icons.Rounded.Terminal,
                iconBg = Color(0xFF30B0C7),
                title = "日志记录",
                subtitle = "实时捕捉与历史运行日志",
                palette = palette,
                onClick = callbacks::onOpenLogs
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.HelpOutline,
                iconBg = Color(0xFFFF375F),
                title = "帮助与反馈",
                subtitle = "使用说明与开源仓库",
                palette = palette,
                onClick = callbacks::onOpenHelp
            )
            SettingsDivider(palette)
            SettingsNavRow(
                icon = Icons.Rounded.Info,
                iconBg = Color(0xFF8E8E93),
                title = "关于",
                subtitle = "版本信息 · Mihomo 内核 · GPL-3.0",
                palette = palette,
                onClick = callbacks::onOpenAbout
            )
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    palette: ApplePalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            color = palette.subtext,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        LiquidGlassSurface(palette = palette, shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsDivider(palette: ApplePalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 56.dp)
            .height(0.75.dp)
            .background(palette.divider)
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: ApplePalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.subtext, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppleSwitch(checked = checked, palette = palette, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    palette: ApplePalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.subtext, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.subtext,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FloatingGlassDock(
    activeTab: AppleTab,
    palette: ApplePalette,
    onSelectTab: (AppleTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        Triple(AppleTab.Earth, "概览", Icons.Rounded.Public),
        Triple(AppleTab.Proxy, "代理", Icons.Rounded.Tune),
        Triple(AppleTab.Profiles, "配置", Icons.Rounded.Layers),
        Triple(AppleTab.Settings, "设置", Icons.Rounded.Settings),
    )

    LiquidGlassSurface(
        palette = palette,
        shape = RoundedCornerShape(28.dp),
        isDock = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { (tab, label, icon) ->
                val selected = activeTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (selected) palette.blueSoft else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) palette.blue else palette.subtext,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = label,
                        color = if (selected) palette.blue else palette.subtext,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
