package hiragi_sayono.custommodelmod.model.mmd;

import hiragi_sayono.custommodelmod.CustomModelMod;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.*;

/**
 * VMDファイルローダー (カメラ・照明対応版)
 * =========================================
 * MikuMikuDance VMD (Vocaloid Motion Data) 形式を完全に読み込む。
 *
 * ■ VMDファイル構造:
 *   [ヘッダー 30B]          → "Vocaloid Motion Data 0002"
 *   [モデル名 20B]          → 対象モデル名 (カメラVMDでは "カメラ・照明")
 *   [ボーンキーフレーム]     → ボーン名, フレーム, 移動, 回転, 補間(64B)
 *   [モーフキーフレーム]     → モーフ名, フレーム, ウェイト
 *   [カメラキーフレーム]     → フレーム, 距離, 位置, 回転, 補間(24B), FOV, パース
 *   [照明キーフレーム]       → フレーム, 色(RGB), 方向(XYZ)
 *
 * ■ 座標系変換 (MMD左手系 → OpenGL右手系):
 *   - 位置: Z反転
 *   - ボーン回転クォータニオン: Z,W反転
 *   - カメラ回転: X,Yはそのまま, Z反転
 *
 * ■ カメラの仕組み (MMD):
 *   - 注視点 (position) + 距離 (distance) + 回転 (rotation) で定義
 *   - 回転はオイラー角 (ラジアン): X=ピッチ, Y=ヨー, Z=ロール
 *   - カメラは注視点から distance だけ後退し、rotation で回転
 */
public class VmdLoader {

    /**
     * VMDファイルを読み込んで VmdMotion を返す
     */
    public static VmdMotion load(File file) {
        VmdMotion motion = new VmdMotion();

        try {
            byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());
            ByteBuffer buf = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN);

            // ---- ヘッダー (30バイト) ----
            byte[] headerBytes = new byte[30];
            buf.get(headerBytes);
            String header = new String(headerBytes, Charset.forName("Shift_JIS")).trim();
            if (!header.startsWith("Vocaloid Motion Data")) {
                throw new IOException("無効なVMDファイル: " + header);
            }

            // ---- モデル名 (20バイト) ----
            byte[] nameBytes = new byte[20];
            buf.get(nameBytes);
            motion.modelName = decodeShiftJIS(nameBytes);

            // ---- ボーンキーフレーム ----
            int boneKeyCount = 0;
            if (buf.remaining() >= 4) {
                boneKeyCount = buf.getInt();
                for (int i = 0; i < boneKeyCount; i++) {
                    BoneKeyframe key = new BoneKeyframe();

                    byte[] boneNameBytes = new byte[15];
                    buf.get(boneNameBytes);
                    key.boneName = decodeShiftJIS(boneNameBytes);

                    key.frameNumber = buf.getInt();

                    // 移動 (Z反転)
                    key.posX = buf.getFloat();
                    key.posY = buf.getFloat();
                    key.posZ = -buf.getFloat();

                    // 回転クォータニオン (Z,W反転)
                    key.rotX = buf.getFloat();
                    key.rotY = -buf.getFloat();  // Y反転 (左手系→右手系)
                    key.rotZ = -buf.getFloat();  // Z反転 (左手系→右手系)
                    key.rotW = buf.getFloat();

                    // 補間パラメータ (64バイト)
                    key.interpolation = new byte[64];
                    buf.get(key.interpolation);

                    motion.boneKeyframes
                            .computeIfAbsent(key.boneName, k -> new ArrayList<>())
                            .add(key);
                }
            }

            // ---- モーフキーフレーム ----
            int morphKeyCount = 0;
            if (buf.remaining() >= 4) {
                morphKeyCount = buf.getInt();
                for (int i = 0; i < morphKeyCount; i++) {
                    MorphKeyframe key = new MorphKeyframe();

                    byte[] morphNameBytes = new byte[15];
                    buf.get(morphNameBytes);
                    key.morphName = decodeShiftJIS(morphNameBytes);

                    key.frameNumber = buf.getInt();
                    key.weight = buf.getFloat();

                    motion.morphKeyframes
                            .computeIfAbsent(key.morphName, k -> new ArrayList<>())
                            .add(key);
                }
            }

