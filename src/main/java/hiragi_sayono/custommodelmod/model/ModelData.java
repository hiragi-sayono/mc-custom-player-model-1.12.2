package hiragi_sayono.custommodelmod.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 読み込んだ3Dモデルの共通データ構造
 * ==================================
 * OBJ / glTF / PMX(MMD) から読んでも、最終的にこのクラスに変換される。
 *
 * ■ 基本データ (全形式共通):
 *   - meshes: メッシュリスト (頂点, UV, 法線, インデックス)
 *
 * ■ スケルタルアニメーション用 (PMX/glTF):
 *   - bones: ボーン階層 (名前, 親, 初期姿勢)
 *   - 頂点にはボーンウェイト情報が付く
 *
 * ■ モーフ/表情 (PMX):
 *   - morphs: 頂点モーフ (表情変化)
 */
public class ModelData {

    /** メッシュリスト */
    public final List<Mesh> meshes = new ArrayList<>();

    /** ボーン階層 (スケルタルアニメーション用) */
    public final List<Bone> bones = new ArrayList<>();

    /** モーフリスト (表情・頂点変形) */
    public final List<Morph> morphs = new ArrayList<>();

    /** テクスチャパスリスト (PMXのマテリアルが参照するテクスチャ) */
    public final List<String> texturePaths = new ArrayList<>();

    /** 埋め込みテクスチャ画像のバイトデータ (GLBなど, インデックスはtexturePathsと対応) */
    public final List<byte[]> embeddedTextures = new ArrayList<>();

    /** モデル全体が正常に読み込めたか */
    public boolean isValid = false;

    /** 読み込み元のファイルパス */
    public String sourcePath = "";

    /** モデル名 (PMXのモデル名) */
    public String modelName = "";

    /** ボーンを持つモデルか */
    public boolean hasSkeleton = false;

    // ===================================================================
    // メッシュ
    // ===================================================================

    public static class Mesh {
        public String name = "";

        /** 頂点座標 [x,y,z, x,y,z, ...] */
        public float[] positions = new float[0];

        /** テクスチャ座標 [u,v, u,v, ...] */
        public float[] texCoords = new float[0];

        /** 法線ベクトル [nx,ny,nz, ...] */
        public float[] normals = new float[0];

        /** インデックス配列 */
        public int[] indices = new int[0];

        /** 頂点数 */
        public int vertexCount;

        /** 三角形数 */
        public int triangleCount;

        // ---- スキニング (ボーンウェイト) ----

        /** 各頂点が影響を受けるボーンのインデックス [b0,b1,b2,b3, b0,b1,b2,b3, ...] */
        public int[] boneIndices = new int[0];

        /** 各頂点のボーンウェイト [w0,w1,w2,w3, w0,w1,w2,w3, ...] */
        public float[] boneWeights = new float[0];

        /** マテリアルインデックス (PMXのマテリアル参照) */
        public int materialIndex = -1;

        /** 表示/非表示フラグ (GUIから切り替え可能) */
        public boolean visible = true;

        // ---- SDEF (球面変形) ----

        /** 各頂点のウェイトタイプ (0=BDEF1, 1=BDEF2, 2=BDEF4, 3=SDEF, 4=QDEF) */
        public byte[] weightTypes = new byte[0];

        /** SDEF Cパラメータ [cx,cy,cz, ...] (球面変形の中心点) */
        public float[] sdefC = null;
        /** SDEF R0パラメータ [r0x,r0y,r0z, ...] */
        public float[] sdefR0 = null;
        /** SDEF R1パラメータ [r1x,r1y,r1z, ...] */
        public float[] sdefR1 = null;
        /** SDEF頂点が存在するか */
        public boolean hasSdef = false;

        // ---- マテリアル透過・両面描画 ----

        /** 両面描画フラグ (true: カリング無効) */
        public boolean doubleSided = false;
        /** 透過モード: "OPAQUE", "MASK", "BLEND" */
        public String alphaMode = "OPAQUE";
        /** アルファテストの閾値 (alphaModeが"MASK"時に使用) */
        public float alphaCutoff = 0.5f;

        public Mesh(String name) {
            this.name = name;
        }

        public boolean hasSkinning() {
            return boneIndices != null && boneWeights != null && boneIndices.length > 0;
        }
    }

