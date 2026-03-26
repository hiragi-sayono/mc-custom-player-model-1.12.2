package hiragi_sayono.custommodelmod.model.mmd;

import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;

import java.util.ArrayList;
import java.util.List;

/**
 * 簡易スプリングボーンシミュレーター (physicsMode=1)
 *
 * PMXの剛体データから物理ボーン（physicsMode=1 or 2）を特定し、
 * VRM SpringBone 方式のバネ＋ダンパーモデルで慣性揺れをシミュレーション。
 * Bullet Physics を使わない軽量実装。
 */
public class SpringBoneSimulator {

    /** 物理ボーンの状態 */
    private static class PhysicsBone {
        int boneIndex;
        float restX, restY, restZ;     // バインドポーズでのワールド位置
        float curX, curY, curZ;        // 現在のワールド位置
        float prevX, prevY, prevZ;     // 前フレームの位置
        float tailLength;              // ボーンの長さ
        int parentBoneIndex;           // 親ボーンインデックス
        float stiffness;               // 個別バネ剛性
        float damping;                 // 個別減衰率
        float collisionRadius;         // 衝突判定半径
    }

    private final List<PhysicsBone> physicsBones = new ArrayList<>();
    private boolean initialized = false;
    private long lastTimeNanos = 0;

    /**
     * モデルデータから物理ボーンを初期化。
     * PMXの剛体データでphysicsMode=1(物理演算) or 2(物理+ボーン位置合わせ) のものを対象にする。
     */
    public void init(ModelData model) {
        physicsBones.clear();
        initialized = false;

        if (model.rigidBodies.isEmpty() || model.bones.isEmpty()) return;

        for (ModelData.RigidBody rb : model.rigidBodies) {
            // ボーン追従 (physicsMode=0) はスキップ
            if (rb.physicsMode == 0) continue;
            if (rb.boneIndex < 0 || rb.boneIndex >= model.bones.size()) continue;

            ModelData.Bone bone = model.bones.get(rb.boneIndex);
            PhysicsBone pb = new PhysicsBone();
            pb.boneIndex = rb.boneIndex;
            pb.restX = bone.posX;
            pb.restY = bone.posY;
            pb.restZ = bone.posZ;
            pb.curX = bone.posX;
            pb.curY = bone.posY;
            pb.curZ = bone.posZ;
            pb.prevX = bone.posX;
            pb.prevY = bone.posY;
            pb.prevZ = bone.posZ;
            pb.parentBoneIndex = bone.parentIndex;

            // ボーンの長さを推定 (子ボーンまでの距離 or デフォルト)
            pb.tailLength = estimateBoneLength(model, rb.boneIndex);

            // 剛体名からスカート・髪を判別してバネ定数を設定
            String name = rb.name.toLowerCase();
            if (name.contains("髪") || name.contains("hair") || name.contains("kami")) {
                pb.stiffness = ModConfig.physicsHairStiffness;
            } else if (name.contains("スカート") || name.contains("skirt") || name.contains("すかーと")) {
                pb.stiffness = ModConfig.physicsSkirtStiffness;
            } else {
                pb.stiffness = ModConfig.physicsStiffness;
            }
            pb.damping = ModConfig.physicsDamping;
            pb.collisionRadius = ModConfig.physicsCollisionRadius;

            physicsBones.add(pb);
        }

        initialized = !physicsBones.isEmpty();
        lastTimeNanos = System.nanoTime();
    }

