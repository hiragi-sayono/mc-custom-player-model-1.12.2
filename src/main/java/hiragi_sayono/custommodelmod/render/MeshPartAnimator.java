package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.model.BoneMapping;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.mmd.ActionAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;

/**
 * メッシュパーツアニメーター
 * ========================
 * ボーンを持たないモデル (OBJ/glTF) に対して、
 * メッシュ(グループ)単位でMinecraftのアニメーションを適用する。
 *
 * ■ 仕組み:
 *   1. BoneMapping でメッシュ名とMCパーツ(head, right_arm等)の対応を取得
 *   2. ActionAnimator から各パーツの回転角度を取得
 *   3. メッシュ描画時にGLの変換行列でピボット回転を適用
 *
 * ■ 使い方 (CustomPlayerRenderer から):
 *   for (Mesh mesh : model.meshes) {
 *       MeshPartAnimator.beginMeshTransform(mesh, model);
 *       renderMesh(mesh, ...);
 *       MeshPartAnimator.endMeshTransform(mesh, model);
 *   }
 *
 * ■ ピボットポイント:
 *   各パーツが回転する中心点。bone_mapping.properties の [pivots] で設定。
 *   例: 右腕のピボットは肩の位置に設定する。
 *   未設定の場合はメッシュの重心を推定して使用。
 */
public class MeshPartAnimator {

    /**
     * メッシュ描画前に呼ぶ。対応するMCパーツがあれば回転変換を適用する。
     *
     * @param mesh  描画するメッシュ
     * @param model モデル全体
     * @return true: 変換が適用された (endMeshTransformを呼ぶ必要あり)
     */
    public static boolean beginMeshTransform(ModelData.Mesh mesh, ModelData model) {
        // ボーン付きモデルはBoneAnimatorが処理するのでスキップ
        if (model.hasSkeleton) return false;

        // このメッシュに対応するMCパーツを探す
        String mcPart = findMcPartForMesh(mesh.name);
        if (mcPart == null) return false;

        // ActionAnimator から回転を取得
        float[] rot = ActionAnimator.getPartRotation(Minecraft.getMinecraft().player, mcPart);
        if (rot == null) return false;
        if (rot[0] == 0 && rot[1] == 0 && rot[2] == 0) return false;

        // ピボットポイント
        float[] pivot = BoneMapping.getPivot(mcPart);
        if (pivot == null) {
            // 未設定: メッシュの重心を推定
            pivot = estimateMeshCenter(mesh);
        }

        // ---- GL変換: ピボット中心で回転 ----
        GlStateManager.pushMatrix();

        // 1. ピボットへ移動
        GlStateManager.translate(pivot[0], pivot[1], pivot[2]);

        // 2. 回転 (XYZ オイラー)
        if (rot[0] != 0) GlStateManager.rotate((float) Math.toDegrees(rot[0]), 1, 0, 0);
        if (rot[1] != 0) GlStateManager.rotate((float) Math.toDegrees(rot[1]), 0, 1, 0);
        if (rot[2] != 0) GlStateManager.rotate((float) Math.toDegrees(rot[2]), 0, 0, 1);

        // 3. ピボットから戻す
        GlStateManager.translate(-pivot[0], -pivot[1], -pivot[2]);

        return true;
    }

    /**
     * メッシュ描画後に呼ぶ。beginMeshTransform が true を返した場合のみ。
     */
    public static void endMeshTransform() {
        GlStateManager.popMatrix();
    }

    // ===================================================================
    // パーツ検索
    // ===================================================================

    /**
     * メッシュ名に対応するMCパーツ名を探す。
     * BoneMappingの設定を逆引きする。
     */
    private static String findMcPartForMesh(String meshName) {
        if (meshName == null || meshName.isEmpty()) return null;

        for (String mcPart : BoneMapping.MC_PARTS) {
            String mapped = BoneMapping.getModelPartName(mcPart);
            if (mapped != null && !mapped.isEmpty()) {
                // 完全一致 or 大文字小文字無視
                if (mapped.equals(meshName) || mapped.equalsIgnoreCase(meshName)) {
                    return mcPart;
                }
                // 部分一致 (メッシュ名が "RightArm_mesh" で mapped が "RightArm" など)
                if (meshName.toLowerCase().contains(mapped.toLowerCase())) {
                    return mcPart;
                }
            }
        }
        return null;
    }

    // ===================================================================
    // ユーティリティ
    // ===================================================================

    /**
     * メッシュの頂点の重心を推定してピボットとして使う
     */
    private static float[] estimateMeshCenter(ModelData.Mesh mesh) {
        if (mesh.positions == null || mesh.positions.length < 3) {
            return new float[]{0, 0, 0};
        }

        float sumX = 0, sumY = 0, sumZ = 0;
        // 最大Y (上端) を見つけてピボットにする方が関節っぽい
        float maxY = Float.NEGATIVE_INFINITY;
        int count = mesh.vertexCount > 0 ? mesh.vertexCount : mesh.positions.length / 3;

        for (int i = 0; i < count; i++) {
            float x = mesh.positions[i * 3];
            float y = mesh.positions[i * 3 + 1];
            float z = mesh.positions[i * 3 + 2];
            sumX += x;
            sumY += y;
            sumZ += z;
            if (y > maxY) maxY = y;
        }

        // パーツの上端寄りをピボットにする（腕や脚の付け根に近い）
        float cx = sumX / count;
        float cz = sumZ / count;
        float pivotY = (sumY / count + maxY) / 2.0f; // 重心と上端の中間

        return new float[]{cx, pivotY, cz};
    }
}
