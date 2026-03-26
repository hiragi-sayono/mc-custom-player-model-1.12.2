package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.model.mmd.ActionAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * 繧ｫ繧ｹ繧ｿ繝繝励Ξ繧､繝､繝ｼ繝ｬ繝ｳ繝繝ｩ繝ｼ (繝医ぇ繝ｼ繝ｳ + MMD繧｢繝九Γ繝ｼ繧ｷ繝ｧ繝ｳ蟇ｾ蠢・
 * ============================================================
 * 隱ｭ縺ｿ霎ｼ繧薙□3D繝｢繝・Ν繧丹penGL縺ｧ謠冗判縺吶ｋ縲・ *
 * 謠冗判鬆・ｺ・(2繝代せ):
 *   Pass 1: 繧｢繧ｦ繝医Λ繧､繝ｳ (閭碁擇閹ｨ蠑ｵ豕・ 竊・鮟偵＞霈ｪ驛ｭ邱・ *   Pass 2: 繝医ぇ繝ｼ繝ｳ繧ｷ繧ｧ繝ｼ繝・ぅ繝ｳ繧ｰ縺ｧ繝｡繧､繝ｳ繝｢繝・Ν謠冗判
 *
 * PMX繝｢繝・Ν縺ｮ蝣ｴ蜷・
 *   - 繝槭ユ繝ｪ繧｢繝ｫ縺斐→縺ｫ逡ｰ縺ｪ繧九ユ繧ｯ繧ｹ繝√Ε繧偵ヰ繧､繝ｳ繝・ *   - VMD繝｢繝ｼ繧ｷ繝ｧ繝ｳ縺ｫ繧医ｋ繝懊・繝ｳ繧｢繝九Γ繝ｼ繧ｷ繝ｧ繝ｳ + 繝｢繝ｼ繝・ */
public class CustomPlayerRenderer {

    /** 繝ｦ繝ｼ繧ｶ繝ｼ謖・ｮ壹・繝・け繧ｹ繝√Ε (OBJ/glTF逕ｨ) */
    private static ResourceLocation customTexture = null;
    private static String loadedTextureName = "";

    /** PMX繝槭ユ繝ｪ繧｢繝ｫ蛻･繝・け繧ｹ繝√Ε縺ｮ繧ｭ繝｣繝・す繝･ (繝・け繧ｹ繝√Ε繝代せ 竊・ResourceLocation) */
    private static final Map<String, ResourceLocation> materialTextureCache = new HashMap<>();
    private static boolean materialTexturesLoaded = false;

    /**
     * 繝槭ユ繝ｪ繧｢繝ｫ繝・け繧ｹ繝√Ε繧ｭ繝｣繝・す繝･縺九ｉ蜿門ｾ・(繝励Ξ繝薙Η繝ｼ逕ｨ蜈ｬ髢帰PI)
     */
    public static ResourceLocation getMaterialTexture(String texPath) {
        return materialTextureCache.get(texPath);
    }

    /**
     * 繝・け繧ｹ繝√Ε繝輔ぃ繧､繝ｫ繧定､・焚縺ｮ蝣ｴ謇縺九ｉ讀懃ｴ｢縺吶ｋ
     * 讀懃ｴ｢鬆・ｺ・
     *   1. 繝｢繝・Ν繝輔か繝ｫ繝 + 逶ｸ蟇ｾ繝代せ縺昴・縺ｾ縺ｾ
     *   2. 繝｢繝・Ν繝輔か繝ｫ繝 + 繝輔ぃ繧､繝ｫ蜷阪・縺ｿ
     *   3. custommodelmod/ 繝ｫ繝ｼ繝・+ 逶ｸ蟇ｾ繝代せ
     *   4. custommodelmod/ 繝ｫ繝ｼ繝・+ 繝輔ぃ繧､繝ｫ蜷阪・縺ｿ
     *   5. 繝｢繝・Ν繝輔か繝ｫ繝縺ｮ繧ｵ繝悶ヵ繧ｩ繝ｫ繝繧貞・蟶ｰ讀懃ｴ｢ (textures/ 遲・
     *   6. 螟ｧ譁・ｭ怜ｰ乗枚蟄励ｒ辟｡隕悶＠縺溘ヵ繧｡繧､繝ｫ蜷阪・繝・メ
     */
    private static File resolveTextureFile(String texPath, File modelDir) {
        if (texPath == null || texPath.isEmpty()) return null;
        texPath = texPath.replace('\\', '/');
        // Extract file name.
        String fileName = texPath;
        int lastSlash = texPath.lastIndexOf('/');
        if (lastSlash >= 0) fileName = texPath.substring(lastSlash + 1);

        // 1. 繝｢繝・Ν繝輔か繝ｫ繝 + 逶ｸ蟇ｾ繝代せ
        File f = new File(modelDir, texPath);
        if (f.exists()) return f;

        // 2. 繝｢繝・Ν繝輔か繝ｫ繝 + 繝輔ぃ繧､繝ｫ蜷阪・縺ｿ
        f = new File(modelDir, fileName);
        if (f.exists()) return f;

        // 3. 繝ｫ繝ｼ繝・+ 逶ｸ蟇ｾ繝代せ
        f = new File(CustomModelMod.modelDirectory, texPath);
        if (f.exists()) return f;

        // 4. 繝ｫ繝ｼ繝・+ 繝輔ぃ繧､繝ｫ蜷阪・縺ｿ
        f = new File(CustomModelMod.modelDirectory, fileName);
        if (f.exists()) return f;

        // 5. 繝｢繝・Ν繝輔か繝ｫ繝縺ｮ繧ｵ繝悶ヵ繧ｩ繝ｫ繝繧呈､懃ｴ｢ (textures/, tex/, etc)
        File found = searchFileRecursive(modelDir, fileName, 2);
        if (found != null) return found;

        // 6. 螟ｧ譁・ｭ怜ｰ乗枚蟄励ｒ辟｡隕悶＠縺溘ヵ繧｡繧､繝ｫ蜷阪・繝・メ
        found = findCaseInsensitive(modelDir, fileName);
        if (found != null) return found;
        found = findCaseInsensitive(CustomModelMod.modelDirectory, fileName);
        if (found != null) return found;

        CustomModelMod.LOGGER.warn("Texture not found: '{}' (searched in {})", texPath, modelDir.getAbsolutePath());
        return null;
    }

    private static File searchFileRecursive(File dir, String fileName, int maxDepth) {
        if (dir == null || !dir.isDirectory() || maxDepth <= 0) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && f.getName().equalsIgnoreCase(fileName)) return f;
        }
        for (File f : files) {
            if (f.isDirectory()) {
                File found = searchFileRecursive(f, fileName, maxDepth - 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static File findCaseInsensitive(File dir, String fileName) {
        if (dir == null || !dir.isDirectory()) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        String lower = fileName.toLowerCase();
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase().equals(lower)) return f;
        }
        return null;
    }

    /**
     * 繧ｫ繧ｹ繧ｿ繝繝｢繝・Ν縺ｧ繝励Ξ繧､繝､繝ｼ繧呈緒逕ｻ縺吶ｋ
     */
    public static void renderPlayer(EntityPlayer player, double x, double y, double z, float partialTicks) {
        ModelData model = ModelManager.getModel();
        if (model == null || !model.isValid) return;

        loadTextureIfNeeded();
        if (!model.texturePaths.isEmpty()) {
            loadMaterialTextures(model);
        }

        ToonShaderManager.init();

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);

        float bodyYaw = interpolateAngle(player.prevRenderYawOffset, player.renderYawOffset, partialTicks);
        GlStateManager.rotate(-bodyYaw, 0.0f, 1.0f, 0.0f);

        GlStateManager.rotate(ModConfig.rotationY, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(ModConfig.rotationX, 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(ModConfig.rotationZ, 0.0f, 0.0f, 1.0f);
        GlStateManager.translate(ModConfig.offsetX, ModConfig.offsetY, ModConfig.offsetZ);

        float sx = ModConfig.modelScale * ModConfig.scaleX;
        float sy = ModConfig.modelScale * ModConfig.scaleY;
        float sz = ModConfig.modelScale * ModConfig.scaleZ;
        GlStateManager.scale(sx, sy, sz);

        if (player.isSneaking()) {
            GlStateManager.translate(0.0f, 0.0625f, 0.0f);
            GlStateManager.rotate(25.0f, 1.0f, 0.0f, 0.0f);
            GlStateManager.translate(0.0f, -0.1f, -0.15f);
        }

        if (customTexture != null) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(customTexture);
        }

        GlStateManager.enableLighting();
        GlStateManager.enableLight(0);
        GlStateManager.enableLight(1);
        GlStateManager.enableColorMaterial();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        ActionAnimator.update(player, partialTicks);
        CameraMotionHandler.update(partialTicks);

        boolean hasAnimation = ModelManager.hasAnimation();
        boolean outlineActive = ToonShaderManager.isOutlineActive();
        int boneCount = hasAnimation ? ModelManager.getCurrentBoneCount() : 0;
        int resolvedSkinningMode = hasAnimation
                ? GpuSkinningRenderer.resolveSkinningMode(ModConfig.skinningMode, boneCount)
                : ModConfig.SKINNING_CPU;
        boolean gpuAvailable = hasAnimation && resolvedSkinningMode != ModConfig.SKINNING_CPU;

        // Per-mesh SDEF check: any mesh requiring CPU skinning?
        boolean anySdef = false;
        if (gpuAvailable) {
            for (ModelData.Mesh m : model.meshes) {
                if (GpuSkinningRenderer.meshRequiresCpuSkinning(m)) {
                    anySdef = true;
                    break;
                }
            }
        }

        // GPU outline only if no SDEF meshes (avoids mixed-mode outline complexity)
        boolean gpuOutline = gpuAvailable && outlineActive && !anySdef;
        // Need CPU skinning output if any mesh can't use GPU, or GPU is unavailable
        boolean needCpuOutput = !gpuAvailable || anySdef;
        float[] animPos = ModelManager.getAnimatedPositions(player, partialTicks, needCpuOutput);
        float[] animNorm = needCpuOutput ? ModelManager.getAnimatedNormals() : null;
        float[] morphDisp = ModelManager.getCurrentMorphDisplacements();
        float[][] skinMatrices = ModelManager.getCurrentSkinningMatrices();

        // Build VBOs for GPU path
        if (gpuAvailable) {
            GpuSkinningRenderer.ensureVboBuilt(model);
        }
        boolean useDisplayList = !gpuAvailable && GpuMeshRenderer.ensureCompiled(model);

        // ---- Outline pass ----
        if (outlineActive) {
            if (gpuOutline && GpuSkinningRenderer.beginOutline(resolvedSkinningMode, boneCount, skinMatrices)) {
                // GPU-skinned outline
                int outlineOff = 0;
                for (int mi = 0; mi < model.meshes.size(); mi++) {
                    ModelData.Mesh mesh = model.meshes.get(mi);
                    if (!mesh.visible) { outlineOff += mesh.vertexCount; continue; }
                    if (ModConfig.outlineFromTexture) bindMeshTexture(mesh, model);
                    boolean transformed = MeshPartAnimator.beginMeshTransform(mesh, model);
                    GpuSkinningRenderer.drawMesh(mesh, mi, outlineOff, morphDisp, model);
                    if (transformed) MeshPartAnimator.endMeshTransform();
                    outlineOff += mesh.vertexCount;
                }
                GpuSkinningRenderer.endOutline();
            } else {
                // CPU-skinned outline (fallback, or SDEF present)
                ToonShaderManager.beginOutline();
                int outlineOff = 0;
                for (int mi = 0; mi < model.meshes.size(); mi++) {
                    ModelData.Mesh mesh = model.meshes.get(mi);
                    if (!mesh.visible) { outlineOff += mesh.vertexCount; continue; }
                    if (ModConfig.outlineFromTexture) bindMeshTexture(mesh, model);
                    boolean transformed = MeshPartAnimator.beginMeshTransform(mesh, model);
                    if (useDisplayList) {
                        GpuMeshRenderer.drawStatic(model, mi);
                    } else {
                        GpuMeshRenderer.drawAnimated(mesh, animPos, animNorm, outlineOff, tessellator, buffer);
                    }
                    if (transformed) MeshPartAnimator.endMeshTransform();
                    outlineOff += mesh.vertexCount;
                }
                ToonShaderManager.endOutline();
            }
        }

        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        ToonShaderManager.updateBlockLight(player);

        // ---- Main pass: GPU sub-pass (non-SDEF meshes) ----
        if (gpuAvailable && GpuSkinningRenderer.begin(resolvedSkinningMode, boneCount, skinMatrices)) {
            int gpuOff = 0;
            for (int mi = 0; mi < model.meshes.size(); mi++) {
                ModelData.Mesh mesh = model.meshes.get(mi);
                if (!mesh.visible) { gpuOff += mesh.vertexCount; continue; }
                if (!GpuSkinningRenderer.meshRequiresCpuSkinning(mesh)) {
                    bindMeshTexture(mesh, model);
                    applyMeshMaterialState(mesh);
                    boolean transformed = MeshPartAnimator.beginMeshTransform(mesh, model);
                    GpuSkinningRenderer.drawMesh(mesh, mi, gpuOff, morphDisp, model);
                    if (transformed) MeshPartAnimator.endMeshTransform();
                    restoreMeshMaterialState(mesh);
                }
                gpuOff += mesh.vertexCount;
            }
            GpuSkinningRenderer.end();
        } else if (gpuAvailable) {
            // GPU begin failed — fall back entirely to CPU
            gpuAvailable = false;
            if (!needCpuOutput) {
                animPos = ModelManager.getAnimatedPositions(player, partialTicks, true);
                animNorm = ModelManager.getAnimatedNormals();
                needCpuOutput = true;
            }
            useDisplayList = GpuMeshRenderer.ensureCompiled(model);
        }

        // ---- Main pass: CPU sub-pass (SDEF meshes, or all meshes if no GPU) ----
        boolean hasCpuMeshes = !gpuAvailable || anySdef;
        if (hasCpuMeshes) {
            ToonShaderManager.enableToon();
            int cpuOff = 0;
            for (int mi = 0; mi < model.meshes.size(); mi++) {
                ModelData.Mesh mesh = model.meshes.get(mi);
                if (!mesh.visible) { cpuOff += mesh.vertexCount; continue; }
                if (!gpuAvailable || GpuSkinningRenderer.meshRequiresCpuSkinning(mesh)) {
                    bindMeshTexture(mesh, model);
                    applyMeshMaterialState(mesh);
                    boolean transformed = MeshPartAnimator.beginMeshTransform(mesh, model);
                    if (useDisplayList) {
                        GpuMeshRenderer.drawStatic(model, mi);
                    } else {
                        GpuMeshRenderer.drawAnimated(mesh, animPos, animNorm, cpuOff, tessellator, buffer);
                    }
                    if (transformed) MeshPartAnimator.endMeshTransform();
                    restoreMeshMaterialState(mesh);
                }
                cpuOff += mesh.vertexCount;
            }
            ToonShaderManager.disableToon();
        }

        GlStateManager.disableColorMaterial();
        GlStateManager.popMatrix();

        if (ModConfig.shadowMode > 0) {
            renderShadow(player, x, y, z, partialTicks);
        }
    }

    /**
     * Render player shadow (circle or projected model bounds).
     */
    private static void renderShadow(EntityPlayer player, double x, double y, double z, float pt) {
        float alpha = ModConfig.shadowAlpha;
        if (alpha <= 0 || ModConfig.shadowMode == 0) return;

        net.minecraft.world.World world = player.world;

        // ---- Sun light ----
        float celestialAngle = world.getCelestialAngle(pt);
        double sunAngle = celestialAngle * Math.PI * 2.0;
        double sunElevation = Math.cos(sunAngle) * 0.5 + 0.5; // 0~1
        sunElevation = Math.max(0.1, sunElevation);

        float sunDirX = (float)(Math.sin(sunAngle) * 0.8);
        float sunDirZ = (float)(Math.cos(sunAngle) * 0.3);
        float sunStretch = (float)(1.0 / Math.max(0.3, sunElevation));
        sunStretch = Math.min(sunStretch, 3.0f);
        float sunIntensity = world.getSunBrightness(pt);

        // ---- 蜻ｨ蝗ｲ縺ｮ蜈画ｺ舌ヶ繝ｭ繝・け ----
        float blockDirX = 0, blockDirZ = 0;
        float blockIntensity = ToonShaderManager.getBlockLightIntensity();
        float blockStretch = 1.0f;

        if (blockIntensity > 0.01f) {
            float[] blDir = ToonShaderManager.getBlockLightDir();
            blockDirX = -blDir[0];
            blockDirZ = -blDir[2];
            blockStretch = 1.0f + blockIntensity * 2.0f;
            blockStretch = Math.min(blockStretch, 3.0f);
        }

        // ---- 繝悶Ξ繝ｳ繝・----
        float totalIntensity = sunIntensity + blockIntensity;
        if (totalIntensity < 0.01f) return;

        float sunW = sunIntensity / totalIntensity;
        float blockW = blockIntensity / totalIntensity;
        float lightDirX = sunDirX * sunW + blockDirX * blockW;
        float lightDirZ = sunDirZ * sunW + blockDirZ * blockW;
        float shadowStretch = sunStretch * sunW + blockStretch * blockW;
        float finalAlpha = alpha * Math.min(1.0f, totalIntensity);

        float dirLen = (float)Math.sqrt(lightDirX * lightDirX + lightDirZ * lightDirZ);
        if (dirLen > 0.01f) { lightDirX /= dirLen; lightDirZ /= dirLen; }

        // ---- 謠冗判 ----
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.01, z); // Z繝輔ぃ繧､繝・ぅ繝ｳ繧ｰ髦ｲ豁｢

        // 繝励Ξ繧､繝､繝ｼ縺ｮ菴薙・蝗櫁ｻ｢繧貞ｽｱ縺ｫ繧る←逕ｨ
        float bodyYaw = interpolateAngle(player.prevRenderYawOffset, player.renderYawOffset, pt);

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.color(0, 0, 0, finalAlpha);

        if (ModConfig.shadowMode == 1) {
            // 蜀・ｽ｢蠖ｱ: 蜈画ｺ先婿蜷代↓讌募・繧偵が繝輔そ繝・ヨ+繧ｹ繝医Ξ繝・メ
            float r = ModConfig.shadowRadius;
            float offX = lightDirX * r * 0.3f;
            float offZ = lightDirZ * r * 0.3f;

            Tessellator tess = Tessellator.getInstance();
            BufferBuilder buf = tess.getBuffer();
            buf.begin(GL11.GL_TRIANGLE_FAN, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION);
            buf.pos(offX, 0, offZ).endVertex();
            int segments = 24;

            // 蜈画ｺ先婿蜷代・隗貞ｺｦ繧定ｨ育ｮ励＠縺ｦ繧ｹ繝医Ξ繝・メ譁ｹ蜷代ｒ蜷医ｏ縺帙ｋ
            float lightAngle = (float)Math.atan2(lightDirZ, lightDirX);
            float stretchMul = Math.min(shadowStretch, 2.0f);

            for (int i = 0; i <= segments; i++) {
                double angle = (2.0 * Math.PI * i) / segments;
                // 讌募・繧貞・貅先婿蜷代↓繧ｹ繝医Ξ繝・メ
                double localX = Math.cos(angle) * r;
                double localZ = Math.sin(angle) * r;
                // 蜈画ｺ先婿蜷代・謌仙・繧偵せ繝医Ξ繝・メ
                double cosL = Math.cos(lightAngle), sinL = Math.sin(lightAngle);
                double along = localX * cosL + localZ * sinL;
                double perp = -localX * sinL + localZ * cosL;
                along *= stretchMul;
                double rx = along * cosL - perp * sinL;
                double rz = along * sinL + perp * cosL;
                buf.pos(offX + rx, 0, offZ + rz).endVertex();
            }
            tess.draw();

        } else if (ModConfig.shadowMode == 2) {
            // 繝｢繝・Ν蠖ｱ: 繝舌え繝ｳ繝・ぅ繝ｳ繧ｰ繝懊ャ繧ｯ繧ｹ繧貞慍髱｢縺ｫ謚募ｽｱ
            ModelData model = ModelManager.getModel();
            if (model != null) {
                GlStateManager.rotate(-bodyYaw, 0, 1, 0);
                GlStateManager.rotate(ModConfig.rotationY, 0, 1, 0);

                float sc = ModConfig.modelScale;
                float sx = sc * ModConfig.scaleX, sy = sc * ModConfig.scaleY, sz = sc * ModConfig.scaleZ;

                // 繝舌え繝ｳ繝・ぅ繝ｳ繧ｰ繝懊ャ繧ｯ繧ｹ蜿門ｾ・(蜈・Δ繝・Ν蠎ｧ讓咏ｳｻ)
                float[] b = GpuMeshRenderer.getShadowBounds(model);
                if (b != null) {
                    float bMinX = b[0]*sx + ModConfig.offsetX;
                    float bMaxX = b[1]*sx + ModConfig.offsetX;
                    float bMinY = b[2]*sy + ModConfig.offsetY;
                    float bMaxY = b[3]*sy + ModConfig.offsetY;
                    float bMinZ = b[4]*sz + ModConfig.offsetZ;
                    float bMaxZ = b[5]*sz + ModConfig.offsetZ;

                    // bodyYaw蝗櫁ｻ｢蠕後・蜈画ｺ先婿蜷代ｒ繝ｭ繝ｼ繧ｫ繝ｫ蠎ｧ讓咏ｳｻ縺ｫ螟画鋤
                    float yawRad = (float)Math.toRadians(bodyYaw - ModConfig.rotationY);
                    float localLightX = lightDirX * (float)Math.cos(yawRad) + lightDirZ * (float)Math.sin(yawRad);
                    float localLightZ = -lightDirX * (float)Math.sin(yawRad) + lightDirZ * (float)Math.cos(yawRad);

                    // 蠖ｱ縺ｮ謚募ｽｱ: 鬮倥＆縺ｫ蠢懊§縺ｦ蜈画ｺ先婿蜷代↓繧ｪ繝輔そ繝・ヨ
                    float projScale = shadowStretch * 0.15f;
                    float midY = (bMinY + bMaxY) * 0.5f;
                    // Project model bounds and draw a convex shadow polygon.
                    Tessellator tess = Tessellator.getInstance();
                    BufferBuilder buf = tess.getBuffer();
                    buf.begin(GL11.GL_QUADS, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION);

                    // 蠎暮擇 (y=bMinY莉倩ｿ・ + 荳企擇 (y=bMaxY莉倩ｿ・ 縺ｮ謚募ｽｱ
                    float topProjX = bMaxY * localLightX * projScale;
                    float topProjZ = bMaxY * localLightZ * projScale;
                    float botProjX = bMinY * localLightX * projScale;
                    float botProjZ = bMinY * localLightZ * projScale;

                    // 蝨ｰ髱｢縺ｫ謚募ｽｱ縺輔ｌ縺溷・蛹・ｒ謠冗判 (蠎暮擇4轤ｹ + 荳企擇4轤ｹ縺九ｉ)
                    float[][] corners = {
                        {bMinX + botProjX, bMinZ + botProjZ},
                        {bMaxX + botProjX, bMinZ + botProjZ},
                        {bMaxX + botProjX, bMaxZ + botProjZ},
                        {bMinX + botProjX, bMaxZ + botProjZ},
                        {bMinX + topProjX, bMinZ + topProjZ},
                        {bMaxX + topProjX, bMinZ + topProjZ},
                        {bMaxX + topProjX, bMaxZ + topProjZ},
                        {bMinX + topProjX, bMaxZ + topProjZ},
                    };

                    // 驥榊ｿ・ｒ險育ｮ励＠縺ｦ繧ｽ繝ｼ繝・(蜃ｸ蛹・緒逕ｻ)
                    float cntX = 0, cntZ = 0;
                    for (float[] c : corners) { cntX += c[0]; cntZ += c[1]; }
                    cntX /= 8; cntZ /= 8;
                    final float fCntX = cntX, fCntZ = cntZ;
                    java.util.Arrays.sort(corners, (a, ab) -> Double.compare(
                        Math.atan2(a[1]-fCntZ, a[0]-fCntX), Math.atan2(ab[1]-fCntZ, ab[0]-fCntX)));
                    // Switch from QUADS to TRIANGLE_FAN for draw.
                    buf.finishDrawing();
                    buf.setTranslation(0, 0, 0);
                    buf.begin(GL11.GL_TRIANGLE_FAN, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION);
                    buf.pos(cntX, 0, cntZ).endVertex();
                    for (float[] c : corners) buf.pos(c[0], 0, c[1]).endVertex();
                    buf.pos(corners[0][0], 0, corners[0][1]).endVertex();
                    tess.draw();
                }
            }
        }

        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    /**
     * 繝・け繧ｹ繝√Ε繧定ｪｭ縺ｿ霎ｼ繧 (蛻晏屓縺ｮ縺ｿ / 繝輔ぃ繧､繝ｫ螟画峩譎・
     * 讀懃ｴ｢鬆・ｺ・
     *   1. custommodelmod/ 逶ｴ荳九〒 config 縺ｮ textureFileName
     *   2. 繝｢繝・Ν繝輔ぃ繧､繝ｫ縺ｨ蜷後§繝輔か繝ｫ繝縺ｧ textureFileName
     *   3. 繝｢繝・Ν繝輔ぃ繧､繝ｫ縺ｨ蜷後§繝輔か繝ｫ繝縺ｮ .png/.jpg 繝輔ぃ繧､繝ｫ繧定・蜍墓､懷・
     */
    private static void loadTextureIfNeeded() {
        String texName = ModConfig.textureFileName;
        if (customTexture != null && loadedTextureName.equals(texName)) return;
        // Resolve model directory from selected model file.
        String modelPath = ModConfig.modelFileName;
        File modelDir = CustomModelMod.modelDirectory;
        if (modelPath.contains("/") || modelPath.contains("\\")) {
            File modelFile = new File(CustomModelMod.modelDirectory, modelPath);
            modelDir = modelFile.getParentFile();
        }
        // Texture lookup candidates.
        File[] candidates = {
            new File(CustomModelMod.modelDirectory, texName),           // custommodelmod/player_texture.png
            new File(modelDir, texName),                                 // custommodelmod/subfolder/player_texture.png
        };

        File texFile = null;
        for (File f : candidates) {
            if (f.exists()) { texFile = f; break; }
        }

        // 蛟呵｣懊′隕九▽縺九ｉ縺ｪ縺代ｌ縺ｰ縲√Δ繝・Ν繝輔か繝ｫ繝蜀・・逕ｻ蜒上ヵ繧｡繧､繝ｫ繧定・蜍墓､懷・
        if (texFile == null && modelDir.exists()) {
            File[] imageFiles = modelDir.listFiles(f ->
                f.isFile() && (f.getName().toLowerCase().endsWith(".png")
                            || f.getName().toLowerCase().endsWith(".jpg")
                            || f.getName().toLowerCase().endsWith(".jpeg")));
            if (imageFiles != null && imageFiles.length > 0) {
                texFile = imageFiles[0];
            }
        }

        if (texFile == null || !texFile.exists()) {
            // glTF/GLB/VRM縺ｯ蝓九ａ霎ｼ縺ｿ繝・け繧ｹ繝√Ε縲￣MX縺ｯ繝槭ユ繝ｪ繧｢繝ｫ蛻･繝・け繧ｹ繝√Ε繧剃ｽｿ縺・・縺ｧ
            // 蛟句挨繝・け繧ｹ繝√Ε縺後≠繧句ｴ蜷医・player_texture.png縺檎┌縺上※繧よｭ｣蟶ｸ
            ModelData model = ModelManager.getModel();
            if (model != null && (!model.embeddedTextures.isEmpty() || !model.texturePaths.isEmpty())) {
                loadedTextureName = texName; // 豈弱ヵ繝ｬ繝ｼ繝隴ｦ蜻翫ｒ蜃ｺ縺輔↑縺・ｈ縺・↓繝槭・繧ｯ
                return;
            }
            if (!loggedTexWarning) {
                CustomModelMod.LOGGER.warn("Texture not found: {}", texName);
                loggedTexWarning = true;
            }
            customTexture = null;
            return;
        }

        try {
            BufferedImage image = ImageIO.read(texFile);
            DynamicTexture dynamicTexture = new DynamicTexture(image);
            customTexture = Minecraft.getMinecraft().getTextureManager()
                    .getDynamicTextureLocation(CustomModelMod.MODID + "_player", dynamicTexture);
            loadedTextureName = texName;
            loggedTexWarning = false;
            CustomModelMod.LOGGER.info("Texture loaded: {}", texFile.getAbsolutePath());
        } catch (Exception e) {
            CustomModelMod.LOGGER.error("Texture load failed: {}", texFile.getAbsolutePath(), e);
            customTexture = null;
        }
    }
    private static boolean loggedTexWarning = false;

    /** 繝・け繧ｹ繝√Ε繧貞ｼｷ蛻ｶ繝ｪ繝ｭ繝ｼ繝峨☆繧・(GPU繝・け繧ｹ繝√Ε繧りｧ｣謾ｾ) */
    public static void reloadTexture() {
        // GPU荳翫・DynamicTexture繧呈・遉ｺ逧・↓蜑企勁
        net.minecraft.client.renderer.texture.TextureManager texMgr =
                Minecraft.getMinecraft().getTextureManager();
        for (ResourceLocation loc : materialTextureCache.values()) {
            if (loc != null) {
                texMgr.deleteTexture(loc);
            }
        }
        if (customTexture != null) {
            texMgr.deleteTexture(customTexture);
        }

        loadedTextureName = "";
        customTexture = null;
        materialTextureCache.clear();
        materialTexturesLoaded = false;
        loggedTexWarning = false;
        GpuMeshRenderer.cleanup();
        GpuSkinningRenderer.cleanup();
    }

    // ===================================================================
    // PMX繝槭ユ繝ｪ繧｢繝ｫ蛻･繝・け繧ｹ繝√Ε
    // ===================================================================

    /**
     * 繝｢繝・Ν縺ｮ繝・け繧ｹ繝√Ε繝代せ繝ｪ繧ｹ繝医°繧峨∝推繝・け繧ｹ繝√Ε繧定ｪｭ縺ｿ霎ｼ繧縲・     * PMX: 螟夜Κ繝輔ぃ繧､繝ｫ縺九ｉ隱ｭ縺ｿ霎ｼ縺ｿ
     * glTF/GLB: 蝓九ａ霎ｼ縺ｿ繝舌う繝医ョ繝ｼ繧ｿ or 螟夜Κ繝輔ぃ繧､繝ｫ
     */
    private static void loadMaterialTextures(ModelData model) {
        if (materialTexturesLoaded) return;

        for (int i = 0; i < model.texturePaths.size(); i++) {
            String texPath = model.texturePaths.get(i);
            if (texPath == null || texPath.isEmpty()) continue;
            if (materialTextureCache.containsKey(texPath)) continue;

            // 蝓九ａ霎ｼ縺ｿ繝・け繧ｹ繝√Ε縺後≠繧九° (glTF/GLB)
            byte[] embeddedBytes = null;
            if (i < model.embeddedTextures.size()) {
                embeddedBytes = model.embeddedTextures.get(i);
            }

            if (embeddedBytes != null) {
                // 蝓九ａ霎ｼ縺ｿ繝舌う繝医°繧臥判蜒上ｒ隱ｭ縺ｿ霎ｼ繧
                try {
                    java.io.ByteArrayInputStream bais = new java.io.ByteArrayInputStream(embeddedBytes);
                    BufferedImage image = ImageIO.read(bais);
                    if (image != null) {
                        DynamicTexture dynamicTex = new DynamicTexture(image);
                        ResourceLocation loc = Minecraft.getMinecraft().getTextureManager()
                                .getDynamicTextureLocation(
                                        CustomModelMod.MODID + "_emb_" + texPath.hashCode(),
                                        dynamicTex);
                        materialTextureCache.put(texPath, loc);
                        CustomModelMod.LOGGER.info("Embedded texture loaded: {} ({} bytes)", texPath, embeddedBytes.length);
                    }
                } catch (Exception e) {
                    CustomModelMod.LOGGER.warn("Embedded texture load failed: {}", texPath, e);
                }
                continue;
            }

            // 螟夜Κ繝輔ぃ繧､繝ｫ縺九ｉ隱ｭ縺ｿ霎ｼ繧 (PMX / OBJ / glTF external)
            File modelDir = new File(model.sourcePath).getParentFile();
            File texFile = resolveTextureFile(texPath, modelDir);

            if (texFile != null && texFile.exists()) {
                try {
                    BufferedImage image = ImageIO.read(texFile);
                    if (image != null) {
                        DynamicTexture dynamicTex = new DynamicTexture(image);
                        ResourceLocation loc = Minecraft.getMinecraft().getTextureManager()
                                .getDynamicTextureLocation(
                                        CustomModelMod.MODID + "_mat_" + texPath.hashCode(),
                                        dynamicTex);
                        materialTextureCache.put(texPath, loc);
                        CustomModelMod.LOGGER.info("Texture loaded: {}", texPath);
                    }
                } catch (Exception e) {
                    CustomModelMod.LOGGER.warn("Texture load failed: {}", texPath);
                }
            } else {
                CustomModelMod.LOGGER.warn("Texture not found: {}", texPath);
            }
        }

        materialTexturesLoaded = true;
    }

    /**
     * 繝｡繝・す繝･縺ｮ繝槭ユ繝ｪ繧｢繝ｫ縺ｫ蟇ｾ蠢懊☆繧九ユ繧ｯ繧ｹ繝√Ε繧偵ヰ繧､繝ｳ繝峨☆繧・     */
    private static void bindMeshTexture(ModelData.Mesh mesh, ModelData model) {
        // Bind per-material texture first.
        if (mesh.materialIndex >= 0 && mesh.materialIndex < model.texturePaths.size()) {
            String texPath = model.texturePaths.get(mesh.materialIndex);
            ResourceLocation matTex = materialTextureCache.get(texPath);
            if (matTex != null) {
                Minecraft.getMinecraft().getTextureManager().bindTexture(matTex);
                return;
            }
        }

        // 繝輔か繝ｼ繝ｫ繝舌ャ繧ｯ: 繝ｦ繝ｼ繧ｶ繝ｼ謖・ｮ壹・繝・け繧ｹ繝√Ε
        if (customTexture != null) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(customTexture);
        }
    }

    // ===================================================================
    // マテリアルステート切り替え (doubleSided / alphaMode)
    // ===================================================================

    /**
     * メッシュのマテリアル設定に応じて OpenGL ステートを適用する。
     * 描画後に必ず {@link #restoreMeshMaterialState(ModelData.Mesh)} を呼ぶこと。
     */
    private static void applyMeshMaterialState(ModelData.Mesh mesh) {
        // 両面描画
        if (mesh.doubleSided) {
            GL11.glDisable(GL11.GL_CULL_FACE);
        }

        // 透過モード
        String mode = mesh.alphaMode;
        if ("MASK".equals(mode)) {
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, mesh.alphaCutoff);
        } else if ("BLEND".equals(mode)) {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    /**
     * {@link #applyMeshMaterialState(ModelData.Mesh)} で変更した GL ステートを復元する。
     */
    private static void restoreMeshMaterialState(ModelData.Mesh mesh) {
        if (mesh.doubleSided) {
            GL11.glEnable(GL11.GL_CULL_FACE);
        }

        String mode = mesh.alphaMode;
        if ("MASK".equals(mode)) {
            GL11.glDisable(GL11.GL_ALPHA_TEST);
        } else if ("BLEND".equals(mode)) {
            GL11.glDisable(GL11.GL_BLEND);
        }
    }

    /** 隗貞ｺｦ縺ｮ邱壼ｽ｢陬憺俣 */
    private static float interpolateAngle(float prev, float current, float partialTicks) {
        float delta = current - prev;
        while (delta < -180.0f) delta += 360.0f;
        while (delta >= 180.0f) delta -= 360.0f;
        return prev + partialTicks * delta;
    }
}
