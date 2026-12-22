package incursion;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record Progreso(float p, int x, int y, int z) implements CustomPayload {
    public static final Id<Progreso> ID = new Id<>(Identifier.of("incursion", "progreso"));
    public static final PacketCodec<RegistryByteBuf, Progreso> CODEC =
            PacketCodec.tuple(PacketCodecs.FLOAT, Progreso::p,
            PacketCodecs.VAR_INT, Progreso::x, PacketCodecs.VAR_INT, Progreso::y,
            PacketCodecs.VAR_INT, Progreso::z, Progreso::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
