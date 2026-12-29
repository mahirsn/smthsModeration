package com.smthsmoderation;

import com.mojang.blaze3d.platform.InputConstants;
import com.smthsmoderation.chat.ChatBacklog;
import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.gui.ModerationScreen;
import com.smthsmoderation.gui.QuickWheel;
import com.smthsmoderation.gui.PlayerSelectorScreen;
import com.smthsmoderation.voice.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Sole entrypoint. Registered only as "client" in fabric.mod.json — this mod
 * has no server-side behavior, so there is no "main" entrypoint doing
 * nothing (a prior version shipped one anyway).
 */
public class SmthsmoderationModClient implements ClientModInitializer {

    private static final String KEY_TRANSLATION = "key.smthsmoderation.open";

    @Override
    public void onInitializeClient() {
        ActionsManager.load();
        registerKeybind();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("smthsmoderation","quickwheel"), QuickWheel::draw);
        registerShiftClickHandler();
        registerCommands();
        registerChatListeners();
        com.smthsmoderation.api.LocalTools.INSTANCE.register();
        ClientTickEvents.END_CLIENT_TICK.register(VoiceMonitor::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            QuickWheel.cancel();
            PlayerFocus.clear();
            com.smthsmoderation.action.Undo.SESSION.clear();
            PlayerFocus.connected(false);
            VoiceMonitor.clear();
            ChatBacklog.clear();
            com.smthsmoderation.api.LocalTools.INSTANCE.disconnect();
            var tools=com.smthsmoderation.api.ToolRegistry.tools();
            if(tools!=null) tools.disconnect();
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("smthsmoderation", "focus"), PlayerFocus::draw);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("smthsmoderation", "speakers"), VoiceHud::render);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("smthsmoderation", "alerts"), AlertToasts::render);
    }

    private void registerKeybind() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("smthsmoderation", "general"));
        KeyMapping openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping(KEY_TRANSLATION, InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));

        AlertToasts.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.smthsmoderation.alert", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));
        QuickWheel.key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.smthsmoderation.wheel",InputConstants.Type.KEYBOARD,InputConstants.KEY_LALT,category));
        PlayerFocus.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.smthsmoderation.focus", InputConstants.Type.KEYBOARD, InputConstants.KEY_Y, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            QuickWheel.tick(client);
            PlayerFocus.tick(client);
            while (PlayerFocus.key.consumeClick()) PlayerFocus.toggle(client);
            while (AlertToasts.key.consumeClick()) if (ActionsManager.config.modEnabled) AlertToasts.openNewest();
            while (openKey.consumeClick()) {
                if (ActionsManager.config.modEnabled && !PlayerFocus.open(client)) {
                    client.gui.setScreen(new PlayerSelectorScreen());
                }
            }
        });
    }

    private void registerShiftClickHandler() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            boolean eligible = ActionsManager.config.modEnabled && ActionsManager.config.enableEntityClick
                    && level.isClientSide() && player.isShiftKeyDown() && entity instanceof Player;
            if (!eligible) return InteractionResult.PASS;

            Player target = (Player) entity;
            String name = target.getGameProfile().name();
            Minecraft.getInstance().gui.setScreen(new ModerationScreen(name,target.getUUID()));
            // FAIL, not SUCCESS: per UseEntityCallback's contract SUCCESS still
            // sends the interaction packet, so the server also opened a trade
            // behind the moderation screen. FAIL is the only return that keeps
            // the packet on the client. (CONSUME sends it too, just without the
            // hand swing.) The pre-26 ActionResult.SUCCESS did not send one,
            // which is why this only broke after the port.
            return InteractionResult.FAIL;
        });
    }

    private void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("smthsmoderation").executes(this::openPlayerSelector));
            dispatcher.register(ClientCommands.literal("moderate").executes(this::openPlayerSelector)
                .then(ClientCommands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
                    String name = ctx.getArgument("name", String.class);
                    if (!ActionsManager.config.modEnabled || !com.smthsmoderation.util.PlayerLookup.isValidName(name)) return 0;
                    Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(new ModerationScreen(name,null)));
                    return 1;
                })));
        });
    }

    private int openPlayerSelector(com.mojang.brigadier.context.CommandContext<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> context) {
        if (!ActionsManager.config.modEnabled) return 0;
        Minecraft.getInstance().gui.setScreen(new PlayerSelectorScreen());
        return 1;
    }

    private void registerChatListeners() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            String text = message.getString();
            ChatBacklog.push(text);
            if (text.trim().startsWith("➩")) {
                ModerationScreen.appendHistoryLine(text);
            }
        });
    }
}
