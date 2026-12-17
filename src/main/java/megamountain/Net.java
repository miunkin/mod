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
      PayloadRegistrar r = event.registrar("3");
      r.playToClient(Net.MountainSync.TYPE, Net.MountainSync.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Vitals.TYPE, Net.Vitals.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Cue.TYPE, Net.Cue.CODEC, (payload, ctx) -> ClientState.apply(payload));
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

   public static record Vitals(float stamina, boolean exhausted, int resting, float cap, float water) implements CustomPacketPayload {
      public static final Type<Net.Vitals> TYPE = Net.key("vitals");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Vitals> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeFloat(p.stamina);
         buf.writeBoolean(p.exhausted);
         buf.writeByte(p.resting);
         buf.writeFloat(p.cap);
         buf.writeFloat(p.water);
      }, buf -> new Net.Vitals(buf.readFloat(), buf.readBoolean(), buf.readByte(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Vitals> type() {
         return TYPE;
      }
   }
}
