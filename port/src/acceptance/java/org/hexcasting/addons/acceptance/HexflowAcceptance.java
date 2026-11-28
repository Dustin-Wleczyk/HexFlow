package org.hexcasting.addons.acceptance;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.*;
import at.petrak.hexcasting.api.casting.arithmetic.Arithmetic;
import at.petrak.hexcasting.api.casting.eval.*;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.*;
import at.petrak.hexcasting.api.casting.iota.*;
import at.petrak.hexcasting.api.casting.math.*;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import at.petrak.hexcasting.common.msgs.MsgNewSpellPatternS2C;
import io.yukkuric.hexflow.vm.*;


import io.netty.buffer.Unpooled;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.*;
import java.util.*;

@Mod("hexflow_acceptance")
public final class HexflowAcceptance {
 public HexflowAcceptance(){
  NeoForge.EVENT_BUS.addListener((ServerStartedEvent e)->{e.getServer().overworld().setChunkForced(0,0,true);e.getServer().overworld().getChunk(0,0);});
  NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e)->{if(e.getServer().getTickCount()==10)started(new ServerStartedEvent(e.getServer()));});
 }
 static void check(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 @SuppressWarnings("unchecked") static Registry<ActionRegistryEntry> actions(){return (Registry<ActionRegistryEntry>)BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());}
 static HexPattern pattern(String id){var e=actions().getValue(Identifier.fromNamespaceAndPath("hexflow",id));check(e!=null,"registered "+id);return e.prototype();}
 static CastingImage image(List<Iota> stack){return new CastingImage(TreeList.from(stack),0,TreeList.empty(),false,false,0,Map.of());}
 static CastingVM run(ServerPlayer p, CastingImage image, List<Iota> program, boolean success) {
  var details = new ArrayList<String>();
  var vm = new CastingVM(image, new StaffCastEnv(p, InteractionHand.MAIN_HAND) {
   @Override public void postExecution(CastResult result) {
    super.postExecution(result);
    result.getSideEffects().forEach(effect -> {
     if (effect instanceof at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect.DoMishap mishap) {
      var message = mishap.getMishap().errorMessageWithName(this, mishap.getErrorCtx());
      details.add(message == null ? mishap.getMishap().getClass().getSimpleName() : message.getString());
     }
    });
   }
  });
  var result = vm.queueExecuteAndWrapIotas(program, p.level());
  check(result.getResolutionType().getSuccess() == success,
      "VM resolution " + result.getResolutionType() + ", " + details + ", stack " + vm.getImage().getStack());
  return vm;
 }
 static CastingVM cast(ServerPlayer p,List<Iota> stack,HexPattern pattern,boolean success){return run(p,image(stack),List.of(new PatternIota(pattern)),success);}
 static Iota top(CastingVM vm){return vm.getImage().getStack().getLast();}
 static ListIota list(double... values){return new ListIota(Arrays.stream(values).mapToObj(v->(Iota)new DoubleIota(v)).toList());}
 static void numbers(Iota actual,double... expected){check(actual instanceof ListIota,"list result");var a=((ListIota)actual).getList();check(a.size()==expected.length,"list size "+a);for(int i=0;i<expected.length;i++)check(a.get(i).equals(new DoubleIota(expected[i])),"ordered list element "+i);}
 void cases(ServerPlayer p,ServerLevel level)throws Exception {
  var empty=list();var prefix=new DoubleIota(99);
  var mapped=cast(p,List.of(prefix,empty,list(1,2,3)),pattern("pure_map"),true);
  check(mapped.getImage().getStack().getFirst().equals(prefix),"pure map preserves outer prefix");numbers(top(mapped),1,2,3);
  var add=new ListIota(List.of(new PatternIota(Arithmetic.ADD)));
  numbers(top(cast(p,List.of(prefix,add,list(1,2,3)),pattern("pure_reduce"),true)),6);
  numbers(top(cast(p,List.of(prefix,empty,list(3,1,2)),pattern("sort_by/key"),true)),1,2,3);
  var less=new ListIota(List.of(new PatternIota(Arithmetic.LESS)));
  numbers(top(cast(p,List.of(prefix,less,list(3,1,2)),pattern("sort_by/cmp"),true)),1,2,3);
  var called=cast(p,List.of(prefix,new DoubleIota(2),new DoubleIota(3),add,new DoubleIota(2)),pattern("call_stack"),true);
  check(called.getImage().getStack().size()==2&&called.getImage().getStack().getFirst().equals(prefix)&&top(called).equals(new DoubleIota(5)),"isolated call carries args and restores prefix");
  var base=list(1,2,3);
  var nested=top(cast(p,List.of(base,new DoubleIota(1)),pattern("build_nested"),true));
  check(nested instanceof ListIota && ((ListIota)nested).getList().get(1) instanceof ListIota,"build nested clones original list");
  var modified=top(cast(p,List.of(new ListIota(List.of(list(1,2),new DoubleIota(3))),list(0,1),new DoubleIota(9)),pattern("nested_modify"),true));
  numbers(((ListIota)modified).getList().get(0),1,9);
  var untouched=top(cast(p,List.of(base,list(8),new DoubleIota(9)),pattern("nested_modify"),true));numbers(untouched,1,2,3);
  var vm=run(p,image(List.of()),List.of(new PatternIota(pattern("weak_escape")),new DoubleIota(8)),true);check(top(vm).equals(new DoubleIota(8)),"weak escape through real VM");
  var halt=new ListIota(List.of(new PatternIota(HexActions.HALT.value().prototype())));
  cast(p,List.of(halt),pattern("inf_loop"),true);
  cast(p,List.of(new ListIota(List.of(empty))),pattern("fsm"),true);
  check(top(cast(p,List.of(),HexPattern.fromAngleString("aqawdedqqe",HexDir.EAST,false),true)).equals(new DoubleIota(2)),"noob numeric special handler");
  var ops=RegistryOps.create(NbtOps.INSTANCE,level.registryAccess());
  List<ContinuationFrame> frames=List.of(new FrameRecoverStack(List.of(prefix)),new FrameReduce(TreeList.from(List.of(prefix)),TreeList.empty()),new FrameInfiniteLoop(TreeList.from(List.of(new PatternIota(HexActions.HALT.value().prototype())))),new FrameFSM(List.of(TreeList.empty())),new FrameSortByKey(TreeList.from(List.of(prefix)),TreeList.empty(),TreeList.empty()),new FrameSortByCompare(TreeList.empty(),TreeList.empty(),TreeList.from(List.of(prefix)),TreeList.from(List.of(prefix)),TreeList.empty()));
  var codec=ContinuationFrame.Type.getTYPED_CODEC();var wire=ContinuationFrame.Type.getTYPED_STREAM_CODEC();
  for(var frame:frames){var nbt=codec.encodeStart(ops,frame).getOrThrow();var decoded=codec.parse(ops,nbt).getOrThrow();check(decoded.getClass()==frame.getClass()&&decoded.size()==frame.size(),"frame native codec "+frame.getClass().getSimpleName());var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),level.registryAccess());try{wire.encode(buf,frame);var d=wire.decode(buf);check(d.getClass()==frame.getClass()&&d.size()==frame.size()&&buf.readableBytes()==0,"frame wire codec");}finally{buf.release();}}
 }
 static Vec3Iota vec(double x,double y,double z){return new Vec3Iota(new net.minecraft.world.phys.Vec3(x,y,z));}
 static void vectors(Iota result,net.minecraft.world.phys.Vec3... points){check(result instanceof ListIota,"spatial list result");var values=((ListIota)result).getList();check(values.size()==points.length,"spatial list count "+values.size()+" expected "+points.length);for(int i=0;i<points.length;i++)check(values.get(i).equals(new Vec3Iota(points[i])),"spatial order at "+i+" actual "+values.get(i).display()+" expected "+points[i]);}
 static net.minecraft.world.phys.Vec3 v(double x,double y,double z){return new net.minecraft.world.phys.Vec3(x,y,z);}
 static HexPattern great(ServerLevel level,String id){var key=ResourceKey.create(HexRegistries.ACTION,Identifier.fromNamespaceAndPath("hexflow",id));var pair=at.petrak.hexcasting.server.ScrungledPatternsSave.open(level).lookupReverse(key);check(pair!=null,"real per-world spatial tag");return new HexPattern(pair.getSecond().canonicalStartDir(),pair.getFirst());}
 void spatial(ServerPlayer p,ServerLevel level) {
  var empty=list();var prefix=new DoubleIota(99);
  var line=cast(p,List.of(prefix,empty,vec(0,80,0),vec(3,80,0)),pattern("for_range/line/pure"),true);
  check(line.getImage().getStack().getFirst().equals(prefix),"pure line restores outer execution context");vectors(top(line),v(1,80,0),v(2,80,0),v(3,80,0));
  vectors(top(cast(p,List.of(empty,vec(0,80,0),vec(3,80,0),new DoubleIota(1),new DoubleIota(2)),pattern("for_range/line/pure"),true)),v(0,80,0),v(1.5,80,0));
  vectors(top(cast(p,List.of(empty,vec(.2,80.2,.2),vec(.8,80.8,.8),new DoubleIota(7),new DoubleIota(4)),pattern("for_range/line/pure"),true)),v(.5,80.5,.5));
  vectors(top(cast(p,List.of(empty,vec(1,80,1),vec(1,80,1)),pattern("for_range/line/pure"),true)),v(1,80,1));
  var halt=new ListIota(List.of(new PatternIota(HexActions.HALT.value().prototype())));
  var stopped=cast(p,List.of(prefix,halt,vec(0,80,0),vec(3,80,0)),pattern("for_range/line/pure"),true);
  check(stopped.getImage().getStack().getFirst().equals(prefix),"pure-loop halt restores prefix");vectors(top(stopped),v(1,80,0));
  var contextual=cast(p,List.of(prefix,empty,vec(0,80,0),vec(1,80,0)),pattern("for_range/line"),true);
  var ctx=((ListIota)top(contextual)).getList();check(ctx.size()==2&&ctx.get(0).equals(prefix)&&ctx.get(1).equals(vec(1,80,0)),"nonpure line exposes shared context per iteration");
  vectors(top(cast(p,List.of(empty,vec(0,80,0),vec(1,81,0)),pattern("for_range/cube/pure"),true)),v(.5,80.5,.5),v(1.5,80.5,.5),v(.5,81.5,.5),v(1.5,81.5,.5));
  p.setPos(0,80,0);
  vectors(top(cast(p,List.of(empty,vec(0,80,0),vec(2,80,0),new DoubleIota(1)),pattern("for_range/cube/pure"),true)),v(.5,80.5,.5),v(1.5,80.5,.5),v(2.5,80.5,.5));
  vectors(top(cast(p,List.of(empty,vec(0,80,0),vec(2,80,0),new DoubleIota(2)),pattern("for_range/cube/pure"),true)),v(2.5,80.5,.5),v(1.5,80.5,.5),v(.5,80.5,.5));
  var block=net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState();
  for(var pos:List.of(new net.minecraft.core.BlockPos(4,80,4),new net.minecraft.core.BlockPos(5,80,4),new net.minecraft.core.BlockPos(5,81,4),new net.minecraft.core.BlockPos(6,82,5)))level.setBlockAndUpdate(pos,block);
  var flood=great(level,"for_range/floodfill/pure");p.setPos(4,80,4);
  cast(p,List.of(empty,vec(4,80,4)),flood,false);
  var adv=level.getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("hexcasting","enlightenment"));for(var c:adv.value().criteria().keySet())p.getAdvancements().award(adv,c);
  check(new StaffCastEnv(p,InteractionHand.MAIN_HAND).isEnlightened(),"real spatial advancement progress");
  vectors(top(cast(p,List.of(empty,vec(4,80,4)),flood,true)),v(4.5,80.5,4.5),v(5.5,80.5,4.5),v(5.5,81.5,4.5));
  vectors(top(cast(p,List.of(empty,vec(4,80,4),new DoubleIota(1),new DoubleIota(1)),flood,true)),v(4.5,80.5,4.5));
  vectors(top(cast(p,List.of(empty,vec(4,80,4),new DoubleIota(7)),flood,true)),v(4.5,80.5,4.5),v(5.5,80.5,4.5),v(5.5,81.5,4.5),v(6.5,82.5,5.5));
  cast(p,List.of(empty,vec(128,80,0)),flood,false);
  var copy=HexPattern.fromAngleString("aadaqadqqd",HexDir.EAST,false);
  var copied=cast(p,List.of(prefix,new DoubleIota(1),new DoubleIota(2),new DoubleIota(3)),copy,true);
  check(copied.getImage().getStack().equals(TreeList.from(List.of(prefix,new DoubleIota(1),new DoubleIota(2),new DoubleIota(3),new DoubleIota(1),new DoubleIota(3)))),"copy mask picks n-n from tail and retains original order");
  cast(p,List.of(new DoubleIota(1),new DoubleIota(2)),copy,false);
  var untouched=cast(p,List.of(new DoubleIota(1),new DoubleIota(2),new DoubleIota(3)),HexPattern.fromAngleString("aadaqqww",HexDir.EAST,false),true);check(untouched.getImage().getStack().size()==3,"empty-selection mask retains stack");
  cast(p,List.of(),HexPattern.fromAngleString("aadaq",HexDir.EAST,false),false);
 }
 private void nestedFsm(ServerPlayer caster, ServerLevel world, Path profile) throws Exception {
  var storage = new net.minecraft.core.BlockPos(6, 82, 6);
  var captured = profile.resolve("fsm-captured.txt");
  boolean restoring = Files.exists(captured);
  var prefix = new DoubleIota(99);
  var value = new DoubleIota(2);
  var numberOne = literal("aqawdedqq");
  var numberTwo = literal("aqawdedqqe");
  var stop = new PatternIota(HexActions.HALT.value().prototype());
  var escape = new PatternIota(HexActions.ESCAPE.value().prototype());
  var iris = new PatternIota(HexActions.EVAL$CC.value().prototype());
  var holder = at.petrak.hexcasting.api.HexAPI.instance();
  var hermes = HexActions.EVAL.value().prototype();
  var states = new ListIota(List.of(
      new ListIota(List.of(numberOne, numberOne, new PatternIota(Arithmetic.ADD), numberTwo)),
      new ListIota(List.of(numberTwo, numberTwo)),
      new ListIota(List.of(escape, list(), iris, stop, numberTwo))));
  if (!restoring) {
   var program = new ListIota(List.of(escape, states, new PatternIota(pattern("fsm")), numberOne));
   var run = cast(caster, List.of(prefix, program), pattern("call_stack"), true);
   var result = run.getImage().getStack();
   check(result.size() == 4 && result.getFirst().equals(prefix) && result.get(1).equals(value)
       && result.get(2) instanceof ContinuationIota && result.getLast().equals(new DoubleIota(1)),
       "nontrivial state transition skips state one, halts state two, and restores outer prefix and tail: " + result);
   var saved = (ContinuationIota) result.get(2);
   check(hasFrame(saved, FrameFSM.class) && hasFrame(saved, FrameRecoverStack.class),
       "native Iris actually captured both active original HexFlow frames");
   var focus = new net.minecraft.world.item.ItemStack(at.petrak.hexcasting.common.lib.HexItems.FOCUS.get());
   check(holder.findIotaHolder(focus).writeIota(saved, false), "original native continuation saved in a real focus");
   world.setBlockAndUpdate(storage, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
   ((net.minecraft.world.level.block.entity.ChestBlockEntity) world.getBlockEntity(storage)).setItem(0, focus);
   Files.writeString(captured, "native Iris FSM and recover-stack frame");
  } else {
   var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) world.getBlockEntity(storage);
   var saved = (ContinuationIota) holder.findIotaHolder(chest.getItem(0)).readIota();
   check(hasFrame(saved, FrameFSM.class) && hasFrame(saved, FrameRecoverStack.class),
       "second JVM restored the exact two active frames");
   var resumed = cast(caster, List.of(value, saved), hermes, true);
   check(resumed.getImage().getStack().sameElements(List.of(prefix, value, new DoubleIota(1))),
       "real Hermes executes restored halt and restores the caller prefix plus tail: " + resumed.getImage().getStack());
  }
  var negatives = run(caster, image(List.of()), List.of(literal("dedwaqaeq"), literal("aqawdedqqd")), true);
  check(negatives.getImage().getStack().sameElements(List.of(new DoubleIota(-1), new DoubleIota(0.1))),
      "actual HexFlow number handler accepts negative and fractional drawn signatures");
  Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
  org.slf4j.LoggerFactory.getLogger("HexflowAcceptance").info(restoring ? "HEXFLOW FSM RESTART PASS" : "HEXFLOW FSM CAPTURE PASS");
 }

 private static PatternIota literal(String signature) {
  return new PatternIota(HexPattern.fromAngleString(signature, HexDir.EAST, false));
 }

 private static boolean hasFrame(ContinuationIota value, Class<? extends ContinuationFrame> type) {
  for (var cursor = value.getContinuation(); cursor instanceof SpellContinuation.NotDone remaining; cursor = remaining.getNext()) {
   if (type.isInstance(remaining.getFrame())) return true;
  }
  return false;
 }

 void started(ServerStartedEvent event){var dir=FMLPaths.GAMEDIR.get();try{var level=event.getServer().overworld();var p=new ServerPlayer(event.getServer(),level,new com.mojang.authlib.GameProfile(UUID.fromString("17be385c-f80b-4b71-95db-1485dbba377e"),"SpatialFixture"),ClientInformation.createDefault());p.connection=FakePlayerFactory.getMinecraft(level).connection;p.setPos(0,80,0);
 if(dir.getFileName().toString().contains("nested-fsm")){nestedFsm(p,level,dir);return;}
 if(dir.getFileName().toString().contains("spatial"))spatial(p,level);else cases(p,level);Files.writeString(dir.resolve("acceptance-result.txt"),"PASS "+Files.readString(dir.resolve("expected-token.txt")));org.slf4j.LoggerFactory.getLogger("HexflowAcceptance").info("HEXFLOW ACCEPTANCE PASS");}catch(Throwable t){org.slf4j.LoggerFactory.getLogger("HexflowAcceptance").error("HEXFLOW ACCEPTANCE FAIL",t);try{Files.writeString(dir.resolve("acceptance-result.txt"),"FAIL "+t);}catch(Exception ignored){}}finally{event.getServer().halt(false);}}
}
