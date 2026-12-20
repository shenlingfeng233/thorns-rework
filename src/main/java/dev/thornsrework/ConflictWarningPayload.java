package dev.thornsrework;

import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-to-client notice shown as a dismissible in-game warning when minecraft:thorns has other providers. */
public record ConflictWarningPayload(List<String> conflicts, List<String> providers, String active)
        implements CustomPayload {
    public static final Id<ConflictWarningPayload> ID = new Id<>(Identifier.of(ThornsRework.ID, "conflict_warning"));
    public static final PacketCodec<RegistryByteBuf, ConflictWarningPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING.collect(PacketCodecs.toList()), ConflictWarningPayload::conflicts,
            PacketCodecs.STRING.collect(PacketCodecs.toList()), ConflictWarningPayload::providers,
            PacketCodecs.STRING, ConflictWarningPayload::active,
            ConflictWarningPayload::new);

    public ConflictWarningPayload {
        conflicts = List.copyOf(conflicts);
        providers = List.copyOf(providers);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
