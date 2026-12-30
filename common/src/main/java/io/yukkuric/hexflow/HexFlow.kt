package io.yukkuric.hexflow

import com.mojang.logging.LogUtils
import java.util.ServiceLoader
import net.minecraft.resources.Identifier

object HexFlow {
    const val MOD_ID = "hexflow"
    @JvmField val LOGGER = LogUtils.getLogger()

    fun getLOGGER(): org.slf4j.Logger = LOGGER
    @JvmStatic fun flowModLoc(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)

    private val optionalIntegration by lazy {
        ServiceLoader.load(OptionalIntegration::class.java, HexFlow::class.java.classLoader)
            .findFirst().orElse(null)
    }

    @JvmStatic fun commonInit() {
        optionalIntegration?.check()
    }

    fun interface OptionalIntegration {
        fun check()
    }
}
