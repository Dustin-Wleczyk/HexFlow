package io.yukkuric.hexflow.actions
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.*
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import net.minecraft.resources.RegistryOps
import net.minecraft.nbt.NbtOps
object OpNestedModify:ConstMediaAction {
 override val argc=3
 override fun execute(args:List<Iota>,env:CastingEnvironment):List<Iota> {
  val path=args.getList(1)
  val ops=RegistryOps.create(NbtOps.INSTANCE,env.world.registryAccess())
  val copied=IotaType.TYPED_CODEC.parse(ops,IotaType.TYPED_CODEC.encodeStart(ops,args[0]).orThrow).orThrow
  fun update(node:Iota,depth:Int):Iota? {
   val indexIota=path[depth]
   if(indexIota !is DoubleIota)throw MishapInvalidIota.ofType(indexIota,depth,"double")
   if(node !is ListIota)return null
   val data=node.list.toMutableList();var index=Math.round(indexIota.double).toInt()
   if(index<0)index+=data.size
   if(index !in data.indices)return null
   data[index]=if(depth==path.size-1)args[2] else update(data[index],depth+1)?:return null
   return ListIota(data)
  }
  return listOf(if(path.isEmpty())copied else update(copied,0)?:args[0])
 }
}
