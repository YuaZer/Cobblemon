package com.cobblemon.mod.common.api.riding.behaviour.types.liquid

import com.cobblemon.mod.common.api.riding.RidingStyle
import com.cobblemon.mod.common.api.riding.stats.RidingStat
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.*
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.phys.Vec3

class SubmarineBehaviour : BoatLikeBehaviour<SubmarineSettings, SubmarineState>() {
    companion object {
        val KEY = cobblemonResource("liquid/submarine")
    }

    override val key = KEY

    override fun velocity(
        settings: SubmarineSettings,
        state: SubmarineState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
        var velocity = super.velocity(settings, state, vehicle, driver, input)
        velocity = applyAscendDescend(velocity, vehicle, driver, state)
        state.rideVelocity.set(velocity)
        return velocity
    }

    override fun applyJump(velocity: Vec3, vehicle: PokemonEntity, driver: Player, state: SubmarineState): Vec3 {
        // Disable normal jumping when underwater - use ascend/descend instead
        return if (vehicle.isUnderWater) {
            velocity
        } else {
            super.applyJump(velocity, vehicle, driver, state)
        }
    }

    override fun applyGravity(velocity: Vec3, vehicle: PokemonEntity, settings: SubmarineSettings, state: SubmarineState): Vec3 {
        return if (vehicle.isUnderWater) {
            Vec3(velocity.x, velocity.y, velocity.z)
        } else {
            super.applyGravity(velocity, vehicle, settings, state)
        }
    }

    private fun applyAscendDescend(velocity: Vec3, vehicle: PokemonEntity, driver: Player, state: SubmarineState): Vec3 {
        val verticalSpeed = vehicle.getRideStat(RidingStat.SPEED, RidingStyle.LIQUID, 0.1, 0.5)
        var yVelocity = velocity.y

        // Ascend with jump key (only when underwater)
        if (driver.jumping && hasStamina(state) && vehicle.isUnderWater) {
            yVelocity = verticalSpeed
            consumeStamina(vehicle, state, 0.005f)
        }
        // Descend with shift key (works both underwater and on surface)
        else if (driver.isShiftKeyDown && hasStamina(state)) {
            yVelocity = -verticalSpeed
            consumeStamina(vehicle, state, 0.005f)
        }
        // When underwater and no input, maintain neutral buoyancy (no vertical movement)
        else if (vehicle.isUnderWater) {
            yVelocity = 0.0
        }

        return Vec3(velocity.x, yVelocity, velocity.z)
    }

    override fun canStandOnFluid(settings: SubmarineSettings, state: SubmarineState, vehicle: PokemonEntity, fluidState: FluidState): Boolean {
        return false
    }

    override fun createDefaultState(settings: SubmarineSettings) = SubmarineState()
}

class SubmarineSettings : BoatSettings() {
    @Transient
    override val key: ResourceLocation = SubmarineBehaviour.KEY
}

typealias SubmarineState = BoatState
