package com.panda.fulldraw.neoforge.client;

import com.panda.fulldraw.FullDrawMod;
import com.panda.fulldraw.client.DevExit;
import com.panda.fulldraw.client.FullDrawKeys;
import com.panda.fulldraw.client.ShotFeedback;
import com.panda.fulldraw.client.ShotHud;
import com.panda.fulldraw.network.FullDrawNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** The NeoForge client entry point: hands the common client registrations NeoForge's events. */
@Mod(value = FullDrawMod.MODID, dist = Dist.CLIENT)
public final class FullDrawClient {
    public FullDrawClient(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> DevExit.onClientStopping());
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, NeoForgeClientConfig.SPEC);
        com.panda.fulldraw.FullDrawClientConfig.use(new NeoForgeClientConfig());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) ->
                com.panda.fulldraw.FullDrawConfig.useRemote(null, 0, Double.NaN));
        FullDrawNetwork.toServer = payload -> {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection != null && connection.hasChannel(payload.type())) ClientPacketDistributor.sendToServer(payload);
        };
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(FullDrawNetwork.ShotResult.TYPE, (payload, ctx) -> ShotFeedback.onShotResult(payload));
            e.register(FullDrawNetwork.ReleaseResult.TYPE, (payload, ctx) -> ShotHud.onReleaseResult(payload));
            e.register(FullDrawNetwork.BreathState.TYPE, (payload, ctx) -> com.panda.fulldraw.client.FocusClient.onBreathState(payload));
            e.register(FullDrawNetwork.ServerTuning.TYPE, (payload, ctx) -> com.panda.fulldraw.FullDrawConfig.useRemote(payload.tuning(), payload.ropeLength(), payload.recoveryChance()));
            e.register(FullDrawNetwork.ArrowGravity.TYPE, (payload, ctx) -> ShotFeedback.onArrowGravity(payload));
            e.register(FullDrawNetwork.FuseOut.TYPE, (payload, ctx) -> ShotFeedback.onFuseOut(payload));
        });
        modBus.addListener((RegisterEvent e) -> e.register(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, types -> {
            types.register(FullDrawMod.id("magazine"), com.panda.fulldraw.client.MagazineShots.MAP_CODEC);
            types.register(FullDrawMod.id("draw"), com.panda.fulldraw.client.DrawProgress.MAP_CODEC);
        }));
        // vanilla's client registries: a renderer or a screen goes by its entity's or menu's id
        modBus.addListener((RegisterEvent e) -> e.register(ClientRegistries.ENTITY_RENDERER, providers -> {
            var renderers = new com.panda.fulldraw.client.ClientSinks.Renderers() {
                @Override
                public <E extends net.minecraft.world.entity.Entity> void register(net.minecraft.world.entity.EntityType<? extends E> type,
                                                                                   net.minecraft.client.renderer.entity.EntityRendererProvider<E> provider) {
                    providers.register(BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
                }
            };
            com.panda.fulldraw.client.FullDrawArrowRenderer.register(renderers);
            com.panda.fulldraw.client.ShieldbearerRenderer.registerRenderers(renderers);
            com.panda.fulldraw.client.GaleHarrierRenderer.registerRenderers(renderers);
            com.panda.fulldraw.client.BogLurkerRenderer.registerRenderers(renderers);
            com.panda.fulldraw.client.MarksmanRenderer.registerRenderers(renderers);
        }));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            com.panda.fulldraw.client.ShieldbearerRenderer.registerLayers(e::registerLayerDefinition);
            com.panda.fulldraw.client.GaleHarrierRenderer.registerLayers(e::registerLayerDefinition);
            com.panda.fulldraw.client.BogLurkerRenderer.registerLayers(e::registerLayerDefinition);
            com.panda.fulldraw.client.MarksmanRenderer.registerLayers(e::registerLayerDefinition);
        });
        MenuScreens.ScreenConstructor<com.panda.fulldraw.fletching.FletchingMenu, com.panda.fulldraw.client.FletchingScreen> fletching =
                com.panda.fulldraw.client.FletchingScreen::new;
        modBus.addListener((RegisterEvent e) -> e.register(ClientRegistries.MENU_SCREEN, com.panda.fulldraw.registry.ModMenus.FLETCHING.getId(), () -> fletching));
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            KeyMapping.Category category = new KeyMapping.Category(FullDrawKeys.CATEGORY_ID);
            e.registerCategory(category);
            for (KeyMapping key : FullDrawKeys.create(category)) e.register(key);
        });
        modBus.addListener((RegisterHudLayersEvent e) -> {
            e.registerAbove(VanillaHudLayers.CROSSHAIR, ShotHud.RING_LAYER, ShotHud::drawRing);
            e.registerAbove(VanillaHudLayers.HOTBAR, ShotHud.QUIVER_LAYER, ShotHud::drawQuiver);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            FullDrawKeys.onClientTick();
            com.panda.fulldraw.client.FocusClient.tick();
            com.panda.fulldraw.client.DrawJuice.tick();
        });
    }
}
