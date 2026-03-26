package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.render.CustomPlayerRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlayerRenderHandler {

    private static class RemovedEntry {
        final int originalIndex;
        @SuppressWarnings("rawtypes")
        final LayerRenderer layer;

        @SuppressWarnings("rawtypes")
        RemovedEntry(int index, LayerRenderer layer) {
            this.originalIndex = index;
            this.layer = layer;
        }
    }

    private final Map<String, Deque<List<RemovedEntry>>> removedLayersByKey = new HashMap<>();
    private static final int MAX_STACK_DEPTH_PER_KEY = 8;

    private static String renderKey(RenderPlayer renderer, EntityPlayer player) {
        return System.identityHashCode(renderer) + ":" + player.getUniqueID();
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!ModelManager.hasValidModel()) return;

        EntityPlayer player = event.getEntityPlayer();
        EntityPlayer self = Minecraft.getMinecraft().player;

        if (player == self && !ModConfig.replaceOwnModel) return;
        if (player != self && !ModConfig.replaceOtherPlayers) return;

        CustomPlayerRenderer.renderPlayer(
                player,
                event.getX(),
                event.getY(),
                event.getZ(),
                event.getPartialRenderTick()
        );

        if (!ModConfig.renderArmor && !ModConfig.renderItem) {
            event.setCanceled(true);
            return;
        }

        RenderPlayer renderer = event.getRenderer();
        String key = renderKey(renderer, player);
        ModelPlayer model = renderer.getMainModel();
        model.setVisible(false);
        model.bipedHeadwear.showModel = false;
        model.bipedBodyWear.showModel = false;
        model.bipedLeftArmwear.showModel = false;
        model.bipedRightArmwear.showModel = false;
        model.bipedLeftLegwear.showModel = false;
        model.bipedRightLegwear.showModel = false;

        List<RemovedEntry> currentRemoved = new ArrayList<>();
        try {
            @SuppressWarnings("unchecked")
            List<LayerRenderer> layers = ObfuscationReflectionHelper.getPrivateValue(
                    net.minecraft.client.renderer.entity.RenderLivingBase.class,
                    renderer,
                    "field_177097_h",
                    "layerRenderers"
            );

            for (int i = layers.size() - 1; i >= 0; i--) {
                @SuppressWarnings("rawtypes")
                LayerRenderer layer = layers.get(i);
                boolean shouldRemove = false;
                if (!ModConfig.renderArmor && (layer instanceof LayerBipedArmor || layer instanceof LayerArmorBase)) {
                    shouldRemove = true;
                } else if (!ModConfig.renderItem && layer instanceof LayerHeldItem) {
                    shouldRemove = true;
                }
                if (shouldRemove) {
                    currentRemoved.add(new RemovedEntry(i, layer));
                    layers.remove(i);
                }
            }
        } catch (Exception e) {
            CustomModelMod.LOGGER.warn("Failed to filter player layers in Pre: {}", player.getName(), e);
        }

        Deque<List<RemovedEntry>> stack = removedLayersByKey.computeIfAbsent(key, k -> new ArrayDeque<>());
        stack.push(currentRemoved);
        if (stack.size() > MAX_STACK_DEPTH_PER_KEY) {
            stack.removeLast();
            CustomModelMod.LOGGER.warn("Layer restore stack overflow (trimmed): {}", key);
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (!ModelManager.hasValidModel()) return;

        EntityPlayer player = event.getEntityPlayer();
        EntityPlayer self = Minecraft.getMinecraft().player;
        if (player == self && !ModConfig.replaceOwnModel) return;
        if (player != self && !ModConfig.replaceOtherPlayers) return;

        RenderPlayer renderer = event.getRenderer();
        String key = renderKey(renderer, player);

        Deque<List<RemovedEntry>> stack = removedLayersByKey.get(key);
        List<RemovedEntry> removedEntries = (stack == null || stack.isEmpty()) ? null : stack.pop();
        if (stack != null && stack.isEmpty()) {
            removedLayersByKey.remove(key);
        }

        if (removedEntries != null && !removedEntries.isEmpty()) {
            try {
                @SuppressWarnings("unchecked")
                List<LayerRenderer> layers = ObfuscationReflectionHelper.getPrivateValue(
                        net.minecraft.client.renderer.entity.RenderLivingBase.class,
                        renderer,
                        "field_177097_h",
                        "layerRenderers"
                );

                removedEntries.sort((a, b) -> Integer.compare(a.originalIndex, b.originalIndex));
                for (RemovedEntry entry : removedEntries) {
                    int insertAt = Math.min(entry.originalIndex, layers.size());
                    layers.add(insertAt, entry.layer);
                }
            } catch (Exception e) {
                CustomModelMod.LOGGER.warn("Failed to restore player layers in Post: {}", player.getName(), e);
            }
        }

        ModelPlayer model = renderer.getMainModel();
        model.setVisible(true);
        model.bipedHeadwear.showModel = true;
        model.bipedBodyWear.showModel = true;
        model.bipedLeftArmwear.showModel = true;
        model.bipedRightArmwear.showModel = true;
        model.bipedLeftLegwear.showModel = true;
        model.bipedRightLegwear.showModel = true;
    }
}
