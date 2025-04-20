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
    var categoryIndex: Int = MoveCategory.LEVEL_UP.ordinal
    private var category: MoveCategory = MoveCategory.LEVEL_UP

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = Component.translatable("cobblemon.ui.pokedex.info.moves", this.category.title).bold(),
            x = pX + 9,
            y = pY - 10,
            shadow = true
        )

        super.renderWidget(context, mouseX, mouseY, delta)
    }

    private fun switchMoves(forwards: Boolean) {
        val newIndex = this.categoryIndex + (if (forwards) 1 else -1)
        this.category = when {
            newIndex < 0 -> MoveCategory.entries.last()
            newIndex >= MoveCategory.entries.size -> MoveCategory.entries.first()
            else -> MoveCategory.entries[newIndex]
        }
        this.refreshMoves()
    }

    fun refreshMoves() {
        this.learnset?.let { this.setText(this.category.getTextFromLearnset(it)) }
    }

    private enum class MoveCategory(
        val title: MutableComponent,
    ) {
        LEVEL_UP(Component.translatable("cobblemon.ui.pokedex.info.moves.level_up")),
        EGG(Component.translatable("cobblemon.ui.pokedex.info.moves.egg")),
        TM(Component.translatable("cobblemon.ui.pokedex.info.moves.tm")),
        TUTOR(Component.translatable("cobblemon.ui.pokedex.info.moves.tutor"));

        fun getTextFromLearnset(learnset: Learnset): List<String> {
            return when(this) {
                LEVEL_UP -> learnset.levelUpMoves.flatMap { (level, moves) ->
                    moves.map { "$level - ${it.displayName.string}" }
                }
                EGG -> learnset.eggMoves.map { it.displayName.string }
                TM -> learnset.tmMoves.map { it.displayName.string }
                TUTOR -> learnset.tutorMoves.map { it.displayName.string }
            }
        }
    }
}