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
import at.petrak.hexcasting.api.casting.getBool
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.CastingRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel

/**
 * left & right should always be non-empty the same time
 * at least 2 in mergeQueue, or should summary before
 */
data class FrameSortByCompare(
    val compareFunc: TreeList<Iota>,
    val mergedList: TreeList<Iota>,
    val mergingLeft: TreeList<Iota>,
    val mergingRight: TreeList<Iota>,
    val mergeQueue: TreeList<TreeList<Iota>>,
) : ContinuationFrame {
    override val type = TYPE

    override fun evaluate(
        continuation: SpellContinuation, level: ServerLevel, harness: CastingVM
    ): CastResult {
        val image = harness.image
        val stack = image.stack

        var mergedMutable = mergedList
        var leftMutable = mergingLeft
        var rightMutable = mergingRight
        var queueMutable = mergeQueue

        // collect first element on stack as key number
        val addFirst: Boolean
        try {
            addFirst = stack.getBool(stack.lastIndex, stack.size)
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

        // add selected
        var mergeEarlyEnd: Boolean
        if (addFirst) {
            mergedMutable = mergedMutable.appended(leftMutable.head())
            leftMutable = leftMutable.tail()
            mergeEarlyEnd = leftMutable.isEmpty()
        } else {
            mergedMutable = mergedMutable.appended(rightMutable.head())
            rightMutable = rightMutable.tail()
            mergeEarlyEnd = rightMutable.isEmpty()
        }

        // early end: add all & next turn
        if (mergeEarlyEnd) {
            mergedMutable = mergedMutable.appendedAll(leftMutable).appendedAll(rightMutable)
            // leftMutable = TreeList.empty()
            // rightMutable = TreeList.empty()

            // summary now if only 1 in queue
            if (queueMutable.isEmpty()) {
                return CastResult(
                    NullIota(),
                    continuation,
                    image.withResetEscape().copy(
                        stack = TreeList.from(listOf(ListIota(mergedMutable))),
                    ),
                    listOf(),
                    ResolvedPatternType.EVALUATED,
                    CastingRegistries.active().sound("thoth"),
                )
            }

            queueMutable = queueMutable.appended(mergedMutable)
            mergedMutable = TreeList.empty()
            leftMutable = queueMutable[0]
            rightMutable = queueMutable[1]
            queueMutable = queueMutable.slice(2, queueMutable.size)
        }

        // first eval keyFunc, then next sorter
        return CastResult(
            NullIota(),
            continuation.pushFrame(
                copy(
                    mergedList = mergedMutable,
                    mergingLeft = leftMutable,
                    mergingRight = rightMutable,
                    mergeQueue = queueMutable,
                )
            ).pushFrame(FrameEvaluate(compareFunc, true)),
            image.withResetEscape().copy(
                opsConsumed = image.opsConsumed + 1,
                stack = TreeList.from(listOf(leftMutable[0], rightMutable[0])),
            ),
            listOf(),
            ResolvedPatternType.EVALUATED,
            CastingRegistries.active().sound("nothing"),
        )
    }

    override fun breakDownwards(stack: TreeList<Iota>) = true to stack

    override fun size() = compareFunc.size + mergedList.size + mergingLeft.size + mergingRight.size + mergeQueue.size
    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameSortByCompare> = object:ContinuationFrame.Type<FrameSortByCompare> {
            private val data:com.mojang.serialization.MapCodec<FrameSortByCompare> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("compareFunc").forGetter { it.compareFunc },
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("mergedList").forGetter { it.mergedList },
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("mergingLeft").forGetter { it.mergingLeft },
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("mergingRight").forGetter { it.mergingRight },
                    TreeList.codecOf(TreeList.codecOf(IotaType.TYPED_CODEC)).fieldOf("mergeQueue").forGetter { it.mergeQueue }
                ).apply(i,::FrameSortByCompare)
            }
            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameSortByCompare> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