    // ===================================================================
    // ボーン
    // ===================================================================

    /**
     * 1つのボーン (関節)
     *
     * PMXのボーンは階層構造を持ち、親ボーンからの相対変換で姿勢が決まる。
     * 例: 「右腕」ボーンは「上半身」ボーンの子で、
     *      上半身が回転すると右腕も一緒に動く。
     */
    public static class Bone {
        /** ボーン名 (日本語名, PMXの bone.name) */
        public String name = "";

        /** ボーン名 (英語名, PMXの bone.nameEn) */
        public String nameEn = "";

        /** 親ボーンのインデックス (-1 = ルート) */
        public int parentIndex = -1;
        public int gltfNodeIndex = -1;

        /** 初期位置 (モデル空間, PMXの bone.position) */
        public float posX, posY, posZ;

        /** 変形階層 (PMXの transformOrder) */
        public int transformOrder = 0;

        /** 回転付与: 付与親ボーンインデックス (-1 = なし) */
        public int grantParentIndex = -1;
        /** 回転付与率 */
        public float grantRatio = 0;
        /** PMX 0x0080: local append transform */
        public boolean isLocalGrant = false;
        /** 回転付与を持つか */
        public boolean hasRotationGrant = false;
        /** 移動付与を持つか */
        public boolean hasTranslationGrant = false;
        /** PMX 0x1000: deform after physics */
        public boolean deformAfterPhysics = false;

        /** IK ボーンか */
        public boolean isIK = false;

        /** IK 設定 (isIK=true の場合) */
        public IKData ikData = null;

        // ---- ボーンフラグ拡張 ----

        /** 軸固定 (0x0400): 回転を指定軸に制限 */
        public boolean hasFixedAxis = false;
        public float fixedAxisX, fixedAxisY, fixedAxisZ;

        /** ローカル軸 (0x0800): ボーン固有の座標系 */
        public boolean hasLocalAxis = false;
        public float localAxisXx, localAxisXy, localAxisXz; // X軸方向
        public float localAxisZx, localAxisZy, localAxisZz; // Z軸方向

        /** 外部親変形 (0x2000) */
        public int externalParentKey = 0;
    }

    /**
     * IK (Inverse Kinematics) 設定
     * PMXモデルの足IK等で使用
     */
    public static class IKData {
        /** IKターゲットボーンのインデックス */
        public int targetBoneIndex;

        /** IKの反復回数 */
        public int loopCount;

        /** 1回の反復での最大回転角 (ラジアン) */
        public float limitAngle;

        /** IKチェーン (影響を受けるボーンのリスト) */
        public final List<IKLink> links = new ArrayList<>();
    }

    public static class IKLink {
        /** ボーンインデックス */
        public int boneIndex;

        /** 角度制限があるか */
        public boolean hasLimit;

        /** 最小角度 (ラジアン) */
        public float limitMinX, limitMinY, limitMinZ;

        /** 最大角度 (ラジアン) */
        public float limitMaxX, limitMaxY, limitMaxZ;
    }

    // ===================================================================
    // モーフ (表情・頂点変形)
    // ===================================================================

    /**
     * 頂点モーフ (表情変形)
     *
     * 例: 「笑い」モーフは口角の頂点を上に移動する差分データ。
     *     ウェイト 0.0~1.0 で変形量を制御する。
     */
    public static class Morph {
        /** モーフ名 (日本語) */
        public String name = "";

        /** モーフ名 (英語) */
        public String nameEn = "";

        /** glTF morph target source mesh index (-1 = non-glTF or unknown) */
        public int gltfMeshIndex = -1;

        /** glTF morph target source index inside the mesh (-1 = non-glTF or unknown) */
        public int gltfTargetIndex = -1;

        /** モーフの種類 (0=グループ, 1=頂点, 2=ボーン, 3-7=UV, 8=マテリアル) */
        public int type = 1;

        /** パネル (0=予約, 1=まゆ, 2=目, 3=口, 4=その他) */
        public int panel = 4;

        /** 頂点モーフデータ */
        public final List<MorphOffset> offsets = new ArrayList<>();

        /** ボーンモーフデータ */
        public final List<BoneMorphOffset> boneMorphOffsets = new ArrayList<>();