    /**
     * 毎フレーム呼び出されるシミュレーション。
     * ボーンのワールド行列を受け取り、物理ボーンの位置を更新して
     * ローカル行列を上書きする。
     *
     * @param model         モデルデータ
     * @param worldMatrices 現在のボーンワールド行列 (BoneAnimator.animate後)
     * @param localMatrices ローカル行列 (物理結果で上書き)
     */
    public void simulate(ModelData model, float[][] worldMatrices, float[][] localMatrices) {
        if (!initialized || ModConfig.physicsMode == 0) return;

        long now = System.nanoTime();
        float deltaTime = (now - lastTimeNanos) / 1_000_000_000.0f;
        lastTimeNanos = now;

        // フレーム飛びガード
        if (deltaTime <= 0 || deltaTime > 0.5f) {
            deltaTime = 1.0f / ModConfig.physicsFps;
        }

        // サブステッピング
        float stepDt = 1.0f / ModConfig.physicsFps;
        int steps = Math.min((int)(deltaTime / stepDt) + 1, ModConfig.physicsMaxSteps);
        float dt = deltaTime / steps;

        float gravity = ModConfig.physicsGravity;
        float windX = ModConfig.physicsWindX * ModConfig.physicsWindStrength;
        float windY = ModConfig.physicsWindY * ModConfig.physicsWindStrength;
        float windZ = ModConfig.physicsWindZ * ModConfig.physicsWindStrength;

        for (int step = 0; step < steps; step++) {
            for (PhysicsBone pb : physicsBones) {
                if (pb.boneIndex < 0 || pb.boneIndex >= worldMatrices.length) continue;

                // 親ボーンのワールド位置を取得
                float parentX = 0, parentY = 0, parentZ = 0;
                if (pb.parentBoneIndex >= 0 && pb.parentBoneIndex < worldMatrices.length) {
                    float[] pm = worldMatrices[pb.parentBoneIndex];
                    parentX = pm[12];
                    parentY = pm[13];
                    parentZ = pm[14];
                }

                // Verlet積分
                float newX = pb.curX + (pb.curX - pb.prevX) * (1.0f - pb.damping)
                           + gravity * 0.001f * dt * dt  // 重力
                           + windX * dt * dt;             // 風力
                float newY = pb.curY + (pb.curY - pb.prevY) * (1.0f - pb.damping)
                           + gravity * dt * dt * 0.5f;    // Y方向に重力
                float newZ = pb.curZ + (pb.curZ - pb.prevZ) * (1.0f - pb.damping)
                           + windZ * dt * dt;

                // バネ復元力 (目標位置=現在のボーンワールド位置)
                float[] wm = worldMatrices[pb.boneIndex];
                float targetX = wm[12], targetY = wm[13], targetZ = wm[14];
                newX += (targetX - newX) * pb.stiffness * dt;
                newY += (targetY - newY) * pb.stiffness * dt;
                newZ += (targetZ - newZ) * pb.stiffness * dt;

                // 距離制約 (ボーンの長さを維持)
                float dx = newX - parentX, dy = newY - parentY, dz = newZ - parentZ;
                float dist = (float)Math.sqrt(dx*dx + dy*dy + dz*dz);
                if (dist > 0.0001f && pb.tailLength > 0) {
                    float scale = pb.tailLength / dist;
                    newX = parentX + dx * scale;
                    newY = parentY + dy * scale;
                    newZ = parentZ + dz * scale;
                }

                // 簡易衝突 (体の中心軸との球体衝突)
                if (pb.collisionRadius > 0) {
                    // モデル中心 (0,0,0) からの距離で簡易判定
                    float cdist = (float)Math.sqrt(newX*newX + newZ*newZ);
                    if (cdist < pb.collisionRadius && cdist > 0.0001f) {
                        float push = pb.collisionRadius / cdist;
                        newX *= push;
                        newZ *= push;
                    }
                }

                pb.prevX = pb.curX; pb.prevY = pb.curY; pb.prevZ = pb.curZ;
                pb.curX = newX; pb.curY = newY; pb.curZ = newZ;
            }
        }

        // 物理ボーンの位置からローカル行列を逆算して上書き
        for (PhysicsBone pb : physicsBones) {
            if (pb.boneIndex < 0 || pb.boneIndex >= localMatrices.length) continue;

            // 親のワールド行列からの相対位置を計算
            if (pb.parentBoneIndex >= 0 && pb.parentBoneIndex < worldMatrices.length) {
                float[] pm = worldMatrices[pb.parentBoneIndex];
                // 簡易: ローカル行列の平行移動成分だけを上書き
                // 回転はボーン方向ベクトルから算出
                float dx = pb.curX - pm[12];
                float dy = pb.curY - pm[13];
                float dz = pb.curZ - pm[14];

                // ローカル行列の平行移動を更新
                localMatrices[pb.boneIndex][12] = dx;
                localMatrices[pb.boneIndex][13] = dy;
                localMatrices[pb.boneIndex][14] = dz;
            }
        }
    }

    /**
     * 物理状態をリセット (モデル変更時やテレポート時)
     */
    public void reset(ModelData model) {
        for (PhysicsBone pb : physicsBones) {
            if (pb.boneIndex >= 0 && pb.boneIndex < model.bones.size()) {
                ModelData.Bone bone = model.bones.get(pb.boneIndex);
                pb.curX = bone.posX; pb.curY = bone.posY; pb.curZ = bone.posZ;
                pb.prevX = bone.posX; pb.prevY = bone.posY; pb.prevZ = bone.posZ;
            }
        }
        lastTimeNanos = System.nanoTime();
    }

    /**
     * ボーンの長さを推定 (最初の子ボーンまでの距離)
     */
    private static float estimateBoneLength(ModelData model, int boneIndex) {
        ModelData.Bone bone = model.bones.get(boneIndex);
        // 子ボーンを探す
        for (int i = 0; i < model.bones.size(); i++) {
            if (model.bones.get(i).parentIndex == boneIndex) {
                ModelData.Bone child = model.bones.get(i);
                float dx = child.posX - bone.posX;
                float dy = child.posY - bone.posY;
                float dz = child.posZ - bone.posZ;
                float len = (float)Math.sqrt(dx*dx + dy*dy + dz*dz);
                if (len > 0.001f) return len;
            }
        }
        return 0.1f; // デフォルト長
    }

    public boolean isInitialized() {
        return initialized;
    }
}
