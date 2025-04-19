/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.cobblemon.mod.common.client.gui.pokedex.widgets

import com.cobblemon.mod.common.api.pokemon.moves.Learnset
import com.cobblemon.mod.common.api.text.bold
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.pokedex.ScaledButton
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent

class MovesWidget(x: Int, y: Int): InfoTextScrollWidget(pX = x, pY = y) {

    companion object {
        private val arrowLeft = cobblemonResource("textures/gui/pokedex/info_arrow_left.png")
        private val arrowRight = cobblemonResource("textures/gui/pokedex/info_arrow_right.png")
    }

    val leftButton: ScaledButton = ScaledButton(
        pX + 2.5F,
        pY - 8F,
        7,
        10,
        arrowLeft,
        clickAction = { switchMoves(false) }
    )

    val rightButton: ScaledButton = ScaledButton(
        pX + 133F,
        pY - 8F,
        7,
        10,
        arrowRight,
        clickAction = { switchMoves(true) }
    )

    var learnset: Learnset? = null
    var category: MutableComponent = Component.empty()
    var selectedMovesIndex: Int = 0

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = Component.translatable("cobblemon.ui.pokedex.info.moves", this.category).bold(),
            x = pX + 9,
            y = pY - 10,
            shadow = true
        )

        super.renderWidget(context, mouseX, mouseY, delta)
    }

    private fun switchMoves(forwards: Boolean) {
        this.selectedMovesIndex += if (forwards) 1 else -1
        if (this.selectedMovesIndex < 0) this.selectedMovesIndex = 3
        else if (this.selectedMovesIndex > 3) this.selectedMovesIndex = 0
        this.refreshMoves()
    }

    fun refreshMoves() {
        when (selectedMovesIndex) {
            0 -> {
                this.category = Component.translatable("cobblemon.ui.pokedex.info.moves.level_up").bold()
                this.learnset?.let {
                    val text = mutableListOf<String>()
                    it.levelUpMoves.forEach { level, moves ->
                        moves.forEach { move ->
                            text.add("$level - ${move.displayName.string}")
                        }
                    }
                    this.setText(text)
                }
            }
            1 -> {
                this.category = Component.translatable("cobblemon.ui.pokedex.info.moves.egg").bold()
                this.learnset?.let { this.setText(it.eggMoves.map { move -> move.displayName.string }) }
            }
            2 -> {
                this.category = Component.translatable("cobblemon.ui.pokedex.info.moves.tm").bold()
                this.learnset?.let { this.setText(it.tmMoves.map { move -> move.displayName.string }) }
            }
            3 -> {
                this.category = Component.translatable("cobblemon.ui.pokedex.info.moves.tutor").bold()
                this.learnset?.let { this.setText(it.tutorMoves.map { move -> move.displayName.string }) }
            }
        }
    }
}