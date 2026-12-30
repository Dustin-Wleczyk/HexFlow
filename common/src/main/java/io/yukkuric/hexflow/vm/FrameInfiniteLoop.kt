package io.yukkuric.hexflow.vm

import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.CastingRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel

data class FrameInfiniteLoop(
    val code: TreeList<Iota>,
) : ContinuationFrame {
    override val type = TYPE
    override fun size() = code.size
    override fun breakDownwards(stack: TreeList<Iota>) = true to stack
    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        return CastResult(
            ListIota(code),
            continuation
                .pushFrame(this)
                .pushFrame(FrameEvaluate(code, true)),
            harness.image.copy(
                parenCount = 0,
                parenthesized = TreeList.empty(),
                opsConsumed = harness.image.opsConsumed + 1,
            ),
            listOf(),
            ResolvedPatternType.EVALUATED,
            CastingRegistries.active().sound("thoth"),
        )
    }

    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameInfiniteLoop> = object:ContinuationFrame.Type<FrameInfiniteLoop> {
            private val data:com.mojang.serialization.MapCodec<FrameInfiniteLoop> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("code").forGetter { it.code }
                ).apply(i,::FrameInfiniteLoop)
            }
            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameInfiniteLoop> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