        /** UVモーフデータ */
        public final List<UVMorphOffset> uvMorphOffsets = new ArrayList<>();

        /** マテリアルモーフデータ */
        public final List<MaterialMorphOffset> materialMorphOffsets = new ArrayList<>();

        /** グループモーフデータ */
        public final List<GroupMorphOffset> groupMorphOffsets = new ArrayList<>();
    }

    public static class MorphOffset {
        public int vertexIndex;
        public float offsetX, offsetY, offsetZ;
    }

    /** ボーンモーフ */
    public static class BoneMorphOffset {
        public int boneIndex;
        public float posX, posY, posZ;
        public float rotX, rotY, rotZ, rotW;
    }

    /** UVモーフ */
    public static class UVMorphOffset {
        public int vertexIndex;
        public float u, v, x, y;
    }

    /** マテリアルモーフ */
    public static class MaterialMorphOffset {
        public int materialIndex;
        public int operation; // 0=乗算, 1=加算
        public float diffR, diffG, diffB, diffA;
        public float specR, specG, specB, specPower;
        public float ambR, ambG, ambB;
        public float edgeR, edgeG, edgeB, edgeA, edgeSize;
        public float texR, texG, texB, texA;
        public float sphR, sphG, sphB, sphA;
        public float toonR, toonG, toonB, toonA;
    }

    /** グループモーフ */
    public static class GroupMorphOffset {
        public int morphIndex;
        public float ratio;
    }

    public static class SpringBone {
        public final List<Integer> boneIndices = new ArrayList<>();
        public float hitRadius;
        public float stiffnessForce;
        public float gravityPower;
        public float[] gravityDir = new float[]{0.0f, -1.0f, 0.0f};
        public float dragForce;
        public final List<Integer> colliderIndices = new ArrayList<>();
    }

    public static class SpringCollider {
        public int boneIndex = -1;
        public float[] offset = new float[]{0.0f, 0.0f, 0.0f};
        public float radius;
    }

    // ===================================================================
    // 物理演算 (剛体・Joint)
    // ===================================================================

    public final List<SpringBone> springBones = new ArrayList<>();
    public final List<SpringCollider> springColliders = new ArrayList<>();
    public final List<RigidBody> rigidBodies = new ArrayList<>();
    public final List<Joint> joints = new ArrayList<>();

    /** PMX剛体 */
    public static class RigidBody {
        public String name = "";
        public int boneIndex;
        public int group;
        public int collisionGroup;
        public int shapeType; // 0=球, 1=箱, 2=カプセル
        public float sizeX, sizeY, sizeZ;
        public float posX, posY, posZ;
        public float rotX, rotY, rotZ;
        public float mass;
        public float linearDamping, angularDamping;
        public float restitution, friction;
        public int physicsMode; // 0=ボーン追従, 1=物理演算, 2=物理+ボーン位置合わせ
    }

    /** PMX Joint */
    public static class Joint {
        public String name = "";
        public int type; // 0=Spring6DOF
        public int rigidBodyIndexA, rigidBodyIndexB;
        public float posX, posY, posZ;
        public float rotX, rotY, rotZ;
        public float posLowerX, posLowerY, posLowerZ;
        public float posUpperX, posUpperY, posUpperZ;
        public float rotLowerX, rotLowerY, rotLowerZ;
        public float rotUpperX, rotUpperY, rotUpperZ;
        public float springPosX, springPosY, springPosZ;
        public float springRotX, springRotY, springRotZ;
    }

    // ===================================================================
    // ユーティリティ
    // ===================================================================

    public int getTotalVertexCount() {
        int total = 0;
        for (Mesh mesh : meshes) total += mesh.vertexCount;
        return total;
    }

    public int getTotalTriangleCount() {
        int total = 0;
        for (Mesh mesh : meshes) total += mesh.triangleCount;
        return total;
    }

    /**
     * ボーン名からインデックスを検索
     */
    public int findBoneIndex(String name) {
        for (int i = 0; i < bones.size(); i++) {
            if (bones.get(i).name.equals(name) || bones.get(i).nameEn.equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * モーフ名からインデックスを検索
     */
    public int findMorphIndex(String name) {
        for (int i = 0; i < morphs.size(); i++) {
            if (morphs.get(i).name.equals(name) || morphs.get(i).nameEn.equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
