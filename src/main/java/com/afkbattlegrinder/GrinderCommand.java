package com.afkbattlegrinder;

import com.afkbattlegrinder.config.ModConfig;
import com.afkbattlegrinder.state.GrinderState;
import com.afkbattlegrinder.state.GrinderStateMachine;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Registers the /afkgrinder command tree for in-game configuration.
 *
 * Commands:
 *   /autobattle status               — show current config + state
 *   /autobattle toggle               — toggle on/off (same as U key)
 *   /autobattle target <name>        — set target clone name
 *   /autobattle moves <s1> [s2...]   — set allowed move slots (0-indexed)
 *   /autobattle heal battles <n>     — battles before heal
 *   /autobattle heal cooldown <sec>  — cooldown in seconds (converted to ms)
 *   /autobattle save                 — write config to disk
 *   /autobattle reload               — reload config from disk
 */
public class GrinderCommand {

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(
                ClientCommandManager.literal("autobattle")
                    // ── /autobattle status ───────────────────────────────
                    .then(ClientCommandManager.literal("status")
                        .executes(ctx -> {
                            sendStatus(ctx.getSource());
                            return 1;
                        })
                    )
                    // ── /afkgrinder toggle ───────────────────────────────
                    .then(ClientCommandManager.literal("toggle")
                        .executes(ctx -> {
                            GrinderStateMachine sm = AfkBattleGrinderClient.stateMachine;
                            sm.toggle();
                            if (sm.isActive()) {
                                ctx.getSource().sendFeedback(
                                    Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                        .append(Text.literal("ENABLED").formatted(Formatting.GREEN, Formatting.BOLD))
                                        .append(Text.literal(" — target: " + ModConfig.get().targetName).formatted(Formatting.GRAY))
                                );
                            } else {
                                ctx.getSource().sendFeedback(
                                    Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                        .append(Text.literal("DISABLED").formatted(Formatting.RED, Formatting.BOLD))
                                );
                            }
                            return 1;
                        })
                    )
                    // ── /afkgrinder target <name> ────────────────────────
                    .then(ClientCommandManager.literal("target")
                        .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                String name = StringArgumentType.getString(ctx, "name");
                                ModConfig.get().targetName = name;
                                ctx.getSource().sendFeedback(
                                    Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                        .append(Text.literal("Target set to: ").formatted(Formatting.WHITE))
                                        .append(Text.literal("\"" + name + "\"").formatted(Formatting.AQUA))
                                );
                                ModConfig.save();
                                return 1;
                            })
                        )
                    )
                    // ── /afkgrinder moves <slot...> ─────────────────────
                    // Usage: /afkgrinder moves 0 1   (up to 4 slots)
                    .then(ClientCommandManager.literal("moves")
                        .then(ClientCommandManager.argument("slot1", IntegerArgumentType.integer(0, 3))
                            .executes(ctx -> {
                                setMoveSlots(ctx.getSource(), List.of(IntegerArgumentType.getInteger(ctx, "slot1")));
                                return 1;
                            })
                            .then(ClientCommandManager.argument("slot2", IntegerArgumentType.integer(0, 3))
                                .executes(ctx -> {
                                    setMoveSlots(ctx.getSource(), List.of(
                                        IntegerArgumentType.getInteger(ctx, "slot1"),
                                        IntegerArgumentType.getInteger(ctx, "slot2")
                                    ));
                                    return 1;
                                })
                                .then(ClientCommandManager.argument("slot3", IntegerArgumentType.integer(0, 3))
                                    .executes(ctx -> {
                                        setMoveSlots(ctx.getSource(), List.of(
                                            IntegerArgumentType.getInteger(ctx, "slot1"),
                                            IntegerArgumentType.getInteger(ctx, "slot2"),
                                            IntegerArgumentType.getInteger(ctx, "slot3")
                                        ));
                                        return 1;
                                    })
                                    .then(ClientCommandManager.argument("slot4", IntegerArgumentType.integer(0, 3))
                                        .executes(ctx -> {
                                            setMoveSlots(ctx.getSource(), List.of(
                                                IntegerArgumentType.getInteger(ctx, "slot1"),
                                                IntegerArgumentType.getInteger(ctx, "slot2"),
                                                IntegerArgumentType.getInteger(ctx, "slot3"),
                                                IntegerArgumentType.getInteger(ctx, "slot4")
                                            ));
                                            return 1;
                                        })
                                    )
                                )
                            )
                        )
                    )
                    // ── /afkgrinder heal ─────────────────────────────────
                    .then(ClientCommandManager.literal("heal")
                        .then(ClientCommandManager.literal("battles")
                            .then(ClientCommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                                .executes(ctx -> {
                                    int count = IntegerArgumentType.getInteger(ctx, "count");
                                    ModConfig.get().battlesBeforeHeal = count;
                                    ModConfig.save();
                                    ctx.getSource().sendFeedback(
                                        Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                            .append(Text.literal("Heal every ").formatted(Formatting.WHITE))
                                            .append(Text.literal(count + " battles").formatted(Formatting.AQUA))
                                    );
                                    return 1;
                                })
                            )
                        )
                        .then(ClientCommandManager.literal("cooldown")
                            .then(ClientCommandManager.argument("seconds", LongArgumentType.longArg(5, 3600))
                                .executes(ctx -> {
                                    long sec = LongArgumentType.getLong(ctx, "seconds");
                                    ModConfig.get().healCooldownMs = sec * 1000L;
                                    ModConfig.save();
                                    ctx.getSource().sendFeedback(
                                        Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                            .append(Text.literal("Heal cooldown set to ").formatted(Formatting.WHITE))
                                            .append(Text.literal(sec + " seconds").formatted(Formatting.AQUA))
                                    );
                                    return 1;
                                })
                            )
                        )
                    )
                    // ── /afkgrinder save ─────────────────────────────────
                    .then(ClientCommandManager.literal("save")
                        .executes(ctx -> {
                            ModConfig.save();
                            ctx.getSource().sendFeedback(
                                Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                    .append(Text.literal("Config saved to disk.").formatted(Formatting.GREEN))
                            );
                            return 1;
                        })
                    )
                    // ── /afkgrinder reload ───────────────────────────────
                    .then(ClientCommandManager.literal("reload")
                        .executes(ctx -> {
                            ModConfig.load();
                            ctx.getSource().sendFeedback(
                                Text.literal("[Autobattle] ").formatted(Formatting.GOLD)
                                    .append(Text.literal("Config reloaded from disk.").formatted(Formatting.GREEN))
                            );
                            sendStatus(ctx.getSource());
                            return 1;
                        })
                    )
                    // ── /afkgrinder (no args) → show status ─────────────
                    .executes(ctx -> {
                        sendStatus(ctx.getSource());
                        return 1;
                    })
            );
        });
    }

    private static void setMoveSlots(FabricClientCommandSource source, List<Integer> slots) {
        List<Integer> sorted = slots.stream().sorted().distinct().collect(Collectors.toList());
        ModConfig.get().allowedMoveSlots = new ArrayList<>(sorted);
        ModConfig.save();
        String display = sorted.stream().map(s -> "Slot " + (s + 1)).collect(Collectors.joining(", "));
        source.sendFeedback(
            Text.literal("[AFK Grinder] ").formatted(Formatting.GOLD)
                .append(Text.literal("Allowed moves set to: ").formatted(Formatting.WHITE))
                .append(Text.literal(display).formatted(Formatting.AQUA))
        );
    }

    private static void sendStatus(FabricClientCommandSource source) {
        GrinderStateMachine sm = AfkBattleGrinderClient.stateMachine;
        ModConfig cfg = ModConfig.get();
        GrinderState state = sm.getState();

        String statusColor = sm.isActive() ? "§a" : "§c";
        String statusText = sm.isActive() ? "ACTIVE" : "INACTIVE";

        source.sendFeedback(Text.literal(
            "§6§l[Autobattle] §r§7Status\n" +
            "  §7State: " + statusColor + state.name() + "\n" +
            "  §7Battles done: §f" + sm.getTotalBattles() + "\n" +
            "§6─── Config ───\n" +
            "  §7Target clone: §f\"" + cfg.targetName + "\"\n" +
            "  §7Allowed moves: §f" + formatSlots(cfg.allowedMoveSlots) + "\n" +
            "  §7Battles before heal: §f" + cfg.battlesBeforeHeal + "\n" +
            "  §7Heal cooldown: §f" + (cfg.healCooldownMs / 1000) + "s\n" +
            "§6─── Commands ───\n" +
            "  §7/autobattle target §f<name>\n" +
            "  §7/autobattle moves §f<s1> [s2] [s3] [s4]\n" +
            "  §7/autobattle heal battles §f<n>   §7| heal cooldown §f<sec>\n" +
            "  §7/autobattle toggle §7| save §7| reload"
        ));
    }

    private static String formatSlots(List<Integer> slots) {
        if (slots == null || slots.isEmpty()) return "Any";
        return slots.stream().map(s -> "Slot " + (s + 1)).collect(Collectors.joining(", "));
    }
}
