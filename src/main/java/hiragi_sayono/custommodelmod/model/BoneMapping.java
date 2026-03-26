package hiragi_sayono.custommodelmod.model;

import hiragi_sayono.custommodelmod.CustomModelMod;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ボーンマッピング
 * ================
 * Minecraftのプレイヤーアクション（歩行、攻撃、スニークなど）を
 * 3Dモデルのメッシュ名やボーン名に対応付ける。
 *
 * ■ 目的:
 *   PMXモデルはMMDボーン構造を持つので、そのまま歩行・攻撃等のVMDを適用できる。
 *   OBJ/glTFなどボーンを持たないモデルでは、メッシュ(グループ)名を
 *   Minecraftの体パーツに手動で対応付けることで、簡易的なアニメーションを実現する。
 *
 * ■ 設定ファイル: .minecraft/custommodelmod/bone_mapping.properties
 *   手動で編集するか、/cpm mapping コマンドで設定する。
 *
 * ■ マッピングの仕組み:
 *   [Minecraftパーツ名] = [モデルのメッシュ名 or ボーン名]
 *
 *   Minecraftパーツ:
 *     head        → 頭 (視線方向に回転)
 *     body        → 胴体
 *     right_arm   → 右腕 (攻撃・アイテム使用で振る)
 *     left_arm    → 左腕
 *     right_leg   → 右脚 (歩行で振る)
 *     left_leg    → 左脚
 *
 *   MMDボーン名の例 (標準的なPMXモデル):
 *     head=頭        (または head=Head)
 *     body=上半身     (または body=UpperBody)
 *     right_arm=右腕  (または right_arm=RightArm)
 *     left_arm=左腕
 *     right_leg=右足  (または right_leg=RightLeg)
 *     left_leg=左足
 *
 *   OBJ/glTFのメッシュ名の例:
 *     head=Head_mesh
 *     body=Body_mesh
 *     right_arm=Arm_R
 *     ...
 *
 * ■ VMDモーションファイルのアクション対応:
 *   [Minecraftアクション] = [VMDファイル名]
 *
 *   アクション:
 *     idle_vmd      → 待機モーション
 *     walk_vmd      → 歩行モーション
 *     run_vmd       → ダッシュモーション
 *     sneak_vmd     → スニークモーション
 *     attack_vmd    → 攻撃モーション
 *     jump_vmd      → ジャンプモーション
 *     swim_vmd      → 水泳モーション
 *     dance_vmd     → ダンスモーション (config の vmdFileName)
 *
 *   例:
 *     walk_vmd=walk_loop.vmd
 *     attack_vmd=punch.vmd
 *     idle_vmd=breathing.vmd
 */
public class BoneMapping {

    // ===================================================================
    // Minecraftのパーツ名定義
    // ===================================================================

    /** Minecraftの体パーツ名 (拡張: ダンスVMD対応) */
    public static final String[] MC_PARTS = {
            "center", "groove", "lower_body",
            "head", "neck", "body", "chest",
            "right_shoulder", "right_arm", "right_elbow", "right_wrist",
            "left_shoulder", "left_arm", "left_elbow", "left_wrist",
            "right_leg", "right_knee", "right_ankle", "right_toe",
            "left_leg", "left_knee", "left_ankle", "left_toe",
    };

    /** Minecraftのアクション名 */
    public static final String[] MC_ACTIONS = {
            "idle_vmd", "walk_vmd", "run_vmd", "sneak_vmd",
            "attack_vmd", "jump_vmd", "swim_vmd", "dance_vmd"
    };

