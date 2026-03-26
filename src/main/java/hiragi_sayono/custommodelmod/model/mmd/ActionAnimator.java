package hiragi_sayono.custommodelmod.model.mmd;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.model.BoneMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

import java.io.File;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * アクションアニメーター
 * =====================
 * Minecraftのプレイヤー状態（歩行・攻撃・ジャンプ等）を検出して、
 * 対応するVMDモーションを切り替えるマネージャー。
 * マルチプレイヤー対応のために、プレイヤー（UUID）ごとの状態を保持する。
 */
public class ActionAnimator {

    public enum PlayerAction {
        IDLE("idle_vmd"), WALK("walk_vmd"), RUN("run_vmd"), SNEAK("sneak_vmd"),
        JUMP("jump_vmd"), SWIM("swim_vmd"), ATTACK("attack_vmd"), DANCE("dance_vmd");
        public final String configKey;
        PlayerAction(String configKey) { this.configKey = configKey; }
    }

    /** プレイヤーごとの状態 */
    public static class ActionState {
        public PlayerAction currentAction = PlayerAction.IDLE;
        public PlayerAction prevAction = PlayerAction.IDLE;
        public VmdLoader.VmdMotion currentActionMotion = null;
        public float actionFrame = 0;
        public long actionLastTime = 0;
        public int attackCooldown = 0;
        public float walkPhase = 0;
        public Map<String, float[]> partRotations = new HashMap<>();
    }

    private static final Map<UUID, ActionState> playerStates = new ConcurrentHashMap<>();

    private static ActionState getState(EntityPlayer player) {
        if (player == null) return new ActionState();
        return playerStates.computeIfAbsent(player.getUniqueID(), k -> new ActionState());
    }

    /** アクションごとにキャッシュされたVMDモーション */
    private static final Map<String, VmdLoader.VmdMotion> actionMotionCache = new ConcurrentHashMap<>();

    /** ダンスモード強制 (コマンドで切り替え) */
    private static boolean forceDance = false;

    // ===================================================================
    // 更新
    // ===================================================================

    public static void update(EntityPlayer player, float partialTicks) {
        if (player == null) return;
        ActionState state = getState(player);
        state.prevAction = state.currentAction;

        if (forceDance) {
            state.currentAction = PlayerAction.DANCE;
        } else if (state.attackCooldown > 0) {
            state.currentAction = PlayerAction.ATTACK;
            state.attackCooldown--;
        } else if (player.isInWater() && player.moveForward != 0) {
            state.currentAction = PlayerAction.SWIM;
        } else if (!player.onGround && player.motionY > 0.1) {
            state.currentAction = PlayerAction.JUMP;
        } else if (player.isSneaking()) {
            state.currentAction = PlayerAction.SNEAK;
        } else if (player.isSprinting()) {
            state.currentAction = PlayerAction.RUN;
        } else if (isMoving(player)) {
            state.currentAction = PlayerAction.WALK;
        } else {
            state.currentAction = PlayerAction.IDLE;
        }

        if (state.currentAction != state.prevAction) {
            onActionChanged(state, state.currentAction);
        }

        updateActionFrame(state);
        updateSimpleAnimation(player, state, partialTicks);
    }

    public static void notifyAttack(EntityPlayer player) {
        if (player != null) {
            getState(player).attackCooldown = 15;
        }
    }

    // ===================================================================
    // アクション切り替え
    // ===================================================================

    private static void onActionChanged(ActionState state, PlayerAction newAction) {
        String vmdFile = BoneMapping.getActionVmd(newAction.configKey);

        if (vmdFile == null || vmdFile.isEmpty()) {
            state.currentActionMotion = null;
            state.actionFrame = 0;
            return;
        }

        state.currentActionMotion = actionMotionCache.get(vmdFile);
        if (state.currentActionMotion == null) {
            // 背景読み込みが間に合っていない、またはファイルが存在しない場合は空にする
            state.actionFrame = 0;
            return;
        }
        state.actionFrame = 0;
        state.actionLastTime = System.currentTimeMillis();
    }

    // ===================================================================
    // 事前非同期読み込み
    // ===================================================================

    public static void preloadAllMotionsAsync() {
        new Thread(() -> {
            for (PlayerAction action : PlayerAction.values()) {
                String vmdFile = BoneMapping.getActionVmd(action.configKey);
                if (vmdFile == null || vmdFile.isEmpty()) continue;

                if (!actionMotionCache.containsKey(vmdFile)) {
                    File file = new File(CustomModelMod.modelDirectory, vmdFile);
                    if (file.exists()) {
                        VmdLoader.VmdMotion m = VmdLoader.load(file);
                        if (m.isValid) {
                            actionMotionCache.put(vmdFile, m);
                            CustomModelMod.LOGGER.info("アクションVMD事前ロード完了: {} ({})", vmdFile, action.name());
                        }
                    }
                }
            }
        }, "CPM-ActionPreload").start();
    }

