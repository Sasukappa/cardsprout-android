package com.cardsprout.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val ENTRANCE_MILLIS = 220

private val pageMargin = 20.dp
private val barMargin = 4.dp
private val widestContent = 600.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPage(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val barsAndCutout = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val entrance = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(ENTRANCE_MILLIS))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        BarButton(R.drawable.arrow_back, stringResource(R.string.back), onBack)
                    }
                },
                actions = actions,
                windowInsets = barsAndCutout
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                    .add(WindowInsets(left = barMargin, right = barMargin)),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        contentWindowInsets = barsAndCutout
    ) { barPadding ->
        Box(
            Modifier.graphicsLayer {
                alpha = entrance.value
                translationY = (1 - entrance.value) * 12.dp.toPx()
            }
        ) {
            content(contentPadding(barPadding))
        }
    }
}

@Composable
fun ScrollingPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    AppPage(title, onBack, actions) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

@Composable
private fun contentPadding(barPadding: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val centeredMargin = (LocalWindowInfo.current.containerDpSize.width - widestContent) / 2
    return PaddingValues(
        start = maxOf(barPadding.calculateStartPadding(layoutDirection) + pageMargin, centeredMargin),
        top = barPadding.calculateTopPadding() + 8.dp,
        end = maxOf(barPadding.calculateEndPadding(layoutDirection) + pageMargin, centeredMargin),
        bottom = barPadding.calculateBottomPadding() + pageMargin
    )
}
