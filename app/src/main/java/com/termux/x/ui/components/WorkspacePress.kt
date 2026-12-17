package com.termux.x.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal val WorkspacePress = PressHighlight()

internal data class PressHighlight(val tint: Color? = null) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource) = PressNode(interactionSource, tint)

    class PressNode(private val source: InteractionSource, private val tint: Color?) : Modifier.Node(), DrawModifierNode {
        private val intensity = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                var focused = false
                val presses = mutableSetOf<PressInteraction.Press>()
                intensity.snapTo(0f)
                source.interactions.collectLatest { event ->
                    when (event) {
                        is PressInteraction.Press -> presses.add(event)
                        is PressInteraction.Release -> presses.remove(event.press)
                        is PressInteraction.Cancel -> presses.remove(event.press)
                        is FocusInteraction.Focus -> focused = true
                        is FocusInteraction.Unfocus -> focused = false
                    }
                    when {
                        presses.isNotEmpty() -> intensity.snapTo(0.12f)
                        focused -> intensity.snapTo(0.08f)
                        else -> intensity.animateTo(0f, tween(120))
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (intensity.value > 0f) drawRect(tint ?: AppColors.OnSurface, alpha = intensity.value)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PressSurface(
    modifier: Modifier,
    shape: Shape,
    content: @Composable (Modifier, MutableInteractionSource?) -> Unit,
) {
    val indication = LocalIndication.current
    if (indication !is PressHighlight) {
        content(modifier, null)
        return
    }
    val source = remember { MutableInteractionSource() }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        content(modifier.clip(shape).indication(source, indication), source)
    }
}
