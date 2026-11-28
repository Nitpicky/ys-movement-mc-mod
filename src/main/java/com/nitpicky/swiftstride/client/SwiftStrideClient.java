package com.nitpicky.swiftstride.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nitpicky.swiftstride.ClientConfig;
import com.nitpicky.swiftstride.SwiftStride;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client entry point. Never loaded on a dedicated server. */
@Mod(value = SwiftStride.MODID, dist = Dist.CLIENT)
public class SwiftStrideClient {
    public static final String CATEGORY = "key.categories.swiftstride";

    public static final KeyMapping DODGE = new KeyMapping("key.swiftstride.dodge",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);
    public static final KeyMapping TOGGLE_CAMERA = new KeyMapping("key.swiftstride.toggle_camera",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, CATEGORY);

    public static final KeyMapping TOGGLE_AUTO_FOLLOW = new KeyMapping("key.swiftstride.toggle_auto_follow",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, CATEGORY);

    public static final KeyMapping LOCK_ON = new KeyMapping("key.swiftstride.lock_on",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    public SwiftStrideClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // Mods screen > Swift Stride > Config edits both the client and (in singleplayer) the gameplay config.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modEventBus.addListener(SwiftStrideClient::registerKeys);

        IEventBus game = NeoForge.EVENT_BUS;
        ClientMovement.register(game);
        ActionCamera.register(game);
        DodgeAnimations.register(game);
        CartoonAnimator.register(game);
        SwordComboClient.register(game);
        LockOn.register(game);
        SpearComboClient.register(game);
        FlashEffect.register(game);
        CharacterFade.register(game);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(DODGE);
        event.register(TOGGLE_CAMERA);
        event.register(TOGGLE_AUTO_FOLLOW);
        event.register(LOCK_ON);
    }
}
