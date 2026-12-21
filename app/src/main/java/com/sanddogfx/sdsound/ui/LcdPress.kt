package com.sanddogfx.sdsound.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch

/**
 * Replaces the ripple: a pressed control is tinted with the ink colour for a moment, like a pressed
 * LCD segment, then fades back. Strength comes from [InkPalette.press] (Settings); 0 draws nothing.
 * Only the draw phase is invalidated while animating, so it costs almost no battery.
 */
object LcdPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)

    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1

    private class Node(private val source: InteractionSource) :
        Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
        private val level = Animatable(0f)
        private var presses = 0

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { i ->
                    when (i) {
                        is PressInteraction.Press -> { presses++; launch { level.animateTo(1f, tween(50)) } }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            presses = (presses - 1).coerceAtLeast(0)
                            if (presses == 0) launch { level.animateTo(0f, tween(300)) }
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val p = currentValueOf(LocalInk)
            val a = level.value * p.press
            if (a > 0f) drawRect(p.ink.copy(alpha = a))
        }
    }
}
