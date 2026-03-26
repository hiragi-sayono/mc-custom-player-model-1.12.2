package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.model.mmd.VmdLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * カメラモーションハンドラ
 * =======================
 * VMDのカメラキーフレームデータをMinecraftのカメラに適用する。
 *
 * ■ 仕組み:
 *   1. ModelManager からカメラモーション (VMD) を取得
 *   2. 現在のアニメーションフレームに対応するカメラ姿勢を補間
 *   3. Forgeの EntityViewRenderEvent でカメラ位置・回転・FOVを上書き
 *
 * ■ MMDカメラ → Minecraftカメラの変換:
 *   MMD: 注視点 + 距離 + 回転 (ラジアン, オイラー角)
 *   MC:  プレイヤー相対位置 + Yaw/Pitch (度) + FOV
 *
 * ■ カメラの座標系:
 *   カメラ位置はプレイヤー位置を原点として、MMDモデルと同じスケールで配置。
 *   configの cameraScale でスケール調整が可能。
 *
 * ■ イベント:
 *   - EntityViewRenderEvent.CameraSetup → Yaw, Pitch, Roll
 *   - EntityViewRenderEvent.FOVModifier → FOV
 *   - RenderWorldLastEvent → カメラ位置の移動 (GL変換)
 */
public class CameraMotionHandler {

    /** カメラモーション再生中か */
    private static boolean cameraActive = false;

    /** 現在のカメラ姿勢 (毎フレーム更新) */
    private static VmdLoader.CameraPose currentPose = null;

    /** 前フレームの姿勢 (スムージング用) */
    private static VmdLoader.CameraPose prevPose = null;

    // ===================================================================
    // 更新 (CustomPlayerRenderer から毎フレーム呼ばれる)
    // ===================================================================

    /**
     * カメラモーションを更新する。
     * アニメーションの現在フレームに合わせてカメラ姿勢を取得。
     */
    public static void update(float partialTicks) {
        if (!ModConfig.cameraEnabled || !ModelManager.hasCameraMotion()) {
            cameraActive = false;
            currentPose = null;
            return;
        }

        VmdLoader.VmdMotion cameraMotion = ModelManager.getCameraMotion();
        if (cameraMotion == null) {
            cameraActive = false;
            return;
        }

        float frame = ModelManager.getCurrentFrame();
        prevPose = currentPose;
        currentPose = cameraMotion.getCameraPose(frame);
        cameraActive = (currentPose != null);
    }

    // ===================================================================
    // Forge イベント
    // ===================================================================

    /**
     * カメラの回転 (Yaw, Pitch, Roll) を上書きする
     */
    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
        if (!cameraActive || currentPose == null) return;

        EntityPlayer player = Minecraft.getMinecraft().player;
        if (player == null) return;

        // カメラの回転を設定
        event.setPitch(currentPose.getPitchDegrees());
        event.setYaw(currentPose.getYawDegrees() + ModConfig.cameraOffsetYaw);
        event.setRoll(currentPose.getRollDegrees());

        // カメラ位置の移動 (プレイヤー相対)
        // EntityViewRenderEvent.CameraSetup ではGL変換でカメラ位置を移動
        float scale = ModConfig.modelScale * ModConfig.cameraScale;

        float[] eye = currentPose.getEyePosition();
        float camX = eye[0] * scale + ModConfig.cameraOffsetX;
        float camY = eye[1] * scale + ModConfig.cameraOffsetY;
        float camZ = eye[2] * scale + ModConfig.cameraOffsetZ;

        // プレイヤー位置からの相対でカメラを配置
        // OpenGLの変換行列で位置をオフセット
        GlStateManager.translate(-camX, -camY, -camZ);
    }

    /**
     * FOVを上書きする
     */
    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onFOVModifier(EntityViewRenderEvent.FOVModifier event) {
        if (!cameraActive || currentPose == null) return;

        // VMDのFOV (度) をそのまま適用
        // MinecraftのデフォルトFOVは70
        if (currentPose.fov > 0 && currentPose.fov < 180) {
            event.setFOV(currentPose.fov);
        }
    }

    // ===================================================================
    // 状態
    // ===================================================================

    public static boolean isCameraActive() {
        return cameraActive;
    }

    public static VmdLoader.CameraPose getCurrentPose() {
        return currentPose;
    }

    /**
     * カメラモーションの再生を開始/停止する
     */
    public static void setEnabled(boolean enabled) {
        ModConfig.cameraEnabled = enabled;
        if (!enabled) {
            cameraActive = false;
            currentPose = null;
        }
    }
}
