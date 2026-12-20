package dev.thornsrework;

import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ThornsConflict {
    private static final Identifier FILE = Identifier.ofVanilla("enchantment/thorns.json");
    private static volatile Report current = Report.NONE;

    private ThornsConflict() {
    }

    static Report check(ResourceManager resources) {
        String expected = ThornsRework.PACK.toString();
        List<String> providers = resources.getAllResources(FILE).stream().map(Resource::getPackId).toList();
        List<String> conflicts = providers.stream().filter(id -> !id.equals("vanilla") && !id.equals(expected)).toList();
        String winner = resources.getResource(FILE).map(Resource::getPackId).orElse("<missing>");
        boolean conflict = !conflicts.isEmpty() || !winner.equals(expected);
        return new Report(conflict, List.copyOf(conflicts), List.copyOf(providers), winner);
    }

    static void onServerStarted(MinecraftServer server) {
        current = check(server.getResourceManager());
        if (current.conflict()) {
            ThornsRework.LOGGER.warn("{}", current.message());
        }
    }

    static void onServerStopped() {
        current = Report.NONE;
    }

    static void onDataPackReload(MinecraftServer server, ResourceManager resources) {
        server.execute(() -> {
            Report next = check(resources);
            Report previous = current;
            current = next;
            if (next.conflict()) {
                ThornsRework.LOGGER.warn("{}", next.message());
                if (!next.equals(previous)) {
                    for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                        notifyPlayer(player, next);
                    }
                }
            } else if (previous.conflict()) {
                ThornsRework.LOGGER.info("Thorns Rework conflict resolved for minecraft:thorns. Active provider: {}",
                        next.active());
            }
        });
    }

    static void onPlayerJoin(ServerPlayerEntity player) {
        Report report = current;
        if (report.conflict()) {
            notifyPlayer(player, report);
        }
    }

    private static void notifyPlayer(ServerPlayerEntity player, Report report) {
        if (ServerPlayNetworking.canSend(player, ConflictWarningPayload.ID)) {
            ServerPlayNetworking.send(player, new ConflictWarningPayload(report.conflicts(), report.providers(),
                    report.active()));
        } else {
            player.sendMessage(Text.literal(report.chatMessage()), false);
        }
    }

    record Report(boolean conflict, List<String> conflicts, List<String> providers, String active) {
        static final Report NONE = new Report(false, List.of(), List.of(), "");

        String message() {
            return "Thorns Rework conflict for minecraft:thorns. Conflicting packs/mods: " + conflicts
                    + ". Providers: " + providers + ". Active provider: " + active
                    + ". The game will continue with an in-game warning; Thorns behavior may be overridden. "
                    + "Remove the conflicting data pack or mod and keep " + ThornsRework.PACK
                    + " enabled to restore full behavior.";
        }

        String chatMessage() {
            return "[Thorns Rework] 模组/数据包冲突：检测到其他来源也提供 minecraft:thorns。冲突来源：" + conflicts
                    + "，当前生效：" + active + "。游戏可以继续，但荆棘效果可能不符合 Thorns Rework 规则。"
                    + " en-us: Thorns Rework conflict for minecraft:thorns. Conflicting packs/mods: " + conflicts
                    + ", active provider: " + active + ". You can keep playing, but Thorns behavior may differ. "
                    + "Remove the conflicting mod or pack to restore full behavior.";
        }
    }
}
