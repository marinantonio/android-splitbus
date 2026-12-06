/*
 * MIT License
 *
 * Copyright (c) 2013 - 2026 Antonio Marin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.am.stbus.presentation.screens.more.news.attachment

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize

/**
 * Pinch-zoom i pomicanje za PDF/sliku.
 *
 * Kod 1x jednim prstom ne radimo nista, pa LazyColumn normalno skrola (s flingom).
 * Kad je zumirano (ili su dva prsta), gestu preuzimamo mi; okomito pomicanje preko ruba
 * prosljedujemo listi kroz onVerticalOverflow, da se moze listati i zumirani PDF.
 */
@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var size by mutableStateOf(IntSize.Zero)
        internal set

    val isZoomed: Boolean get() = scale > 1.01f

    // Vraca okomiti dio pomaka koji nije stao (za skrolanje liste)
    fun transform(zoom: Float, pan: Offset): Float {
        scale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
        if (!isZoomed) {
            scale = MIN_SCALE
            offset = Offset.Zero
            return pan.y
        }
        val maxX = size.width * (scale - 1f) / 2f
        val maxY = size.height * (scale - 1f) / 2f
        val desiredY = offset.y + pan.y
        val newY = desiredY.coerceIn(-maxY, maxY)
        offset = Offset((offset.x + pan.x).coerceIn(-maxX, maxX), newY)
        return desiredY - newY
    }

    fun toggle(tap: Offset) {
        if (isZoomed) {
            scale = MIN_SCALE
            offset = Offset.Zero
        } else {
            scale = DOUBLE_TAP_SCALE
            // Zumiraj prema mjestu dodira
            val centre = Offset(size.width / 2f, size.height / 2f)
            val target = (centre - tap) * (scale - 1f)
            val maxX = size.width * (scale - 1f) / 2f
            val maxY = size.height * (scale - 1f) / 2f
            offset = Offset(target.x.coerceIn(-maxX, maxX), target.y.coerceIn(-maxY, maxY))
        }
    }

    companion object {
        private const val MIN_SCALE = 1f
        private const val MAX_SCALE = 4f
        private const val DOUBLE_TAP_SCALE = 2.5f
    }
}

@Composable
fun rememberZoomState() = remember { ZoomState() }

// Na kontejner (registrira geste i velicinu)
fun Modifier.zoomGestures(
    state: ZoomState,
    onVerticalOverflow: (Float) -> Unit = {}
): Modifier = this
    .onSizeChanged { state.size = it }
    .pointerInput(state) {
        detectTapGestures(onDoubleTap = { state.toggle(it) })
    }
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                // Initial pass: dobijemo dogadaj prije LazyColumna
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                if (pressed > 1 || state.isZoomed) {
                    val overflow = state.transform(event.calculateZoom(), event.calculatePan())
                    if (overflow != 0f) onVerticalOverflow(overflow / state.scale)
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

// Na sadrzaj koji se zumira
fun Modifier.zoomContent(state: ZoomState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.offset.x
    translationY = state.offset.y
}
