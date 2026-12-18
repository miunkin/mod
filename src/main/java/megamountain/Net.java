package megamountain;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
   private Net() {
   }

   private static <T extends CustomPacketPayload> Type<T> key(String name) {
      return new Type<>(ResourceLocation.fromNamespaceAndPath("megamountain", name));
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar r = event.registrar("8");
      r.playToClient(Net.MountainSync.TYPE, Net.MountainSync.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Vitals.TYPE, Net.Vitals.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Cue.TYPE, Net.Cue.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.GripSync.TYPE, Net.GripSync.CODEC, (payload, ctx) -> ClientState.apply(payload, ctx.player().getId()));
      r.playToServer(Net.Grip.TYPE, Net.Grip.CODEC, (payload, ctx) -> MountainEvents.grip(ctx.player(), payload));
      r.playToClient(Net.Belay.TYPE, Net.Belay.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.HoldBroke.TYPE, Net.HoldBroke.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Pack.TYPE, Net.Pack.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToServer(Net.Catch.TYPE, Net.Catch.CODEC, (payload, ctx) -> megamountain.Belay.caught(ctx.player(), payload));
      r.playToClient(Net.Slide.TYPE, Net.Slide.CODEC, (payload, ctx) -> ClientState.apply(payload, ctx.player()));
      r.playToServer(Net.SlideReport.TYPE, Net.SlideReport.CODEC, (payload, ctx) -> Falls.report(ctx.player(), payload));
      r.playToClient(Net.Injuries.TYPE, Net.Injuries.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Team.TYPE, Net.Team.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Lifted.TYPE, Net.Lifted.CODEC, (payload, ctx) -> ClientState.apply(payload));
   }

   /** Client to server: what one arm now holds, or null for a hand taken off the wall. */
   public static record Grip(int arm, Anchor anchor) implements CustomPacketPayload {
      public static final Type<Net.Grip> TYPE = Net.key("grip");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Grip> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.arm);
         Anchor.write(buf, p.anchor);
      }, buf -> new Net.Grip(buf.readByte() & 1, Anchor.read(buf)));

      @Override
      public Type<Net.Grip> type() {
         return TYPE;
      }
   }

   /** Server to client: the holds of a climber, for those watching and for the climber when the server lets go. */
   public static record GripSync(int entity, Anchor left, Anchor right) implements CustomPacketPayload {
      public static final Type<Net.GripSync> TYPE = Net.key("grip_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.GripSync> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         Anchor.write(buf, p.left);
         Anchor.write(buf, p.right);
      }, buf -> new Net.GripSync(buf.readVarInt(), Anchor.read(buf), Anchor.read(buf)));

      @Override
      public Type<Net.GripSync> type() {
         return TYPE;
      }
   }

   /** Server to client: the pieces a climber's rope runs through, the top one first; empty when off belay. */
   public static record Belay(int entity, java.util.List<net.minecraft.core.BlockPos> chain) implements CustomPacketPayload {
      public static final Type<Net.Belay> TYPE = Net.key("belay");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Belay> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeCollection(p.chain, (b, pos) -> b.writeBlockPos(pos));
      }, buf -> new Net.Belay(buf.readVarInt(), buf.readList(b -> b.readBlockPos())));

      @Override
      public Type<Net.Belay> type() {
         return TYPE;
      }
   }

   /** Server to client: who a climber is tied to, as an entity id, or -1 for nobody. */
   public static record Team(int entity, int partner) implements CustomPacketPayload {
      public static final Type<Net.Team> TYPE = Net.key("team");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Team> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeVarInt(p.partner);
      }, buf -> new Net.Team(buf.readVarInt(), buf.readVarInt()));

      @Override
      public Type<Net.Team> type() {
         return TYPE;
      }
   }

   /** Server to client: a partner has pulled the climber up, so they let go of the wall. */
   public static record Lifted() implements CustomPacketPayload {
      public static final Type<Net.Lifted> TYPE = Net.key("lifted");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Lifted> CODEC = StreamCodec.unit(new Net.Lifted());

      @Override
      public Type<Net.Lifted> type() {
         return TYPE;
      }
   }

   /** Client to server: the rope came tight at this speed, or (speed 0) is still holding the climber. */
   public static record Catch(float speed) implements CustomPacketPayload {
      public static final Type<Net.Catch> TYPE = Net.key("catch");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Catch> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeFloat(p.speed), buf -> new Net.Catch(buf.readFloat())
      );

      @Override
      public Type<Net.Catch> type() {
         return TYPE;
      }
   }

   /** Server to client: whether a climber has a Hiking Backpack on, so it can be drawn on their back. */
   public static record Pack(int entity, boolean on) implements CustomPacketPayload {
      public static final Type<Net.Pack> TYPE = Net.key("pack");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Pack> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeBoolean(p.on);
      }, buf -> new Net.Pack(buf.readVarInt(), buf.readBoolean()));

      @Override
      public Type<Net.Pack> type() {
         return TYPE;
      }
   }

   /** Server to client: a hold broke off and is gone. */
   public static record HoldBroke(Anchor anchor) implements CustomPacketPayload {
      public static final Type<Net.HoldBroke> TYPE = Net.key("hold_broke");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.HoldBroke> CODEC = StreamCodec.of(
         (buf, p) -> Anchor.write(buf, p.anchor), buf -> new Net.HoldBroke(Anchor.read(buf))
      );

      @Override
      public Type<Net.HoldBroke> type() {
         return TYPE;
      }
   }

   public static record Cue(int kind, float dx, float dz) implements CustomPacketPayload {
      public static final int AVALANCHE_WARNING = 0;
      public static final int AVALANCHE = 1;
      public static final int ROCKFALL = 2;
      public static final int COLLAPSE = 3;
      public static final Type<Net.Cue> TYPE = Net.key("cue");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Cue> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.kind);
         buf.writeFloat(p.dx);
         buf.writeFloat(p.dz);
      }, buf -> new Net.Cue(buf.readByte(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Cue> type() {
         return TYPE;
      }
   }

   public static record MountainSync(boolean on, int weather, float windAngle, int zone, int peakY, int risk, boolean sheltered, int accOk)
      implements CustomPacketPayload {
      public static final Type<Net.MountainSync> TYPE = Net.key("mountain_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.MountainSync> CODEC = StreamCodec.of(
         (buf, p) -> {
            buf.writeBoolean(p.on);
            buf.writeByte(p.weather);
            buf.writeFloat(p.windAngle);
            buf.writeByte(p.zone);
            buf.writeVarInt(p.peakY);
            buf.writeByte(p.risk);
            buf.writeBoolean(p.sheltered);
            buf.writeVarInt(p.accOk);
         },
         buf -> new Net.MountainSync(
               buf.readBoolean(), buf.readByte(), buf.readFloat(), buf.readByte(), buf.readVarInt(), buf.readByte(), buf.readBoolean(), buf.readVarInt()
            )
      );
      public static final Net.MountainSync OFF = new Net.MountainSync(false, 0, 0.0F, 0, 0, 0, false, 0);

      @Override
      public Type<Net.MountainSync> type() {
         return TYPE;
      }
   }

   public static record Vitals(float stamina, boolean exhausted, int resting, float cap, float water, float load, float limit) implements CustomPacketPayload {
      public static final Type<Net.Vitals> TYPE = Net.key("vitals");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Vitals> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeFloat(p.stamina);
         buf.writeBoolean(p.exhausted);
         buf.writeByte(p.resting);
         buf.writeFloat(p.cap);
         buf.writeFloat(p.water);
         buf.writeFloat(p.load);
         buf.writeFloat(p.limit);
      }, buf -> new Net.Vitals(buf.readFloat(), buf.readBoolean(), buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Vitals> type() {
         return TYPE;
      }
   }

   /** Server to client: a climber has gone down and is sliding, starting at this velocity, or has stopped. */
   public static record Slide(int entity, boolean on, float vx, float vz) implements CustomPacketPayload {
      public static final Type<Net.Slide> TYPE = Net.key("slide");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Slide> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeBoolean(p.on);
         buf.writeFloat(p.vx);
         buf.writeFloat(p.vz);
      }, buf -> new Net.Slide(buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Slide> type() {
         return TYPE;
      }
   }

   /** Client to server: how the slide is going, see the states in {@link Falls}; the value is the speed, or what a collision took off it. */
   public static record SlideReport(int state, float value, boolean arrest) implements CustomPacketPayload {
      public static final Type<Net.SlideReport> TYPE = Net.key("slide_report");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.SlideReport> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.state);
         buf.writeFloat(p.value);
         buf.writeBoolean(p.arrest);
      }, buf -> new Net.SlideReport(buf.readByte(), buf.readFloat(), buf.readBoolean()));

      @Override
      public Type<Net.SlideReport> type() {
         return TYPE;
      }
   }

   /** Server to client: seconds each of the local player's injuries still needs to heal. */
   public static record Injuries(int leg, int arm, int head) implements CustomPacketPayload {
      public static final Type<Net.Injuries> TYPE = Net.key("injuries");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Injuries> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.leg);
         buf.writeVarInt(p.arm);
         buf.writeVarInt(p.head);
      }, buf -> new Net.Injuries(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

      @Override
      public Type<Net.Injuries> type() {
         return TYPE;
      }
   }
}
