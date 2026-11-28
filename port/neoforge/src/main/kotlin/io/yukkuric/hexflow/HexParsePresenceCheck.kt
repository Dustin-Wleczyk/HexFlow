package io.yukkuric.hexflow

import net.neoforged.fml.ModList

class HexParsePresenceCheck : HexFlow.OptionalIntegration {
    override fun check() {
        if (ModList.get().isLoaded("hexparse")) {
            HexFlow.LOGGER.warn("HexFlow HexParse integration is not enabled: a compatible NeoForge API is still required; see PROVENANCE.md")
        }
    }
}
