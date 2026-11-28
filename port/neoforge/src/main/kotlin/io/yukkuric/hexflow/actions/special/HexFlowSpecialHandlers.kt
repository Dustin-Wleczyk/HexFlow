package io.yukkuric.hexflow.actions.special

import at.petrak.hexcasting.api.casting.castables.SpecialHandler
import io.yukkuric.hexflow.HexFlow.flowModLoc
import net.minecraft.core.Registry
import net.minecraft.resources.Identifier

class HexFlowSpecialHandlers {
    companion object {
        private val CACHED: MutableMap<Identifier, SpecialHandler.Factory<*>> = HashMap()

        init {
            wrap("noob_num", NoobNumFactory)
            wrap("copy_mask", FishermanCopyMaskFactory)
        }

        @JvmStatic
        fun registerSpecial() {
            val reg = at.petrak.hexcasting.common.lib.hex.HexSpecialHandlers.REGISTRY
            for ((key, value) in CACHED) Registry.register(reg, key, value)
        }

        private fun <U : SpecialHandler, T : SpecialHandler.Factory<U>> wrap(
            name: String,
            factory: T
        ) {
            val key = flowModLoc(name)
            CACHED[key] = factory
        }
    }
}