    private static void updateActionFrame(ActionState state) {
        if (state.currentActionMotion == null || !state.currentActionMotion.isValid) return;

        long now = System.currentTimeMillis();
        if (state.actionLastTime > 0) {
            float delta = (now - state.actionLastTime) / 1000.0f;
            state.actionFrame += delta * 30.0f;
            if (state.currentActionMotion.maxFrame > 0) {
                state.actionFrame %= state.currentActionMotion.maxFrame;
            }
        }
        state.actionLastTime = now;
    }

    // ===================================================================
    // ボーンなしモデル用: 簡易アニメーション
    // ===================================================================

    private static void updateSimpleAnimation(EntityPlayer player, ActionState state, float partialTicks) {
        float limbSwing = player.limbSwing - player.limbSwingAmount * (1.0f - partialTicks);
        float limbSwingAmount = player.prevLimbSwingAmount
                + (player.limbSwingAmount - player.prevLimbSwingAmount) * partialTicks;
        limbSwingAmount = Math.min(limbSwingAmount, 1.0f);

        state.walkPhase = limbSwing;

        float headPitch = interpolate(player.prevRotationPitch, player.rotationPitch, partialTicks);
        float headYawRel = interpolate(player.prevRotationYawHead, player.rotationYawHead, partialTicks)
                - interpolate(player.prevRenderYawOffset, player.renderYawOffset, partialTicks);
        setPartRotation(state, "head", (float) Math.toRadians(headPitch), (float) Math.toRadians(headYawRel), 0);

        float bodyTilt = player.isSneaking() ? 0.4f : 0.0f;
        setPartRotation(state, "body", bodyTilt, 0, 0);

        float armSwing = (float) Math.cos(limbSwing * 0.6662f) * 1.4f * limbSwingAmount;
        float attackSwing = 0;
        if (state.currentAction == PlayerAction.ATTACK) {
            attackSwing = (float) Math.sin(state.attackCooldown / 15.0f * Math.PI) * -1.5f;
        }
        setPartRotation(state, "right_arm", -armSwing + attackSwing, 0, 0);
        setPartRotation(state, "left_arm", armSwing, 0, 0);

        float legSwing = (float) Math.cos(limbSwing * 0.6662f) * 1.4f * limbSwingAmount;
        setPartRotation(state, "right_leg", legSwing, 0, 0);
        setPartRotation(state, "left_leg", -legSwing, 0, 0);
    }

    private static void setPartRotation(ActionState state, String part, float rx, float ry, float rz) {
        state.partRotations.put(part, new float[]{rx, ry, rz});
    }

    // ===================================================================
    // 外部アクセス
    // ===================================================================

    public static PlayerAction getCurrentAction(EntityPlayer player) {
        return getState(player).currentAction;
    }

    public static PlayerAction getCurrentAction() {
        return getCurrentAction(Minecraft.getMinecraft().player);
    }

    public static VmdLoader.VmdMotion getActionMotion(EntityPlayer player) {
        return getState(player).currentActionMotion;
    }

    public static VmdLoader.VmdMotion getActionMotion() {
        return getActionMotion(Minecraft.getMinecraft().player);
    }

    public static float getActionFrame(EntityPlayer player) {
        return getState(player).actionFrame;
    }

    public static float getActionFrame() {
        return getActionFrame(Minecraft.getMinecraft().player);
    }

    public static float[] getPartRotation(EntityPlayer player, String mcPart) {
        return getState(player).partRotations.get(mcPart);
    }

    private static boolean isMoving(EntityPlayer player) {
        return player.moveForward != 0 || player.moveStrafing != 0;
    }

    private static float interpolate(float prev, float current, float partialTicks) {
        return prev + (current - prev) * partialTicks;
    }

    public static void setForceDance(boolean dance) {
        forceDance = dance;
        if (dance) {
            // 全プレイヤーのステータスをDANCEにするか？
            // 簡易的に自分だけにするか、新規状態取得時にDANCEへ遷移する
        }
    }

    public static boolean isForceDance() { return forceDance; }

    public static void clearCache() {
        actionMotionCache.clear();
        playerStates.clear();
    }
}
