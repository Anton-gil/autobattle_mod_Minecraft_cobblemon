package com.afkbattlegrinder;

import com.afkbattlegrinder.config.ModConfig;
import com.afkbattlegrinder.state.GrinderStateMachine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side mod initializer.
 * Registers the toggle keybind and hooks into the client tick to drive
 * the state machine.
 */
public class AfkBattleGrinderClient implements ClientModInitializer {

    /** The keybind to toggle the grinder on/off. Default: U key. Customizable in Controls menu. */
    private static KeyBinding toggleKey;

    /** The core state machine instance. */
    public static final GrinderStateMachine stateMachine = new GrinderStateMachine();

    @Override
    public void onInitializeClient() {
        AfkBattleGrinder.LOGGER.info("[Autobattle Mod] Client initializer loading...");

        // Load config from disk
        ModConfig.load();

        // Register in-game commands (/afkgrinder ...)
        GrinderCommand.register();

        // Register keybind — default U key, under "AFK Battle Grinder" category
        // U (GLFW_KEY_U = 85) avoids conflict with Cobblemon (R), Smartphone (K), etc.
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.afk_battle_grinder.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_U,
                "category.afk_battle_grinder"
        ));

        // Register tick handler — drives the state machine every client tick
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Check for toggle key press
            while (toggleKey.wasPressed()) {
                stateMachine.toggle();

                // Notify the player in chat
                if (stateMachine.isActive()) {
                    client.player.sendMessage(
                            Text.literal("[Autobattle] ")
                                    .formatted(Formatting.GOLD)
                                    .append(Text.literal("ENABLED")
                                            .formatted(Formatting.GREEN, Formatting.BOLD))
                                    .append(Text.literal(" — targeting: " + ModConfig.get().targetName)
                                            .formatted(Formatting.GRAY)),
                            false
                    );
                } else {
                    client.player.sendMessage(
                            Text.literal("[Autobattle] ")
                                    .formatted(Formatting.GOLD)
                                    .append(Text.literal("DISABLED")
                                            .formatted(Formatting.RED, Formatting.BOLD)),
                            false
                    );
                }
            }

            // Tick the state machine (only does work when active)
            if (client.player != null) {
                stateMachine.tick(client);
            }
        });

        AfkBattleGrinder.LOGGER.info("[Autobattle Mod] Client initializer complete. Press [U] to toggle.");
    }
}
