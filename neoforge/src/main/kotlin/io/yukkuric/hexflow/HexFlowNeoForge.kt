package io.yukkuric.hexflow
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.registries.RegisterEvent
import at.petrak.hexcasting.api.HexRegistries
@Mod(HexFlow.MOD_ID)
class HexFlowNeoForge(bus:IEventBus) {
 init {
  bus.addListener { event:RegisterEvent ->
   when(event.registryKey) {
    HexRegistries.ACTION -> io.yukkuric.hexflow.actions.HexFlowPatterns.registerActions()
    HexRegistries.CONTINUATION_TYPE -> io.yukkuric.hexflow.vm.HexFlowFrames.registerFrames()
    HexRegistries.SPECIAL_HANDLER -> io.yukkuric.hexflow.actions.special.HexFlowSpecialHandlers.registerSpecial()
   }
  }
  HexFlow.commonInit()
 }
}