    /** よく使われるMMDボーン名 (日本語/英語) のデフォルトマッピング */
    private static final String[][] DEFAULT_MMD_BONE_MAP = {
            {"center",         "\u30bb\u30f3\u30bf\u30fc", "Center", "hips"},
            {"groove",         "\u30b0\u30eb\u30fc\u30d6", "Groove"},
            {"lower_body",     "\u4e0b\u534a\u8eab", "LowerBody"},
            {"head",           "\u982d",     "Head",     "head"},
            {"neck",           "\u9996",     "Neck",     "neck"},
            {"body",           "\u4e0a\u534a\u8eab",  "UpperBody", "spine"},
            {"chest",          "\u4e0a\u534a\u8eab2", "UpperBody2", "chest"},
            {"right_shoulder", "\u53f3\u80a9", "RightShoulder", "rightShoulder"},
            {"right_arm",      "\u53f3\u8155", "RightArm",  "rightUpperArm"},
            {"right_elbow",    "\u53f3\u3072\u3058", "RightElbow", "rightLowerArm"},
            {"right_wrist",    "\u53f3\u624b\u9996", "RightWrist", "rightHand"},
            {"left_shoulder",  "\u5de6\u80a9", "LeftShoulder", "leftShoulder"},
            {"left_arm",       "\u5de6\u8155", "LeftArm",   "leftUpperArm"},
            {"left_elbow",     "\u5de6\u3072\u3058", "LeftElbow", "leftLowerArm"},
            {"left_wrist",     "\u5de6\u624b\u9996", "LeftWrist", "leftHand"},
            {"right_leg",      "\u53f3\u8db3", "RightLeg",  "rightUpperLeg"},
            {"right_knee",     "\u53f3\u3072\u3056", "RightKnee", "rightLowerLeg"},
            {"right_ankle",    "\u53f3\u8db3\u9996", "RightAnkle", "rightFoot"},
            {"right_toe",      "\u53f3\u3064\u307e\u5148", "RightToe", "rightToes"},
            {"left_leg",       "\u5de6\u8db3", "LeftLeg",   "leftUpperLeg"},
            {"left_knee",      "\u5de6\u3072\u3056", "LeftKnee", "leftLowerLeg"},
            {"left_ankle",     "\u5de6\u8db3\u9996", "LeftAnkle", "leftFoot"},
            {"left_toe",       "\u5de6\u3064\u307e\u5148", "LeftToe", "leftToes"},
    };

    // ===================================================================
    // マッピングデータ
    // ===================================================================

    /** パーツマッピング: MCパーツ名 → モデルのメッシュ名 or ボーン名 */
    private static final Map<String, String> partMapping = new ConcurrentHashMap<>();

    /** アクションVMDマッピング: アクション名 → VMDファイル名 */
    private static final Map<String, String> actionVmdMapping = new ConcurrentHashMap<>();

    /** モデルのパーツにピボット(回転中心)を設定: パーツ名 → [x, y, z] */
    private static final Map<String, float[]> pivotPoints = new ConcurrentHashMap<>();

    /** 読み込み済みか */
    private static boolean loaded = false;

    // ===================================================================
    // 読み込み・保存
    // ===================================================================

