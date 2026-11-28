package io.yukkuric.hexflow.vm

import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame
import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationPayload
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.CastingRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.server.level.ServerLevel
import kotlin.math.abs
import kotlin.math.roundToInt

data class FrameFSM(
    val states: List<TreeList<Iota>>,
) : ContinuationFrame {
    override val type = TYPE
    override fun size() = states.sumOf { it.size }
    override fun breakDownwards(stack: TreeList<Iota>) = true to stack
    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        val stack = harness.image.stack.toMutableList()
        // try to read a non-negative integer n from the top (last) of the stack
        if (stack.isNotEmpty()) {
            val top = stack.last()
            if (top is DoubleIota) {
                val double = top.double
                val rounded = double.roundToInt()
                if (abs(double - rounded) <= DoubleIota.TOLERANCE && rounded >= 0 && rounded < states.size) {
                    // consume stack top + run states[n]
                    val code = states[rounded]
                    stack.removeLastOrNull()
                    return CastResult(
                        ListIota(code),
                        continuation
                            .pushFrame(this)
                            .pushFrame(FrameEvaluate(code, true)),
                        harness.image.copy(
                            stack = TreeList.from(stack),
                            parenCount = 0,
                            parenthesized = TreeList.empty(),
                            opsConsumed = harness.image.opsConsumed + 1,
                        ),
                        listOf(),
                        ResolvedPatternType.EVALUATED,
                        CastingRegistries.active().sound("thoth"),
                    )
                }
            }
        }
        // invalid: end FSM
        return CastResult(
            NullIota(),
            continuation,
            harness.image,
            listOf(),
            ResolvedPatternType.EVALUATED,
            CastingRegistries.active().sound("nothing"),
        )
    }

    companion object {
        @JvmField val TYPE:ContinuationFrame.Type<FrameFSM> = object : ContinuationFrame.Type<FrameFSM>, LegacyContinuationPayload {
            private val data:com.mojang.serialization.MapCodec<FrameFSM> = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec { i ->
                i.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).listOf().fieldOf("states").forGetter { it.states }
                ).apply(i,::FrameFSM)
            }
            override fun upgradeLegacyPayload(data: CompoundTag): CompoundTag {
                val states = ListTag()
                for (state in LegacyContinuationNbt.requireList(data.get("states"), "FSM states")) {
                    states.add(LegacyContinuationNbt.iotas(state))
                }
                return CompoundTag().apply { put("states", states) }
            }

            override fun codec()=data
            override fun streamCodec():net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,FrameFSM> = net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
