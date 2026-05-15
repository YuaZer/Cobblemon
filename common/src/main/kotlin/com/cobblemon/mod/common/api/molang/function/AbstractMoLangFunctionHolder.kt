/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.molang.function

import com.bedrockk.molang.runtime.MoParams
import com.cobblemon.mod.common.Cobblemon
import net.minecraft.resources.ResourceLocation

typealias MoFn = (MoParams) -> Any
typealias FunctionProvider<T> = (T) -> Map<ResourceLocation, MoFn>

/**
 * Abstract MoLang function holder
 * Effectively allows to attach molang functions to almost anything by extending it
 * Handles potential third-party MoLang function collision
 * Functions are identified by a [ResourceLocation] where namespace = source mod, path = function name.
 * e.g. "cobblemon:some_function"
 *
 * @sample BattleActorMoLangFunctions
 * @author Gito, Amo Aster
 */
abstract class AbstractMoLangFunctionHolder<T> {

    private val custom: MutableList<FunctionProvider<T>> = mutableListOf()

    protected abstract fun T.moLangFunctions(): MutableMap<ResourceLocation, MoFn>
    protected open fun onCollision(id: ResourceLocation, existingNamespace: String, newNamespace: String) {}

    fun attach(value: T): Map<String, MoFn> {
        val functions = value.moLangFunctions()
        val ownerByName = functions.keys.associateWith { it.namespace }.toMutableMap()

        custom.forEach { provider ->
            val incoming = provider(value)
            for ((id, fn) in incoming) {
                val existingNamespace = ownerByName[id]
                if (existingNamespace == null) {
                    functions[id] = fn
                    ownerByName[id] = id.namespace
                    continue
                }

                onCollision(id, existingNamespace, id.namespace)
                Cobblemon.LOGGER.error("MoLang function collision: '$id' from '${id.namespace}' conflicts with '$existingNamespace'")
            }
        }

        return functions.mapKeys { it.key.toString() }
    }

    fun add(provider: FunctionProvider<T>) {
        custom += provider
    }

    fun add(id: ResourceLocation, function: MoFn) {
        add { mapOf(id to function) }
    }
}