    /**
     * マッピングファイルを読み込む。
     * ファイルがなければデフォルト値で作成する。
     */
    public static void load() {
        File mappingFile = getMappingFile();

        if (!mappingFile.exists()) {
            // デフォルトファイルを生成
            createDefaultMapping();
            save();
            loaded = true;
            return;
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(mappingFile), "UTF-8"))) {

            String line;
            String currentSection = "";

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                // セクション検出
                if (line.startsWith("[") && line.endsWith("]")) {
                    currentSection = line.substring(1, line.length() - 1).toLowerCase();
                    continue;
                }

                // key=value パース
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();

                switch (currentSection) {
                    case "parts":
                        if (Arrays.asList(MC_PARTS).contains(key)) {
                            partMapping.put(key, value);
                        } else {
                            CustomModelMod.LOGGER.warn("無効なパーツ名のためスキップしました: {}", key);
                        }
                        break;
                    case "actions":
                        if (Arrays.asList(MC_ACTIONS).contains(key)) {
                            actionVmdMapping.put(key, value);
                        } else {
                            CustomModelMod.LOGGER.warn("無効なアクション名のためスキップしました: {}", key);
                        }
                        break;
                    case "pivots":
                        if (Arrays.asList(MC_PARTS).contains(key)) {
                            String[] xyz = value.split(",");
                            if (xyz.length >= 3) {
                                try {
                                    pivotPoints.put(key, new float[]{
                                            Float.parseFloat(xyz[0].trim()),
                                            Float.parseFloat(xyz[1].trim()),
                                            Float.parseFloat(xyz[2].trim())
                                    });
                                } catch (NumberFormatException ignored) {}
                            }
                        } else {
                             CustomModelMod.LOGGER.warn("無効なピボットパーツ名のためスキップしました: {}", key);
                        }
                        break;
                }
            }

            loaded = true;
            CustomModelMod.LOGGER.info("ボーンマッピングを読み込みました: {} パーツ, {} アクション",
                    partMapping.size(), actionVmdMapping.size());

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("ボーンマッピングの読み込みに失敗", e);
            createDefaultMapping();
            loaded = true;
        }
    }

    /**
     * 現在のマッピングをファイルに保存する
     */
    public static void save() {
        File mappingFile = getMappingFile();

        try (PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(mappingFile), "UTF-8"))) {

            writer.println("# =============================================");
            writer.println("# Custom Player Model - ボーンマッピング設定");
            writer.println("# =============================================");
            writer.println("#");
            writer.println("# [parts] セクション:");
            writer.println("#   Minecraftのパーツ名 = モデルのメッシュ名 or ボーン名");
            writer.println("#   ボーンがないモデル(OBJ/glTF)の場合はメッシュ(グループ)名を指定");
            writer.println("#   PMXモデルの場合はボーン名(日本語 or 英語)を指定");
            writer.println("#");
            writer.println("# [actions] セクション:");
            writer.println("#   Minecraftのアクション = VMDファイル名");
            writer.println("#   custommodelmod/ フォルダ内のVMDファイルを指定");
            writer.println("#");
            writer.println("# [pivots] セクション:");
            writer.println("#   パーツ名 = x,y,z (回転中心座標, モデル空間)");
            writer.println("#   OBJ/glTFでメッシュを回転させるときの中心点");
            writer.println("#   PMXではボーン位置が使われるので通常不要");
            writer.println();

            writer.println("[parts]");
            for (Map.Entry<String, String> e : partMapping.entrySet()) {
                writer.println(e.getKey() + "=" + e.getValue());
            }

            writer.println();
            writer.println("[actions]");
            for (Map.Entry<String, String> e : actionVmdMapping.entrySet()) {
                writer.println(e.getKey() + "=" + e.getValue());
            }

            writer.println();
            writer.println("[pivots]");
            writer.println("# OBJ/glTFモデルの場合、パーツの回転中心をモデル座標で指定");
            writer.println("# 例: right_arm=0.5,1.2,0.0");
            for (Map.Entry<String, float[]> e : pivotPoints.entrySet()) {
                float[] v = e.getValue();
                writer.println(String.format("%s=%.4f,%.4f,%.4f", e.getKey(), v[0], v[1], v[2]));
            }

            CustomModelMod.LOGGER.info("ボーンマッピングを保存しました: {}", mappingFile.getAbsolutePath());

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("ボーンマッピングの保存に失敗", e);
        }
    }

    /**
     * デフォルトのMMDボーンマッピングを設定
     */
    private static void createDefaultMapping() {
        partMapping.clear();
        actionVmdMapping.clear();
        pivotPoints.clear();

        for (String[] def : DEFAULT_MMD_BONE_MAP) {
            partMapping.put(def[0], def[1]);
        }

        // アクションVMDはデフォルトで空（ユーザーが設定）
        for (String action : MC_ACTIONS) {
            actionVmdMapping.put(action, "");
        }
    }

    /**
     * マッピングをデフォルトにリセットして保存
     */
    public static void resetToDefault() {
        createDefaultMapping();
        save();
    }

    // ===================================================================
    // マッピング取得
    // ===================================================================

    /**
     * MCパーツ名に対応するモデルのボーン/メッシュ名を取得
     */
    public static String getModelPartName(String mcPart) {
        if (!loaded) load();
        return partMapping.getOrDefault(mcPart, "");
    }

    /**
     * MCアクションに対応するVMDファイル名を取得
     */
    public static String getActionVmd(String action) {
        if (!loaded) load();
        return actionVmdMapping.getOrDefault(action, "");
    }

    /**
     * パーツのピボットポイントを取得
     * @return [x, y, z] or null
     */
    public static float[] getPivot(String mcPart) {
        if (!loaded) load();
        return pivotPoints.get(mcPart);
    }

    /**
     * パーツマッピングを設定
     */
    public static void setPartMapping(String mcPart, String modelName) {
        if (!loaded) load();
        partMapping.put(mcPart, modelName);
    }

    /**
     * アクションVMDを設定
     */
    public static void setActionVmd(String action, String vmdFile) {
        if (!loaded) load();
        actionVmdMapping.put(action, vmdFile);
    }

    /**
     * ピボットポイントを設定
     */
    public static void setPivot(String mcPart, float x, float y, float z) {
        if (!loaded) load();
        pivotPoints.put(mcPart, new float[]{x, y, z});
    }

    /**
     * 全マッピングを取得 (info表示用)
     */
    public static Map<String, String> getAllPartMappings() {
        if (!loaded) load();
        // ConcurrentHashMapなので直接返してもエラーは起きにくいがカプセル化のためコピー
        return new HashMap<>(partMapping);
    }

    public static Map<String, String> getAllActionMappings() {
        if (!loaded) load();
        return new HashMap<>(actionVmdMapping);
    }

    /**
     * マッピングを再読み込み
     */
    public static void reload() {
        partMapping.clear();
        actionVmdMapping.clear();
        pivotPoints.clear();
        loaded = false;
        load();
    }

    // ===================================================================
    // PMXモデル用: ボーン名で自動マッピングを試みる
    // ===================================================================

    /**
     * PMXモデルのボーン名から自動マッピングを行う。
     * モデルのボーン名と DEFAULT_MMD_BONE_MAP を照合して設定。
     */
    public static void autoMapFromModel(ModelData model) {
        if (!model.hasSkeleton || model.bones.isEmpty()) return;

        boolean anyMapped = false;

        for (String[] def : DEFAULT_MMD_BONE_MAP) {
            String mcPart = def[0];
            // 日本語名、英語名の順に検索
            for (int d = 1; d < def.length; d++) {
                int boneIdx = model.findBoneIndex(def[d]);
                if (boneIdx >= 0) {
                    partMapping.put(mcPart, def[d]);
                    anyMapped = true;
                    break;
                }
            }
        }

        if (anyMapped) {
            save();
            CustomModelMod.LOGGER.info("PMXモデルのボーンを自動マッピングしました");
        }
    }

    /**
     * OBJ/glTFモデルのメッシュ名をリスト表示する (ユーザーがマッピングする参考用)
     */
    public static List<String> listModelMeshNames(ModelData model) {
        List<String> names = new ArrayList<>();
        for (ModelData.Mesh mesh : model.meshes) {
            if (mesh.name != null && !mesh.name.isEmpty()) {
                names.add(mesh.name);
            }
        }
        return names;
    }

    /**
     * PMXモデルのボーン名をリスト表示する
     */
    public static List<String> listModelBoneNames(ModelData model) {
        List<String> names = new ArrayList<>();
        for (ModelData.Bone bone : model.bones) {
            String display = bone.name;
            if (!bone.nameEn.isEmpty()) {
                display += " (" + bone.nameEn + ")";
            }
            names.add(display);
        }
        return names;
    }

    // ===================================================================
    // ユーティリティ
    // ===================================================================

    private static File getMappingFile() {
        return new File(CustomModelMod.modelDirectory, "bone_mapping.properties");
    }
}