            // ---- カメラキーフレーム ----
            int cameraKeyCount = 0;
            if (buf.remaining() >= 4) {
                cameraKeyCount = buf.getInt();
                for (int i = 0; i < cameraKeyCount; i++) {
                    CameraKeyframe key = new CameraKeyframe();

                    key.frameNumber = buf.getInt();

                    // 注視点からの距離 (負の値 = 前方カメラ)
                    key.distance = buf.getFloat();

                    // 注視点の位置 (Z反転)
                    key.posX = buf.getFloat();
                    key.posY = buf.getFloat();
                    key.posZ = -buf.getFloat();

                    // 回転 (オイラー角, ラジアン)
                    // MMDのカメラ回転: X=ピッチ(上下), Y=ヨー(左右), Z=ロール
                    key.rotX = buf.getFloat();   // ピッチ (そのまま)
                    key.rotY = buf.getFloat();   // ヨー (反転: 左手系→右手系)
                    key.rotZ = buf.getFloat();   // ロール

                    // 補間パラメータ (24バイト)
                    // [X補間, Y補間, Z補間, 回転補間, 距離補間, FOV補間] 各4バイト
                    key.interpolation = new byte[24];
                    buf.get(key.interpolation);

                    // 視野角 (FOV, 度)
                    key.fov = buf.getInt();

                    // パースペクティブ (0=ON, 1=OFF)
                    key.perspective = buf.get();

                    motion.cameraKeyframes.add(key);
                }
            }

            // ---- 照明キーフレーム ----
            int lightKeyCount = 0;
            if (buf.remaining() >= 4) {
                lightKeyCount = buf.getInt();
                for (int i = 0; i < lightKeyCount; i++) {
                    LightKeyframe key = new LightKeyframe();

                    key.frameNumber = buf.getInt();

                    // RGB (0.0~1.0)
                    key.colorR = buf.getFloat();
                    key.colorG = buf.getFloat();
                    key.colorB = buf.getFloat();

                    // 方向 (Z反転)
                    key.dirX = buf.getFloat();
                    key.dirY = buf.getFloat();
                    key.dirZ = -buf.getFloat();

                    motion.lightKeyframes.add(key);
                }
            }

            // ---- プロパティキーフレーム (IKオン/オフ等) ----
            if (buf.remaining() >= 4) {
                int propKeyCount = buf.getInt();
                for (int i = 0; i < propKeyCount; i++) {
                    IKStateKeyframe ikState = new IKStateKeyframe();
                    ikState.frameNumber = buf.getInt();
                    ikState.modelVisible = buf.get() != 0;

                    int ikCount = buf.getInt();
                    for (int j = 0; j < ikCount; j++) {
                        byte[] ikNameBytes = new byte[20];
                        buf.get(ikNameBytes);
                        String ikName = decodeShiftJIS(ikNameBytes);
                        boolean enabled = buf.get() != 0;
                        ikState.ikEnabled.put(ikName, enabled);
                    }
                    motion.ikStateKeyframes.add(ikState);
                }
            }

            // ---- ソート ----
            for (List<BoneKeyframe> keys : motion.boneKeyframes.values()) {
                keys.sort(Comparator.comparingInt(k -> k.frameNumber));
            }
            for (List<MorphKeyframe> keys : motion.morphKeyframes.values()) {
                keys.sort(Comparator.comparingInt(k -> k.frameNumber));
            }
            motion.cameraKeyframes.sort(Comparator.comparingInt(k -> k.frameNumber));
            motion.lightKeyframes.sort(Comparator.comparingInt(k -> k.frameNumber));
            motion.ikStateKeyframes.sort(Comparator.comparingInt(k -> k.frameNumber));

            // ---- 最大フレーム数 ----
            motion.maxFrame = 0;
            for (List<BoneKeyframe> keys : motion.boneKeyframes.values()) {
                if (!keys.isEmpty()) {
                    motion.maxFrame = Math.max(motion.maxFrame, keys.get(keys.size() - 1).frameNumber);
                }
            }
            if (!motion.cameraKeyframes.isEmpty()) {
                motion.maxFrame = Math.max(motion.maxFrame,
                        motion.cameraKeyframes.get(motion.cameraKeyframes.size() - 1).frameNumber);
            }

