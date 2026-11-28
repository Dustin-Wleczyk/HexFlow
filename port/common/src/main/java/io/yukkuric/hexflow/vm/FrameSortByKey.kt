package io.yukkuric.hexflow.vm

import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getDouble
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.utils.*
import at.petrak.hexcasting.api.casting.CastingRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.DoubleTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel

data class FrameSortByKey(
    val data: TreeList<Iota>,
    val keyFunc: TreeList<Iota>,
    val keyData: TreeList<Double>,
) : ContinuationFrame {
    override val type = TYPE

    override fun evaluate(
        continuation: SpellContinuation, level: ServerLevel, harness: CastingVM
    ): CastResult {
        val image = harness.image
        val stack = image.stack

        // collect first element on stack as key number
        val key: Double
        try {
            key = stack.getDouble(stack.lastIndex, stack.size)
        } catch (e: Mishap) {
            return CastResult(
                NullIota(),
                SpellContinuation.Done,
                image,
                listOf(OperatorSideEffect.DoMishap(e, Mishap.Context(null, null))),
                ResolvedPatternType.ERRORED,
                CastingRegistries.active().sound("mishap"),
            )
        }
        val newKeyData = keyData.appended(key)

        // assign next keyFunc & sorter
        return if (newKeyData.size < data.size) {
            // first eval keyFunc, then next sorter
            CastResult(
                NullIota(),
                continuation
                    .pushFrame(copy(keyData = newKeyData))
                    .pushFrame(FrameEvaluate(keyFunc, true)),
                image.withResetEscape().copy(
                    opsConsumed = image.opsConsumed + 1,
                    stack = TreeList.from(listOf(data[newKeyData.size])),
                ),
                listOf(),
                ResolvedPatternType.EVALUATED,
                CastingRegistries.active().sound("nothing"),
            )
        }
        // or do sorting now
        else {
            val sorted = (0 until data.size)
                .map { Pair(data[it], newKeyData[it]) }.sortedBy { it.second }
                .map { it.first }
            val result = ListIota(sorted)
            CastResult(
                NullIota(),
                continuation,
                image.withResetEscape().copy(
                    stack = TreeList.from(listOf(result)),
                ),
                listOf(),
                ResolvedPatternType.EVALUATED,
                CastingRegistries.active().sound("thoth"),
            )
        }
    }

    override fun breakDownwards(stack: TreeList<Iota>) = true to stack

    override fun size() = data.size + keyFunc.size
    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameSortByKey> = object:ContinuationFrame.Type<FrameSortByKey> {
            private val data:com.mojang.serialization.MapCodec<FrameSortByKey> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("data").forGetter { it.data },
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("keyFunc").forGetter { it.keyFunc },
                    TreeList.codecOf(com.mojang.serialization.Codec.DOUBLE).fieldOf("keyData").forGetter { it.keyData }
                ).apply(i,::FrameSortByKey)
            }
            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameSortByKey> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
