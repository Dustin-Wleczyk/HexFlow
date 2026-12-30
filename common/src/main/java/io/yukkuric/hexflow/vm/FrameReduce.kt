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

data class FrameReduce(
    val data: TreeList<Iota>,
    val code: TreeList<Iota>,
) : ContinuationFrame {
    override val type = TYPE
    override fun size() = data.size + code.size

    override fun breakDownwards(stack: TreeList<Iota>): Pair<Boolean, TreeList<Iota>> {
        // dump sub-stack as a list
        return true to TreeList.from(listOf(ListIota(stack)))
    }

    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        var stack = harness.image.stack.toMutableList()

        // If we still have data to process...
        val (newImage, newCont) = if (data.isNotEmpty()) {
            val cont2 = continuation
                .pushFrame(FrameReduce(data.tail(), code))
                .pushFrame(FrameEvaluate(code, true))
            stack.add(data.head()) // add next reducer
            Pair(harness.image.withUsedOp(), cont2)
        } else {
            // pack whole stack finally
            stack = mutableListOf(ListIota(stack))
            Pair(harness.image, continuation)
        }
        return CastResult(
            ListIota(code),
            newCont,
            newImage.withResetEscape().copy(stack = TreeList.from(stack)),
            listOf(),
            ResolvedPatternType.EVALUATED,
            CastingRegistries.active().sound("thoth"),
        )
    }

    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameReduce> = object:ContinuationFrame.Type<FrameReduce> {
            private val data:com.mojang.serialization.MapCodec<FrameReduce> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("data").forGetter { it.data },
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("code").forGetter { it.code }
                ).apply(i,::FrameReduce)
            }
            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameReduce> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