            motion.isValid = true;
            motion.hasCamera = !motion.cameraKeyframes.isEmpty();
            motion.hasBones = !motion.boneKeyframes.isEmpty();

            CustomModelMod.LOGGER.info(
                    "VMDを読み込みました: {} (ボーン: {}キー, モーフ: {}キー, カメラ: {}キー, 照明: {}キー, {}フレーム)",
                    file.getName(), boneKeyCount, morphKeyCount, cameraKeyCount, lightKeyCount, motion.maxFrame);

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("VMDの読み込みに失敗: {}", file.getName(), e);
            motion.isValid = false;
        }

        return motion;
    }

    // ===================================================================
    // データクラス
    // ===================================================================

    /** VMDモーション全体 */
    public static class VmdMotion {
        public String modelName = "";
        public boolean isValid = false;
        public boolean hasCamera = false;
        public boolean hasBones = false;
        public int maxFrame = 0;

        /** ボーン名 → キーフレームリスト */
        public final Map<String, List<BoneKeyframe>> boneKeyframes = new HashMap<>();

        /** モーフ名 → キーフレームリスト */
        public final Map<String, List<MorphKeyframe>> morphKeyframes = new HashMap<>();

        /** カメラキーフレーム (フレーム番号順) */
        public final List<CameraKeyframe> cameraKeyframes = new ArrayList<>();

        /** 照明キーフレーム */
        public final List<LightKeyframe> lightKeyframes = new ArrayList<>();

        /** IK状態キーフレーム */
        public final List<IKStateKeyframe> ikStateKeyframes = new ArrayList<>();

        /**
         * 指定フレームで特定のIKボーンが有効かを返す。
         * キーフレームがない場合は true (デフォルト有効).
         */
        public boolean isIKEnabled(String boneName, float frame) {
            if (ikStateKeyframes.isEmpty()) return true;
            // 現在フレーム以下の最新キーフレームを検索
            IKStateKeyframe active = null;
            for (int i = ikStateKeyframes.size() - 1; i >= 0; i--) {
                if (ikStateKeyframes.get(i).frameNumber <= frame) {
                    active = ikStateKeyframes.get(i);
                    break;
                }
            }
            if (active == null) return true;
            Boolean enabled = active.ikEnabled.get(boneName);
            return enabled == null || enabled;
        }

        // ---- ボーン補間 ----

        /** Check if this motion has keyframes for the given bone name */
        public boolean hasBoneKeys(String boneName) {
            List<BoneKeyframe> keys = boneKeyframes.get(boneName);
            return keys != null && !keys.isEmpty();
        }

        /**
         * Zero-allocation version: writes translation into outTrans and rotation into outRot.
         * Sets outTrans[15] = 1 if pose found, 0 if not found.
         */
        public void getBonePoseInto(String boneName, float frame, float[] outTrans, float[] outRot) {
            List<BoneKeyframe> keys = boneKeyframes.get(boneName);
            if (keys == null || keys.isEmpty()) { outTrans[15] = 0; return; }

            BoneKeyframe k;
            if (frame <= keys.get(0).frameNumber) {
                k = keys.get(0);
                setTransRot(outTrans, outRot, k.posX, k.posY, k.posZ, k.rotX, k.rotY, k.rotZ, k.rotW);
                return;
            }
            int last = keys.size() - 1;
            if (frame >= keys.get(last).frameNumber) {
                k = keys.get(last);
                setTransRot(outTrans, outRot, k.posX, k.posY, k.posZ, k.rotX, k.rotY, k.rotZ, k.rotW);
                return;
            }

            // Binary search for the keyframe pair
            int lo = 0, hi = last;
            while (lo < hi - 1) {
                int mid = (lo + hi) >>> 1;
                if (keys.get(mid).frameNumber <= frame) lo = mid;
                else hi = mid;
            }
            BoneKeyframe k0 = keys.get(lo);
            BoneKeyframe k1 = keys.get(lo + 1);
            float t = (frame - k0.frameNumber) / (float)(k1.frameNumber - k0.frameNumber);

            // ベジエ補間適用
            float tX = t, tY = t, tZ = t, tR = t;
            if (k0.interpolation != null && k0.interpolation.length >= 64) {
                byte[] ip = k0.interpolation;
                tX = bezierBone(ip, 0, 4, 8, 12, t);
                tY = bezierBone(ip, 1, 5, 9, 13, t);
                tZ = bezierBone(ip, 2, 6, 10, 14, t);
                tR = bezierBone(ip, 3, 7, 11, 15, t);
            }

            // Interpolate position with per-axis bezier t
            float px = k0.posX + (k1.posX - k0.posX) * tX;
            float py = k0.posY + (k1.posY - k0.posY) * tY;
            float pz = k0.posZ + (k1.posZ - k0.posZ) * tZ;
            // Slerp quaternion with rotation bezier t
            float dot = k0.rotX*k1.rotX + k0.rotY*k1.rotY + k0.rotZ*k1.rotZ + k0.rotW*k1.rotW;
            float rx1=k1.rotX, ry1=k1.rotY, rz1=k1.rotZ, rw1=k1.rotW;
            if (dot < 0) { rx1=-rx1; ry1=-ry1; rz1=-rz1; rw1=-rw1; dot=-dot; }
            float rx, ry, rz, rw;
            if (dot > 0.9995f) {
                rx = k0.rotX + (rx1-k0.rotX)*tR;
                ry = k0.rotY + (ry1-k0.rotY)*tR;
                rz = k0.rotZ + (rz1-k0.rotZ)*tR;
                rw = k0.rotW + (rw1-k0.rotW)*tR;
            } else {
                float theta = (float)Math.acos(dot);
                float sinT = (float)Math.sin(theta);
                float w0 = (float)Math.sin((1-tR)*theta)/sinT;
                float w1 = (float)Math.sin(tR*theta)/sinT;
                rx = k0.rotX*w0 + rx1*w1;
                ry = k0.rotY*w0 + ry1*w1;
                rz = k0.rotZ*w0 + rz1*w1;
                rw = k0.rotW*w0 + rw1*w1;
            }
            // Normalize quaternion
            float len = (float)Math.sqrt(rx*rx+ry*ry+rz*rz+rw*rw);
            if (len > 0.0001f) { rx/=len; ry/=len; rz/=len; rw/=len; }

            setTransRot(outTrans, outRot, px, py, pz, rx, ry, rz, rw);
        }

        private static void setTransRot(float[] t, float[] r,
                float px, float py, float pz, float rx, float ry, float rz, float rw) {
            // Translation matrix
            t[0]=1;t[1]=0;t[2]=0;t[3]=0;
            t[4]=0;t[5]=1;t[6]=0;t[7]=0;
            t[8]=0;t[9]=0;t[10]=1;t[11]=0;
            t[12]=px;t[13]=py;t[14]=pz;t[15]=1; // t[15]=1 means "pose found"
            // Rotation matrix from quaternion
            float xx=rx*rx, yy=ry*ry, zz=rz*rz;
            float xy=rx*ry, xz=rx*rz, yz=ry*rz;
            float wx=rw*rx, wy=rw*ry, wz=rw*rz;
            r[0]=1-2*(yy+zz);r[1]=2*(xy+wz);  r[2]=2*(xz-wy);  r[3]=0;
            r[4]=2*(xy-wz);  r[5]=1-2*(xx+zz);r[6]=2*(yz+wx);  r[7]=0;
            r[8]=2*(xz+wy);  r[9]=2*(yz-wx);  r[10]=1-2*(xx+yy);r[11]=0;
            r[12]=0;r[13]=0;r[14]=0;r[15]=1;
        }

        public float[] getBonePose(String boneName, float frame) {
            List<BoneKeyframe> keys = boneKeyframes.get(boneName);
            if (keys == null || keys.isEmpty()) return null;

            if (frame <= keys.get(0).frameNumber) {
                BoneKeyframe k = keys.get(0);
                return new float[]{k.posX, k.posY, k.posZ, k.rotX, k.rotY, k.rotZ, k.rotW};
            }
            if (frame >= keys.get(keys.size() - 1).frameNumber) {
                BoneKeyframe k = keys.get(keys.size() - 1);
                return new float[]{k.posX, k.posY, k.posZ, k.rotX, k.rotY, k.rotZ, k.rotW};
            }

            for (int i = 0; i < keys.size() - 1; i++) {
                BoneKeyframe k0 = keys.get(i);
                BoneKeyframe k1 = keys.get(i + 1);
                if (frame >= k0.frameNumber && frame < k1.frameNumber) {
                    float t = (frame - k0.frameNumber) / (float) (k1.frameNumber - k0.frameNumber);
                    return interpolateBone(k0, k1, t);
                }
            }
            return null;
        }

        // ---- モーフ補間 ----

        public float getMorphWeight(String morphName, float frame) {
            List<MorphKeyframe> keys = morphKeyframes.get(morphName);
            if (keys == null || keys.isEmpty()) return 0.0f;

            if (frame <= keys.get(0).frameNumber) return keys.get(0).weight;
            if (frame >= keys.get(keys.size() - 1).frameNumber) return keys.get(keys.size() - 1).weight;

            for (int i = 0; i < keys.size() - 1; i++) {
                MorphKeyframe k0 = keys.get(i);
                MorphKeyframe k1 = keys.get(i + 1);
                if (frame >= k0.frameNumber && frame < k1.frameNumber) {
                    float t = (frame - k0.frameNumber) / (float) (k1.frameNumber - k0.frameNumber);
                    return k0.weight + (k1.weight - k0.weight) * t;
                }
            }
            return 0.0f;
        }

        // ---- カメラ補間 ----

        /**
         * 指定フレームでのカメラ姿勢を取得
         * @return CameraPose (見つからなければ null)
         */
        public CameraPose getCameraPose(float frame) {
            if (cameraKeyframes.isEmpty()) return null;

            if (frame <= cameraKeyframes.get(0).frameNumber) {
                return cameraKeyframes.get(0).toPose();
            }
            if (frame >= cameraKeyframes.get(cameraKeyframes.size() - 1).frameNumber) {
                return cameraKeyframes.get(cameraKeyframes.size() - 1).toPose();
            }

            for (int i = 0; i < cameraKeyframes.size() - 1; i++) {
                CameraKeyframe k0 = cameraKeyframes.get(i);
                CameraKeyframe k1 = cameraKeyframes.get(i + 1);
                if (frame >= k0.frameNumber && frame < k1.frameNumber) {
                    float t = (frame - k0.frameNumber) / (float) (k1.frameNumber - k0.frameNumber);
                    return interpolateCamera(k0, k1, t);
                }
            }
            return null;
        }

        // ---- 照明補間 ----

        /**
         * 指定フレームでの照明を取得
         * @return [r, g, b, dirX, dirY, dirZ] (null = データなし)
         */
        public float[] getLightState(float frame) {
            if (lightKeyframes.isEmpty()) return null;

            if (frame <= lightKeyframes.get(0).frameNumber) {
                LightKeyframe k = lightKeyframes.get(0);
                return new float[]{k.colorR, k.colorG, k.colorB, k.dirX, k.dirY, k.dirZ};
            }
            if (frame >= lightKeyframes.get(lightKeyframes.size() - 1).frameNumber) {
                LightKeyframe k = lightKeyframes.get(lightKeyframes.size() - 1);
                return new float[]{k.colorR, k.colorG, k.colorB, k.dirX, k.dirY, k.dirZ};
            }

            for (int i = 0; i < lightKeyframes.size() - 1; i++) {
                LightKeyframe k0 = lightKeyframes.get(i);
                LightKeyframe k1 = lightKeyframes.get(i + 1);
                if (frame >= k0.frameNumber && frame < k1.frameNumber) {
                    float t = (frame - k0.frameNumber) / (float) (k1.frameNumber - k0.frameNumber);
                    return new float[]{
                            lerp(k0.colorR, k1.colorR, t), lerp(k0.colorG, k1.colorG, t), lerp(k0.colorB, k1.colorB, t),
                            lerp(k0.dirX, k1.dirX, t), lerp(k0.dirY, k1.dirY, t), lerp(k0.dirZ, k1.dirZ, t)
                    };
                }
            }
            return null;
        }
    }

    // ===================================================================
    // キーフレームクラス
    // ===================================================================

    /** ボーンキーフレーム */
    public static class BoneKeyframe {
        public String boneName;
        public int frameNumber;
        public float posX, posY, posZ;
        public float rotX, rotY, rotZ, rotW;
        public byte[] interpolation;
    }

    /** モーフキーフレーム */
    public static class MorphKeyframe {
        public String morphName;
        public int frameNumber;
        public float weight;
    }

    /**
     * カメラキーフレーム
     *
     * MMDのカメラモデル:
     *   カメラは「注視点」を中心にして、そこから「距離」だけ後退し、
     *   「回転」で向きを決定する。
     *   distance は通常 負の値 (カメラが注視点の後ろにある)。
     */
    public static class CameraKeyframe {
        public int frameNumber;

        /** 注視点からの距離 (通常は負の値) */
        public float distance;

        /** 注視点の位置 */
        public float posX, posY, posZ;

        /** 回転 (ラジアン): X=ピッチ, Y=ヨー, Z=ロール */
        public float rotX, rotY, rotZ;

        /** 補間パラメータ (24バイト) */
        public byte[] interpolation;

        /** 視野角 (度) */
        public int fov;

        /** パースペクティブ (0=ON, 1=OFF=平行投影) */
        public byte perspective;

        /** CameraPoseに変換 */
        public CameraPose toPose() {
            CameraPose pose = new CameraPose();
            pose.posX = posX;
            pose.posY = posY;
            pose.posZ = posZ;
            pose.rotX = rotX;
            pose.rotY = rotY;
            pose.rotZ = rotZ;
            pose.distance = distance;
            pose.fov = fov;
            pose.perspective = perspective == 0;
            return pose;
        }
    }

    /** 照明キーフレーム */
    public static class LightKeyframe {
        public int frameNumber;
        public float colorR, colorG, colorB;
        public float dirX, dirY, dirZ;
    }

    /** IK状態キーフレーム (VMDプロパティキーフレーム) */
    public static class IKStateKeyframe {
        public int frameNumber;
        public boolean modelVisible = true;
        /** IKボーン名 → 有効/無効 */
        public final Map<String, Boolean> ikEnabled = new HashMap<>();
    }

    // ===================================================================
    // カメラ姿勢 (補間結果)
    // ===================================================================

    /**
     * 特定フレームでのカメラの状態
     * MMDのカメラ座標系からMinecraft座標系への変換後の値を持つ。
     */
    public static class CameraPose {
        /** 注視点 (Minecraft座標系) */
        public float posX, posY, posZ;

        /** 回転 (ラジアン): X=ピッチ, Y=ヨー, Z=ロール */
        public float rotX, rotY, rotZ;

        /** 注視点からの距離 */
        public float distance;

        /** 視野角 (度) */
        public float fov;

        /** パースペクティブ投影か */
        public boolean perspective;

        /**
         * カメラのワールド位置を計算する
         *
         * カメラ位置 = 注視点 + 距離 × 回転方向
         * MMDのカメラはZ軸負方向を前方とし、距離は通常負。
         *
         * @return [eyeX, eyeY, eyeZ] カメラのワールド座標
         */
        public float[] getEyePosition() {
            // 回転行列を使って「後ろ方向」ベクトルを求める
            float cosX = (float) Math.cos(rotX);
            float sinX = (float) Math.sin(rotX);
            float cosY = (float) Math.cos(rotY);
            float sinY = (float) Math.sin(rotY);

            // MMDカメラ: 注視点から -Z 方向に distance だけ離れる → 回転適用
            // OpenGL変換後: Z軸の向きが反転済み
            float dx = -sinY * cosX * distance;
            float dy = sinX * distance;
            float dz = cosY * cosX * distance;

            return new float[]{posX + dx, posY + dy, posZ + dz};
        }

        /**
         * ピッチ (度) を取得 (Minecraftのカメラ形式)
         * MMDの X回転 (ラジアン) → 度数に変換
         */
        public float getPitchDegrees() {
            return (float) Math.toDegrees(rotX);
        }

        /**
         * ヨー (度) を取得 (Minecraftのカメラ形式)
         * MMDの Y回転 (ラジアン) → 度数に変換して符号調整
         */
        public float getYawDegrees() {
            return (float) Math.toDegrees(-rotY);
        }

        /**
         * ロール (度) を取得
         */
        public float getRollDegrees() {
            return (float) Math.toDegrees(rotZ);
        }
    }

    // ===================================================================
    // 補間
    // ===================================================================

    /** ボーン補間 (位置: 線形, 回転: SLERP) */
    private static float[] interpolateBone(BoneKeyframe k0, BoneKeyframe k1, float t) {
        // VMDボーン補間: 64バイトのうち [X位置, Y位置, Z位置, 回転] 各4バイト
        // レイアウト: [Xx1,Xy1,Xx2,Xy2, Yx1,Yy1,Yx2,Yy2, Zx1,Zy1,Zx2,Zy2, Rx1,Ry1,Rx2,Ry2, ...]
        // 実際のMMDレイアウト: 各行16バイト×4行、使うのは各行の0,4,8,12番目
        float tX = t, tY = t, tZ = t, tR = t;
        if (k0.interpolation != null && k0.interpolation.length >= 64) {
            byte[] ip = k0.interpolation;
            // MMD VMDのbone補間パラメータレイアウト:
            // Row0: X1_x, Y1_x, Z1_x, R1_x, X1_y, Y1_y, Z1_y, R1_y, X2_x, Y2_x, Z2_x, R2_x, X2_y, Y2_y, Z2_y, R2_y
            // (ただし同じ値が4回繰り返されるので先頭行のみ使用)
            tX = bezierBone(ip, 0, 4, 8, 12, t);  // X position
            tY = bezierBone(ip, 1, 5, 9, 13, t);  // Y position
            tZ = bezierBone(ip, 2, 6, 10, 14, t); // Z position
            tR = bezierBone(ip, 3, 7, 11, 15, t); // Rotation
        }
        float px = lerp(k0.posX, k1.posX, tX);
        float py = lerp(k0.posY, k1.posY, tY);
        float pz = lerp(k0.posZ, k1.posZ, tZ);
        float[] rot = slerp(k0.rotX, k0.rotY, k0.rotZ, k0.rotW,
                             k1.rotX, k1.rotY, k1.rotZ, k1.rotW, tR);
        return new float[]{px, py, pz, rot[0], rot[1], rot[2], rot[3]};
    }

    /**
     * VMDボーン補間: 4つのインデックスからベジェ曲線のtを算出
     */
    private static float bezierBone(byte[] ip, int iax, int iay, int ibx, int iby, float t) {
        float ax = (ip[iax] & 0xFF) / 127.0f;
        float ay = (ip[iay] & 0xFF) / 127.0f;
        float bx = (ip[ibx] & 0xFF) / 127.0f;
        float by = (ip[iby] & 0xFF) / 127.0f;
        // 線形 (制御点が対角線上) の場合はそのまま返す
        if (Math.abs(ax - ay) < 0.01f && Math.abs(bx - by) < 0.01f) return t;
        // ニュートン法でベジェのx(s)=tとなるsを求め、y(s)を返す
        // B(s) = 3(1-s)²s·P1 + 3(1-s)s²·P2 + s³  (P0=0, P3=1)
        float s = t;
        for (int i = 0; i < 15; i++) {
            float s2 = s * s, inv = 1 - s, inv2 = inv * inv;
            float sx = 3*inv2*s*ax + 3*inv*s2*bx + s2*s;
            float dx = 3*inv2*ax + 6*inv*s*(bx-ax) + 3*s2*(1-bx);
            if (Math.abs(dx) < 1e-7f) break;
            s -= (sx - t) / dx;
            s = Math.max(0, Math.min(1, s));
        }
        float s2 = s * s, inv = 1 - s, inv2 = inv * inv;
        return 3*inv2*s*ay + 3*inv*s2*by + s2*s;
    }

    /** カメラ補間 (ベジェ補間パラメータ対応) */
    private static CameraPose interpolateCamera(CameraKeyframe k0, CameraKeyframe k1, float t) {
        // 補間パラメータからベジェ t を算出 (各成分ごと)
        float tX = bezierT(k0.interpolation, 0, t);   // X位置
        float tY = bezierT(k0.interpolation, 4, t);   // Y位置
        float tZ = bezierT(k0.interpolation, 8, t);   // Z位置
        float tR = bezierT(k0.interpolation, 12, t);  // 回転
        float tD = bezierT(k0.interpolation, 16, t);  // 距離
        float tF = bezierT(k0.interpolation, 20, t);  // FOV

        CameraPose pose = new CameraPose();
        pose.posX = lerp(k0.posX, k1.posX, tX);
        pose.posY = lerp(k0.posY, k1.posY, tY);
        pose.posZ = lerp(k0.posZ, k1.posZ, tZ);
        pose.rotX = lerp(k0.rotX, k1.rotX, tR);
        pose.rotY = lerp(k0.rotY, k1.rotY, tR);
        pose.rotZ = lerp(k0.rotZ, k1.rotZ, tR);
        pose.distance = lerp(k0.distance, k1.distance, tD);
        pose.fov = lerp(k0.fov, k1.fov, tF);
        pose.perspective = k0.perspective == 0;
        return pose;
    }

    /**
     * VMD補間パラメータからベジェ曲線のtを算出
     *
     * 補間パラメータは 4バイト: [x1, y1, x2, y2] (0~127 → 0.0~1.0に正規化)
     * 3次ベジェ制御点: P0=(0,0), P1=(x1,y1), P2=(x2,y2), P3=(1,1)
     *
     * @param interp 補間バイト配列
     * @param offset 開始オフセット
     * @param t      線形t (0~1)
     * @return ベジェ補間後のt
     */
    private static float bezierT(byte[] interp, int offset, float t) {
        if (interp == null || interp.length < offset + 4) return t;

        float x1 = (interp[offset] & 0xFF) / 127.0f;
        float y1 = (interp[offset + 1] & 0xFF) / 127.0f;
        float x2 = (interp[offset + 2] & 0xFF) / 127.0f;
        float y2 = (interp[offset + 3] & 0xFF) / 127.0f;

        // 線形 (制御点が対角線上) の場合はそのまま返す
        if (Math.abs(x1 - y1) < 0.01f && Math.abs(x2 - y2) < 0.01f) {
            return t;
        }

        // ニュートン法でベジェX(s)=tを満たすsを求める
        float s = t;
        for (int i = 0; i < 8; i++) {
            float bx = bezierValue(x1, x2, s);
            float dx = bezierDerivative(x1, x2, s);
            if (Math.abs(dx) < 1e-6f) break;
            s -= (bx - t) / dx;
            s = Math.max(0, Math.min(1, s));
        }

        // sをY曲線に入れて最終値を取得
        return bezierValue(y1, y2, s);
    }

    /** 3次ベジェ値: B(t) = 3(1-t)²t·p1 + 3(1-t)t²·p2 + t³ */
    private static float bezierValue(float p1, float p2, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        float mt = 1 - t;
        float mt2 = mt * mt;
        return 3 * mt2 * t * p1 + 3 * mt * t2 * p2 + t3;
    }

    /** 3次ベジェの導関数 */
    private static float bezierDerivative(float p1, float p2, float t) {
        float mt = 1 - t;
        return 3 * mt * mt * p1 + 6 * mt * t * (p2 - p1) + 3 * t * t * (1 - p2);
    }

    /** SLERP (球面線形補間) */
    private static float[] slerp(float ax, float ay, float az, float aw,
                                  float bx, float by, float bz, float bw, float t) {
        float dot = ax * bx + ay * by + az * bz + aw * bw;
        if (dot < 0) { bx = -bx; by = -by; bz = -bz; bw = -bw; dot = -dot; }

        float s0, s1;
        if (dot > 0.9995f) {
            s0 = 1.0f - t; s1 = t;
        } else {
            float theta = (float) Math.acos(dot);
            float sinTheta = (float) Math.sin(theta);
            s0 = (float) Math.sin((1.0f - t) * theta) / sinTheta;
            s1 = (float) Math.sin(t * theta) / sinTheta;
        }
        return new float[]{s0 * ax + s1 * bx, s0 * ay + s1 * by, s0 * az + s1 * bz, s0 * aw + s1 * bw};
    }

    /** 線形補間 */
    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    // ===================================================================
    // Shift_JISデコード
    // ===================================================================

    private static String decodeShiftJIS(byte[] bytes) {
        int len = bytes.length;
        for (int i = 0; i < bytes.length; i++) {
            if (bytes[i] == 0) { len = i; break; }
        }
        return new String(bytes, 0, len, Charset.forName("Shift_JIS")).trim();
    }
}
