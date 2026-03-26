package hiragi_sayono.custommodelmod.model;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.gltf.GltfLoader;
import hiragi_sayono.custommodelmod.model.mmd.BoneAnimator;
import hiragi_sayono.custommodelmod.model.mmd.PmxLoader;
import hiragi_sayono.custommodelmod.model.mmd.VmdLoader;
import hiragi_sayono.custommodelmod.model.obj.ObjLoader;
import hiragi_sayono.custommodelmod.model.vrm.VrmLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ModelManager {

    private static volatile ModelData currentModel = null;
    private static volatile String loadedFileName = "";

    private static volatile VmdLoader.VmdMotion currentMotion = null;
    private static volatile String loadedMotionName = "";
    private static volatile BoneAnimator boneAnimator = new BoneAnimator();

    private static volatile VmdLoader.VmdMotion cameraMotion = null;
    private static volatile String loadedCameraName = "";

    // Shared animation buffers.
    private static float[] animatedPositions = null;
    private static float[] animatedNormals = null;
    private static float[] morphDisplacements = null;

    public static class AnimationState {
        public float currentFrame = 0.0f;
        public long lastTickTime = 0L;
        public boolean animationPlaying = true;
    }

    private static final Map<UUID, AnimationState> playerStates = new ConcurrentHashMap<>();

    private static AnimationState getState(EntityPlayer player) {
        if (player == null) {
            return new AnimationState();
        }
        return playerStates.computeIfAbsent(player.getUniqueID(), key -> {
            AnimationState state = new AnimationState();
            state.lastTickTime = System.currentTimeMillis();
            return state;
        });
    }

    // ===================================================================
    // Model
    // ===================================================================

    public static ModelData getModel() {
        String targetFile = ModConfig.modelFileName;
        if (currentModel != null && loadedFileName.equals(targetFile)) {
            return currentModel;
        }
        return loadModel(targetFile);
    }

    public static ModelData reloadModel() {
        return reloadModel(false);
    }

    public static ModelData reloadModel(boolean force) {
        String target = ModConfig.modelFileName;
        if (!force && currentModel != null && !target.isEmpty() && target.equals(loadedFileName)) {
            CustomModelMod.LOGGER.debug("Model already loaded, skipping reload: {}", target);
            loadMotionIfConfigured();
            loadCameraMotion();
            return currentModel;
        }

        releaseModelData();
        return loadModel(target);
    }

    public static void clearModel() {
        releaseModelData();
        ModConfig.modelFileName = "";
    }

    private static void releaseModelData() {
        currentModel = null;
        loadedFileName = "";
        currentMotion = null;
        loadedMotionName = "";
        cameraMotion = null;
        loadedCameraName = "";
        animatedPositions = null;
        animatedNormals = null;
        morphDisplacements = null;
        playerStates.clear();
        boneAnimator = null;
    }

    private static ModelData loadModel(String fileName) {
        File modelFile = new File(CustomModelMod.modelDirectory, fileName);

        if (!modelFile.exists()) {
            CustomModelMod.LOGGER.warn("Model file not found: {}", modelFile.getAbsolutePath());
            currentModel = new ModelData();
            return currentModel;
        }

        String ext = fileName.toLowerCase();
        if (ext.endsWith(".obj")) {
            currentModel = ObjLoader.load(modelFile);
        } else if (ext.endsWith(".gltf") || ext.endsWith(".glb")) {
            currentModel = GltfLoader.load(modelFile);
            if (currentModel.isValid && currentModel.hasSkeleton) {
                boneAnimator = new BoneAnimator();
                boneAnimator.init(currentModel);
                loadMotionIfConfigured();
            }
        } else if (ext.endsWith(".vrm")) {
            currentModel = VrmLoader.load(modelFile);
            if (currentModel.isValid && currentModel.hasSkeleton) {
                boneAnimator = new BoneAnimator();
                boneAnimator.init(currentModel);
                loadMotionIfConfigured();
            }
        } else if (ext.endsWith(".pmx")) {
            currentModel = PmxLoader.load(modelFile);
            if (currentModel.isValid && currentModel.hasSkeleton) {
                boneAnimator = new BoneAnimator();
                boneAnimator.init(currentModel);
                loadMotionIfConfigured();
            }
        } else {
            CustomModelMod.LOGGER.error("Unsupported format: {} (.obj/.gltf/.glb/.pmx/.vrm)", ext);
            currentModel = new ModelData();
        }

        loadedFileName = fileName;
        return currentModel;
    }

    // ===================================================================
    // VMD
    // ===================================================================

    private static void loadMotionIfConfigured() {
        String motionFile = ModConfig.vmdFileName;
        if (motionFile != null && !motionFile.isEmpty()) {
            File vmdFile = new File(CustomModelMod.modelDirectory, motionFile);
            if (vmdFile.exists()) {
                currentMotion = VmdLoader.load(vmdFile);
                loadedMotionName = motionFile;

                if (currentMotion.isValid) {
                    int vertCount = currentModel.getTotalVertexCount();
                    animatedPositions = new float[vertCount * 3];
                    animatedNormals = new float[vertCount * 3];
                    morphDisplacements = new float[vertCount * 3];
                    playerStates.clear();
                }
            } else {
                CustomModelMod.LOGGER.warn("VMD file not found: {}", vmdFile.getAbsolutePath());
            }
        } else {
            currentMotion = null;
            loadedMotionName = "";
            animatedPositions = null;
            animatedNormals = null;
            morphDisplacements = null;
        }

        loadCameraMotion();
    }

    private static void loadCameraMotion() {
        String cameraFile = ModConfig.vmdCameraFileName;
        if (cameraFile == null || cameraFile.isEmpty()) {
            cameraMotion = null;
            loadedCameraName = "";
            return;
        }

        if (cameraFile.equals(loadedCameraName)) {
            return;
        }

        if (cameraFile.equals(loadedMotionName) && currentMotion != null) {
            if (currentMotion.hasCamera) {
                cameraMotion = currentMotion;
                loadedCameraName = cameraFile;
            } else {
                cameraMotion = null;
                loadedCameraName = cameraFile;
            }
            return;
        }

        File vmdFile = new File(CustomModelMod.modelDirectory, cameraFile);
        if (!vmdFile.exists()) {
            CustomModelMod.LOGGER.warn("Camera VMD file not found: {}", vmdFile.getAbsolutePath());
            loadedCameraName = cameraFile;
            return;
        }

        cameraMotion = VmdLoader.load(vmdFile);
        loadedCameraName = cameraFile;

        if (cameraMotion.isValid && cameraMotion.hasCamera) {
            if (currentMotion != null) {
                currentMotion.maxFrame = Math.max(currentMotion.maxFrame, cameraMotion.maxFrame);
            }
        } else {
            cameraMotion = null;
        }
    }

    public static void reloadMotion() {
        currentMotion = null;
        loadedMotionName = "";
        cameraMotion = null;
        loadedCameraName = "";
        loadMotionIfConfigured();
    }

    public static void reloadCameraMotion() {
        cameraMotion = null;
        loadedCameraName = "";
        loadCameraMotion();
    }

    // ===================================================================
    // Animation update
    // ===================================================================

    public static float[] getAnimatedPositions(EntityPlayer player, float partialTicks) {
        return getAnimatedPositions(player, partialTicks, true);
    }

    public static float[] getAnimatedPositions(EntityPlayer player, float partialTicks, boolean requireCpuOutput) {
        if (!hasAnimation()) {
            return null;
        }

        BoneAnimator animator = boneAnimator;
        VmdLoader.VmdMotion motion = currentMotion;
        ModelData model = currentModel;
        float[] aPos = animatedPositions;
        float[] aNorm = animatedNormals;
        float[] morphDisp = morphDisplacements;

        if (animator == null || motion == null || model == null || aPos == null) {
            return null;
        }

        AnimationState state = getState(player);
        long now = System.currentTimeMillis();
        if (state.lastTickTime > 0 && state.animationPlaying) {
            float deltaSeconds = (now - state.lastTickTime) / 1000.0f;
            state.currentFrame += deltaSeconds * ModConfig.vmdPlaybackSpeed;

            if (ModConfig.vmdLoop && motion.maxFrame > 0) {
                state.currentFrame %= motion.maxFrame;
            } else if (state.currentFrame > motion.maxFrame) {
                state.currentFrame = motion.maxFrame;
            }
        }
        state.lastTickTime = now;

        if (morphDisp != null) {
            java.util.Arrays.fill(morphDisp, 0.0f);
            animator.computeMorphs(model, motion, state.currentFrame, morphDisp);
        }

        float[] outPos = requireCpuOutput ? aPos : null;
        float[] outNorm = requireCpuOutput ? aNorm : null;
        animator.animate(model, motion, state.currentFrame, morphDisp, outPos, outNorm);
        return outPos;
    }

    public static float[] getAnimatedNormals() {
        return animatedNormals;
    }

    public static float[] getCurrentMorphDisplacements() {
        return morphDisplacements;
    }

    public static float[][] getCurrentSkinningMatrices() {
        BoneAnimator animator = boneAnimator;
        if (animator == null || !animator.isInitialized()) {
            return null;
        }
        return animator.getSkinningMatrices();
    }

    public static int getCurrentBoneCount() {
        BoneAnimator animator = boneAnimator;
        if (animator == null || !animator.isInitialized()) {
            return 0;
        }
        return animator.getBoneCount();
    }

    // ===================================================================
    // Status
    // ===================================================================

    public static boolean hasValidModel() {
        return currentModel != null && currentModel.isValid;
    }

    public static boolean hasAnimation() {
        BoneAnimator animator = boneAnimator;
        return currentModel != null
                && currentModel.hasSkeleton
                && currentMotion != null
                && currentMotion.isValid
                && animator != null
                && animator.isInitialized()
                && animatedPositions != null;
    }

    public static boolean hasCameraMotion() {
        return cameraMotion != null && cameraMotion.isValid && cameraMotion.hasCamera;
    }

    public static VmdLoader.VmdMotion getCameraMotion() {
        return cameraMotion;
    }

    public static VmdLoader.VmdMotion getCurrentMotion() {
        return currentMotion;
    }

    public static float getCurrentFrame(EntityPlayer player) {
        return getState(player).currentFrame;
    }

    public static float getCurrentFrame() {
        return getCurrentFrame(Minecraft.getMinecraft().player);
    }

    public static void setCurrentFrame(float frame) {
        getState(Minecraft.getMinecraft().player).currentFrame = frame;
    }

    public static void toggleAnimation() {
        AnimationState state = getState(Minecraft.getMinecraft().player);
        state.animationPlaying = !state.animationPlaying;
    }

    public static boolean isAnimationPlaying() {
        return getState(Minecraft.getMinecraft().player).animationPlaying;
    }
}
