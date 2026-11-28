package io.yukkuric.hexflow.vm

import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame
import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationPayload
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.CastingRegistries
import net.minecraft.nbt.CompoundTag

import net.minecraft.server.level.ServerLevel

data class FrameRecoverStack(val myStack: List<Iota>) : ContinuationFrame {
    override val type = TYPE
    override fun size() = myStack.size

    fun recoverAnyway(stack: List<Iota>): MutableList<Iota> {
        val newStack = myStack.toMutableList()
        newStack.addAll(stack)
        return newStack
    }

    override fun breakDownwards(stack: TreeList<Iota>): Pair<Boolean, TreeList<Iota>> {
        return false to TreeList.from(recoverAnyway(stack))
    }

    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        return CastResult(
            NullIota(),
            continuation,
            // reset escapes so they don't carry over to other iterations or out of thoth
            harness.image.copy(stack = TreeList.from(recoverAnyway(harness.image.stack))),
            listOf(),
            ResolvedPatternType.EVALUATED,
            CastingRegistries.active().sound("nothing"),
        )
    }

    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameRecoverStack> = object : ContinuationFrame.Type<FrameRecoverStack>, LegacyContinuationPayload {
            private val data:com.mojang.serialization.MapCodec<FrameRecoverStack> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    IotaType.TYPED_CODEC.listOf().fieldOf("stack").forGetter { it.myStack }
                ).apply(i,::FrameRecoverStack)
            }
            override fun upgradeLegacyPayload(data: CompoundTag): CompoundTag =
                CompoundTag().apply { put("stack", LegacyContinuationNbt.iotas(data.get("stack"))) }

            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameRecoverStack> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
