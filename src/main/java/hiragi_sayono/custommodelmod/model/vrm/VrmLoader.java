package hiragi_sayono.custommodelmod.model.vrm;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.gltf.GltfLoader;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * VRM Loader
 * ==========
 * VRM 0.x / 1.0 format parser.
 * VRM is a glTF 2.0 extension for humanoid avatars (VRChat, VTuber, etc).
 *
 * Structure:
 *   .vrm file = GLB (glTF binary) + VRM extensions in JSON
 *
 * VRM 0.x extensions:
 *   - VRM (root extension)
 *     - humanoid: bone mapping (hips, spine, head, leftArm, etc)
 *     - blendShapeMaster: facial expressions
 *     - materialProperties: MToon shader settings
 *     - meta: title, author, license
 *
 * VRM 1.0 extensions:
 *   - VRMC_vrm
 *     - humanoid: humanBones mapping
 *     - expressions: blend shapes
 *     - meta: title, author
 *   - VRMC_materials_mtoon: MToon material
 *
 * This loader:
 *   1. Delegates mesh/texture loading to GltfLoader
 *   2. Parses VRM humanoid bone mapping
 *   3. Extracts blend shape (morph) info
 *   4. Reads MToon material colors
 *   5. Builds skeleton hierarchy from glTF nodes + skin
 */
public class VrmLoader {

    // VRM humanoid bone name -> MC part mapping
    private static final Map<String, String> VRM_TO_MC_PARTS = new HashMap<>();
    static {
        VRM_TO_MC_PARTS.put("head", "head");
        VRM_TO_MC_PARTS.put("spine", "body");
        VRM_TO_MC_PARTS.put("chest", "body");
        VRM_TO_MC_PARTS.put("upperChest", "body");
        VRM_TO_MC_PARTS.put("rightUpperArm", "right_arm");
        VRM_TO_MC_PARTS.put("rightLowerArm", "right_arm");
        VRM_TO_MC_PARTS.put("leftUpperArm", "left_arm");
        VRM_TO_MC_PARTS.put("leftLowerArm", "left_arm");
        VRM_TO_MC_PARTS.put("rightUpperLeg", "right_leg");
        VRM_TO_MC_PARTS.put("rightLowerLeg", "right_leg");
        VRM_TO_MC_PARTS.put("leftUpperLeg", "left_leg");
        VRM_TO_MC_PARTS.put("leftLowerLeg", "left_leg");
    }

    /**
     * VRM humanoid bone name -> MMD standard bone name (Japanese)
     * VMD郢晢ｽ｢郢晢ｽｼ郢ｧ・ｷ郢晢ｽｧ郢晢ｽｳ邵ｺ・ｯMMD隴鯉ｽ･隴幢ｽｬ髫ｱ讒ｭ繝ｻ郢晢ｽｼ郢晢ｽｳ陷ｷ髦ｪ縲帝坎蛟ｬ鮖ｸ邵ｺ霈費ｽ檎ｸｺ・ｦ邵ｺ繝ｻ・狗ｸｺ貅假ｽ∫ｸｲ繝ｻ     * VRM郢晢ｽ｢郢昴・ﾎ晉ｸｺ・ｧVMD郢敖郢晢ｽｳ郢ｧ・ｹ郢ｧ雋槭・騾墓ｺ倪・郢ｧ荵昶・邵ｺ・ｯ邵ｺ阮吶・陞溽判驪､邵ｺ謔滂ｽｿ繝ｻ・ｦ竏堋繝ｻ     */
    private static final Map<String, String> VRM_TO_MMD = new HashMap<>();
    private static final Map<String, String> MMD_TO_VRM = new HashMap<>();
    private static final Map<String, String> VRM_EXPRESSION_TO_MMD_MORPH = new HashMap<>();
    static {
        String[][] map = {
                {"hips", "\u30bb\u30f3\u30bf\u30fc"},
                {"spine", "\u4e0a\u534a\u8eab"},
                {"chest", "\u4e0a\u534a\u8eab2"},
                {"upperChest", "\u4e0a\u534a\u8eab3"},
                {"neck", "\u9996"},
                {"head", "\u982d"},
                {"leftShoulder", "\u5de6\u80a9"},
                {"leftUpperArm", "\u5de6\u8155"},
                {"leftLowerArm", "\u5de6\u3072\u3058"},
                {"leftHand", "\u5de6\u624b\u9996"},
                {"rightShoulder", "\u53f3\u80a9"},
                {"rightUpperArm", "\u53f3\u8155"},
                {"rightLowerArm", "\u53f3\u3072\u3058"},
                {"rightHand", "\u53f3\u624b\u9996"},
                {"leftUpperLeg", "\u5de6\u8db3"},
                {"leftLowerLeg", "\u5de6\u3072\u3056"},
                {"leftFoot", "\u5de6\u8db3\u9996"},
                {"leftToes", "\u5de6\u3064\u307e\u5148"},
                {"rightUpperLeg", "\u53f3\u8db3"},
                {"rightLowerLeg", "\u53f3\u3072\u3056"},
                {"rightFoot", "\u53f3\u8db3\u9996"},
                {"rightToes", "\u53f3\u3064\u307e\u5148"},
                {"leftEye", "\u5de6\u76ee"},
                {"rightEye", "\u53f3\u76ee"},
                {"leftThumbProximal", "\u5de6\u89aa\u6307\uff10"},
                {"leftThumbIntermediate", "\u5de6\u89aa\u6307\uff11"},
                {"leftThumbDistal", "\u5de6\u89aa\u6307\uff12"},
                {"leftIndexProximal", "\u5de6\u4eba\u5dee\u6307\uff11"},
                {"leftIndexIntermediate", "\u5de6\u4eba\u5dee\u6307\uff12"},
                {"leftIndexDistal", "\u5de6\u4eba\u5dee\u6307\uff13"},
                {"leftMiddleProximal", "\u5de6\u4e2d\u6307\uff11"},
                {"leftMiddleIntermediate", "\u5de6\u4e2d\u6307\uff12"},
                {"leftMiddleDistal", "\u5de6\u4e2d\u6307\uff13"},
                {"leftRingProximal", "\u5de6\u85ac\u6307\uff11"},
                {"leftRingIntermediate", "\u5de6\u85ac\u6307\uff12"},
                {"leftRingDistal", "\u5de6\u85ac\u6307\uff13"},
                {"leftLittleProximal", "\u5de6\u5c0f\u6307\uff11"},
                {"leftLittleIntermediate", "\u5de6\u5c0f\u6307\uff12"},
                {"leftLittleDistal", "\u5de6\u5c0f\u6307\uff13"},
                {"rightThumbProximal", "\u53f3\u89aa\u6307\uff10"},
                {"rightThumbIntermediate", "\u53f3\u89aa\u6307\uff11"},
                {"rightThumbDistal", "\u53f3\u89aa\u6307\uff12"},
                {"rightIndexProximal", "\u53f3\u4eba\u5dee\u6307\uff11"},
                {"rightIndexIntermediate", "\u53f3\u4eba\u5dee\u6307\uff12"},
                {"rightIndexDistal", "\u53f3\u4eba\u5dee\u6307\uff13"},
                {"rightMiddleProximal", "\u53f3\u4e2d\u6307\uff11"},
                {"rightMiddleIntermediate", "\u53f3\u4e2d\u6307\uff12"},
                {"rightMiddleDistal", "\u53f3\u4e2d\u6307\uff13"},
                {"rightRingProximal", "\u53f3\u85ac\u6307\uff11"},
                {"rightRingIntermediate", "\u53f3\u85ac\u6307\uff12"},
                {"rightRingDistal", "\u53f3\u85ac\u6307\uff13"},
                {"rightLittleProximal", "\u53f3\u5c0f\u6307\uff11"},
                {"rightLittleIntermediate", "\u53f3\u5c0f\u6307\uff12"},
                {"rightLittleDistal", "\u53f3\u5c0f\u6307\uff13"}
        };
        for (String[] pair : map) {
            VRM_TO_MMD.put(pair[0], pair[1]);
            MMD_TO_VRM.put(pair[1], pair[0]);
        }

        String[][] mmdOnly = {
                {"\u30b0\u30eb\u30fc\u30d6", "groove"},
                {"\u4e0b\u534a\u8eab", "lowerBody"},
                {"\u5de6\u8db3\uff29\uff2b", "leftFootIK"},
                {"\u53f3\u8db3\uff29\uff2b", "rightFootIK"},
                {"\u5de6\u3064\u307e\u5148\uff29\uff2b", "leftToeIK"},
                {"\u53f3\u3064\u307e\u5148\uff29\uff2b", "rightToeIK"},
                {"\u8170", "waist"},
                {"\u4e21\u76ee", "eyes"},
                {"\u5de6\u8155\u6369\u308c", "leftArmTwist"},
                {"\u53f3\u8155\u6369\u308c", "rightArmTwist"},
                {"\u5de6\u624b\u6369\u308c", "leftHandTwist"},
                {"\u53f3\u624b\u6369\u308c", "rightHandTwist"}
        };
        for (String[] pair : mmdOnly) {
            MMD_TO_VRM.put(pair[0], pair[1]);
            VRM_TO_MMD.put(pair[1], pair[0]);
        }

        registerExpressionAlias("a", "\u3042");
        registerExpressionAlias("i", "\u3044");
        registerExpressionAlias("u", "\u3046");
        registerExpressionAlias("e", "\u3048");
        registerExpressionAlias("o", "\u304A");
        registerExpressionAlias("aa", "\u3042");
        registerExpressionAlias("ih", "\u3044");
        registerExpressionAlias("ou", "\u3046");
        registerExpressionAlias("ee", "\u3048");
        registerExpressionAlias("oh", "\u304A");
        registerExpressionAlias("blink", "\u307e\u3070\u305f\u304d");
        registerExpressionAlias("blinkleft", "\u307e\u3070\u305f\u304d");
        registerExpressionAlias("blinkright", "\u307e\u3070\u305f\u304d");
        registerExpressionAlias("joy", "\u7b11\u3044");
        registerExpressionAlias("happy", "\u7b11\u3044");
        registerExpressionAlias("angry", "\u6012\u308a");
        registerExpressionAlias("sorrow", "\u56f0\u308b");
        registerExpressionAlias("sad", "\u56f0\u308b");
        registerExpressionAlias("fun", "\u306b\u3084\u308a");
        registerExpressionAlias("relaxed", "\u306b\u3084\u308a");
    }

    private static void registerExpressionAlias(String vrmName, String mmdName) {
        VRM_EXPRESSION_TO_MMD_MORPH.put(vrmName.toLowerCase(Locale.ROOT), mmdName);
    }

        public static ModelData load(File file) {
        ModelData modelData = GltfLoader.load(file);
        if (!modelData.isValid) {
            return modelData;
        }

        try {
            String json = extractGlbJson(file);
            if (json != null) {
                parseVrmExtensions(json, modelData);
                if (!modelData.bones.isEmpty()) {
                    modelData.hasSkeleton = true;
                }
                modelData.modelName = extractVrmTitle(json);
            }

            int skinnedMeshes = 0;
            for (ModelData.Mesh mesh : modelData.meshes) {
                if (mesh.hasSkinning()) {
                    skinnedMeshes++;
                }
            }

            CustomModelMod.LOGGER.info(
                    "VRM loaded: {} (bones: {}, skinned meshes: {}/{}, title: {})",
                    file.getName(),
                    modelData.bones.size(),
                    skinnedMeshes,
                    modelData.meshes.size(),
                    modelData.modelName);

            if (skinnedMeshes > 0 && modelData.bones.isEmpty()) {
                CustomModelMod.LOGGER.warn("VRM has skinning data but no bones were parsed!");
            }
        } catch (Exception e) {
            CustomModelMod.LOGGER.warn(
                    "VRM extension parse failed (mesh data still usable): {}",
                    file.getName(),
                    e);
        }

        return modelData;
    }

    private static String extractGlbJson(File file) throws IOException {
        byte[] data = readAllBytes(file);
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);

        int magic = buf.getInt();
        if (magic != 0x46546C67) {
            return null;
        }
        buf.getInt();
        buf.getInt();

        int jsonLen = buf.getInt();
        buf.getInt();
        byte[] jsonBytes = new byte[jsonLen];
        buf.get(jsonBytes);
        return new String(jsonBytes, StandardCharsets.UTF_8);
    }

    private static void parseVrmExtensions(String json, ModelData modelData) {
        boolean isVrm1 = json.contains("\"VRMC_vrm\"");
        boolean isVrm0 = json.contains("\"VRM\"");

        if (!isVrm0 && !isVrm1) {
            CustomModelMod.LOGGER.debug("No VRM extension found in JSON");
            return;
        }

        parseGltfSkeleton(json, modelData);

        if (isVrm1) {
            parseVrm1Humanoid(json, modelData);
        } else {
            parseVrm0Humanoid(json, modelData);
        }

        parseSpringBoneExtensions(json, modelData, isVrm1);
        parseBlendShapes(json, modelData, isVrm1);
        CustomModelMod.LOGGER.info("VRM version: {}", isVrm1 ? "1.0" : "0.x");
    }

    // ================================================================
    // glTF Skeleton (nodes + skins)
    // ================================================================

    private static void parseGltfSkeleton(String json, ModelData modelData) {
        List<String> nodeObjects = extractTopLevelArray(json, "nodes");
        if (nodeObjects.isEmpty()) {
            return;
        }

        List<String> skinObjects = extractTopLevelArray(json, "skins");
        Set<Integer> jointSet = new LinkedHashSet<>();
        List<Integer> jointOrder = new ArrayList<>();

        for (String skinObj : skinObjects) {
            int[] joints = getIntArray(skinObj, "joints");
            if (joints == null) {
                continue;
            }
            for (int joint : joints) {
                if (joint >= 0 && joint < nodeObjects.size() && jointSet.add(joint)) {
                    jointOrder.add(joint);
                }
            }
        }

        if (jointOrder.isEmpty()) {
            for (int i = 0; i < nodeObjects.size(); i++) {
                jointOrder.add(i);
            }
        }

        Map<Integer, Integer> parentByNode = new HashMap<>();
        for (int nodeIndex = 0; nodeIndex < nodeObjects.size(); nodeIndex++) {
            int[] children = getIntArray(nodeObjects.get(nodeIndex), "children");
            if (children == null) {
                continue;
            }
            for (int child : children) {
                if (child >= 0 && child < nodeObjects.size()) {
                    parentByNode.putIfAbsent(child, nodeIndex);
                }
            }
        }

        modelData.bones.clear();
        Map<Integer, Integer> nodeToBone = new HashMap<>();
        for (int nodeIndex : jointOrder) {
            if (!nodeToBone.containsKey(nodeIndex)) {
                nodeToBone.put(nodeIndex, nodeToBone.size());
            }
        }

        for (int nodeIndex : jointOrder) {
            if (nodeIndex < 0 || nodeIndex >= nodeObjects.size()) {
                continue;
            }

            String nodeObj = nodeObjects.get(nodeIndex);
            ModelData.Bone bone = new ModelData.Bone();
            bone.name = getStringValueSafe(nodeObj, "name");
            if (bone.name.isEmpty()) {
                bone.name = "node_" + nodeIndex;
            }
            bone.nameEn = bone.name;
            bone.gltfNodeIndex = nodeIndex;

            float[] translation = getFloatArray(nodeObj, "translation");
            if (translation != null && translation.length >= 3) {
                bone.posX = translation[0];
                bone.posY = translation[1];
                bone.posZ = translation[2];
            }

            int parentNodeIndex = parentByNode.containsKey(nodeIndex) ? parentByNode.get(nodeIndex) : -1;
            Integer parentBoneIndex = nodeToBone.get(parentNodeIndex);
            bone.parentIndex = parentBoneIndex != null ? parentBoneIndex : -1;
            modelData.bones.add(bone);
        }

        CustomModelMod.LOGGER.debug(
                "glTF skeleton: {} bones from {} nodes",
                modelData.bones.size(),
                nodeObjects.size());
    }

    // ================================================================
    // VRM 0.x Humanoid
    // ================================================================

    private static void parseVrm0Humanoid(String json, ModelData modelData) {
        int vrmPos = json.indexOf("\"VRM\"");
        if (vrmPos < 0) {
            return;
        }

        String vrmObj = extractJsonObject(json, vrmPos);
        if (vrmObj == null) {
            return;
        }

        int humanoidPos = vrmObj.indexOf("\"humanoid\"");
        if (humanoidPos < 0) {
            return;
        }

        String humanoidObj = extractJsonObject(vrmObj, humanoidPos);
        if (humanoidObj == null) {
            return;
        }

        List<String> humanBones = extractTopLevelArray(humanoidObj, "humanBones");
        Map<Integer, Integer> nodeToBone = buildNodeToBoneMap(modelData);
        for (String boneObj : humanBones) {
            String boneName = getStringValueSafe(boneObj, "bone");
            int nodeIdx = getIntValueSafe(boneObj, "node", -1);
            renameHumanoidBone(modelData, nodeToBone, nodeIdx, boneName);
        }
    }

    // ================================================================
    // VRM 1.0 Humanoid
    // ================================================================

    private static void parseVrm1Humanoid(String json, ModelData modelData) {
        int vrmcPos = json.indexOf("\"VRMC_vrm\"");
        if (vrmcPos < 0) {
            return;
        }

        String vrmcObj = extractJsonObject(json, vrmcPos);
        if (vrmcObj == null) {
            return;
        }

        int humanoidPos = vrmcObj.indexOf("\"humanoid\"");
        if (humanoidPos < 0) {
            return;
        }

        String humanoidObj = extractJsonObject(vrmcObj, humanoidPos);
        if (humanoidObj == null) {
            return;
        }

        int humanBonesPos = humanoidObj.indexOf("\"humanBones\"");
        if (humanBonesPos < 0) {
            return;
        }

        String humanBonesObj = extractJsonObject(humanoidObj, humanBonesPos);
        if (humanBonesObj == null) {
            return;
        }

        String[] boneNames = {
                "hips", "spine", "chest", "upperChest", "neck", "head",
                "leftShoulder", "leftUpperArm", "leftLowerArm", "leftHand",
                "rightShoulder", "rightUpperArm", "rightLowerArm", "rightHand",
                "leftUpperLeg", "leftLowerLeg", "leftFoot", "leftToes",
                "rightUpperLeg", "rightLowerLeg", "rightFoot", "rightToes",
                "leftEye", "rightEye", "jaw",
                "leftThumbMetacarpal", "leftThumbProximal", "leftThumbIntermediate", "leftThumbDistal",
                "leftIndexProximal", "leftIndexIntermediate", "leftIndexDistal",
                "leftMiddleProximal", "leftMiddleIntermediate", "leftMiddleDistal",
                "leftRingProximal", "leftRingIntermediate", "leftRingDistal",
                "leftLittleProximal", "leftLittleIntermediate", "leftLittleDistal",
                "rightThumbMetacarpal", "rightThumbProximal", "rightThumbIntermediate", "rightThumbDistal",
                "rightIndexProximal", "rightIndexIntermediate", "rightIndexDistal",
                "rightMiddleProximal", "rightMiddleIntermediate", "rightMiddleDistal",
                "rightRingProximal", "rightRingIntermediate", "rightRingDistal",
                "rightLittleProximal", "rightLittleIntermediate", "rightLittleDistal"
        };

        Map<Integer, Integer> nodeToBone = buildNodeToBoneMap(modelData);
        for (String boneName : boneNames) {
            int keyPos = humanBonesObj.indexOf("\"" + boneName + "\"");
            if (keyPos < 0) {
                continue;
            }
            String boneObj = extractJsonObject(humanBonesObj, keyPos);
            if (boneObj == null) {
                continue;
            }
            int nodeIdx = getIntValueSafe(boneObj, "node", -1);
            renameHumanoidBone(modelData, nodeToBone, nodeIdx, boneName);
        }
    }

    private static Map<Integer, Integer> buildNodeToBoneMap(ModelData modelData) {
        Map<Integer, Integer> nodeToBone = new HashMap<>();
        for (int i = 0; i < modelData.bones.size(); i++) {
            ModelData.Bone bone = modelData.bones.get(i);
            if (bone.gltfNodeIndex >= 0) {
                nodeToBone.put(bone.gltfNodeIndex, i);
            }
        }
        return nodeToBone;
    }

    private static void renameHumanoidBone(
            ModelData modelData,
            Map<Integer, Integer> nodeToBone,
            int nodeIdx,
            String boneName
    ) {
        if (boneName == null || boneName.isEmpty() || nodeIdx < 0) {
            return;
        }

        Integer boneIndex = nodeToBone.get(nodeIdx);
        if (boneIndex == null || boneIndex < 0 || boneIndex >= modelData.bones.size()) {
            CustomModelMod.LOGGER.debug("VRM humanoid bone '{}' references missing node {}", boneName, nodeIdx);
            return;
        }

        modelData.bones.get(boneIndex).nameEn = boneName;
        CustomModelMod.LOGGER.debug("VRM humanoid: {} -> node {} -> bone {}", boneName, nodeIdx, boneIndex);
    }

    private static void parseSpringBoneExtensions(String json, ModelData modelData, boolean isVrm1) {
        modelData.springBones.clear();
        modelData.springColliders.clear();

        if (isVrm1) {
            parseVrm1SpringBones(json, modelData);
        } else {
            parseVrm0SpringBones(json, modelData);
        }

        if (!modelData.springBones.isEmpty() || !modelData.springColliders.isEmpty()) {
            CustomModelMod.LOGGER.info(
                    "VRM spring bones loaded: {} chains, {} colliders",
                    modelData.springBones.size(),
                    modelData.springColliders.size());
        }
    }

    private static void parseVrm1SpringBones(String json, ModelData modelData) {
        int springPos = json.indexOf("\"VRMC_springBone\"");
        if (springPos < 0) {
            return;
        }

        String springObj = extractJsonObject(json, springPos);
        if (springObj == null) {
            return;
        }

        Map<Integer, Integer> nodeToBone = buildNodeToBoneMap(modelData);
        List<List<Integer>> colliderGroupMap = parseVrm1SpringColliders(springObj, modelData, nodeToBone);

        List<String> springObjects = extractTopLevelArray(springObj, "springs");
        for (String chainObj : springObjects) {
            List<String> jointObjects = extractTopLevelArray(chainObj, "joints");
            if (jointObjects.isEmpty()) {
                continue;
            }

            ModelData.SpringBone springBone = new ModelData.SpringBone();
            boolean paramsInitialized = false;
            for (String jointObj : jointObjects) {
                int nodeIdx = getIntValueSafe(jointObj, "node", -1);
                Integer boneIndex = nodeToBone.get(nodeIdx);
                if (boneIndex == null) {
                    continue;
                }

                springBone.boneIndices.add(boneIndex);
                if (!paramsInitialized) {
                    springBone.hitRadius = getFloatValueSafe(jointObj, "hitRadius", 0.0f);
                    springBone.stiffnessForce = getFloatValueSafe(jointObj, "stiffness", 0.0f);
                    if (Math.abs(springBone.stiffnessForce) <= 1.0e-6f) {
                        springBone.stiffnessForce = getFloatValueSafe(jointObj, "stiffnessForce", 0.0f);
                    }
                    springBone.gravityPower = getFloatValueSafe(jointObj, "gravityPower", 0.0f);
                    springBone.gravityDir = getVector3Value(jointObj, "gravityDir", new float[]{0.0f, -1.0f, 0.0f});
                    springBone.dragForce = getFloatValueSafe(jointObj, "dragForce", 0.0f);
                    paramsInitialized = true;
                }
            }

            if (springBone.boneIndices.isEmpty()) {
                continue;
            }

            int[] colliderGroups = getIntArray(chainObj, "colliderGroups");
            appendColliderGroups(springBone.colliderIndices, colliderGroups, colliderGroupMap);
            modelData.springBones.add(springBone);
        }
    }

    private static List<List<Integer>> parseVrm1SpringColliders(
            String springObj,
            ModelData modelData,
            Map<Integer, Integer> nodeToBone
    ) {
        List<List<Integer>> colliderGroupMap = new ArrayList<>();
        List<String> colliderObjects = extractTopLevelArray(springObj, "colliders");
        for (String colliderObj : colliderObjects) {
            int nodeIdx = getIntValueSafe(colliderObj, "node", -1);
            Integer boneIndex = nodeToBone.get(nodeIdx);
            if (boneIndex == null) {
                continue;
            }

            String shapeObj = extractJsonObject(colliderObj, colliderObj.indexOf("\"shape\""));
            if (shapeObj == null) {
                continue;
            }

            String sphereObj = extractJsonObject(shapeObj, shapeObj.indexOf("\"sphere\""));
            String capsuleObj = extractJsonObject(shapeObj, shapeObj.indexOf("\"capsule\""));
            String primitiveObj = sphereObj != null ? sphereObj : capsuleObj;
            if (primitiveObj == null) {
                continue;
            }

            ModelData.SpringCollider collider = new ModelData.SpringCollider();
            collider.boneIndex = boneIndex;
            collider.offset = getVector3Value(primitiveObj, "offset", new float[]{0.0f, 0.0f, 0.0f});
            collider.radius = getFloatValueSafe(primitiveObj, "radius", 0.0f);
            modelData.springColliders.add(collider);
        }

        List<String> colliderGroupObjects = extractTopLevelArray(springObj, "colliderGroups");
        for (String colliderGroupObj : colliderGroupObjects) {
            List<Integer> groupColliders = new ArrayList<>();
            int[] colliderRefs = getIntArray(colliderGroupObj, "colliders");
            if (colliderRefs != null) {
                for (int colliderRef : colliderRefs) {
                    if (colliderRef >= 0 && colliderRef < modelData.springColliders.size()) {
                        groupColliders.add(colliderRef);
                    }
                }
            }
            colliderGroupMap.add(groupColliders);
        }
        return colliderGroupMap;
    }

    private static void parseVrm0SpringBones(String json, ModelData modelData) {
        int vrmPos = json.indexOf("\"VRM\"");
        if (vrmPos < 0) {
            return;
        }

        String vrmObj = extractJsonObject(json, vrmPos);
        if (vrmObj == null) {
            return;
        }

        int secondaryPos = vrmObj.indexOf("\"secondaryAnimation\"");
        if (secondaryPos < 0) {
            return;
        }

        String secondaryObj = extractJsonObject(vrmObj, secondaryPos);
        if (secondaryObj == null) {
            return;
        }

        Map<Integer, Integer> nodeToBone = buildNodeToBoneMap(modelData);
        List<List<Integer>> colliderGroupMap = parseVrm0ColliderGroups(secondaryObj, modelData, nodeToBone);

        List<String> boneGroups = extractTopLevelArray(secondaryObj, "boneGroups");
        for (String boneGroupObj : boneGroups) {
            int[] rootNodes = getIntArray(boneGroupObj, "bones");
            if (rootNodes == null || rootNodes.length == 0) {
                continue;
            }

            int[] colliderGroups = getIntArray(boneGroupObj, "colliderGroups");
            for (int rootNode : rootNodes) {
                Integer rootBoneIndex = nodeToBone.get(rootNode);
                if (rootBoneIndex == null) {
                    continue;
                }

                List<Integer> chain = buildLinearBoneChain(modelData, rootBoneIndex);
                if (chain.isEmpty()) {
                    continue;
                }

                ModelData.SpringBone springBone = new ModelData.SpringBone();
                springBone.boneIndices.addAll(chain);
                springBone.hitRadius = getFloatValueSafe(boneGroupObj, "hitRadius", 0.0f);
                springBone.stiffnessForce = getFloatValueSafe(boneGroupObj, "stiffiness", 0.0f);
                if (Math.abs(springBone.stiffnessForce) <= 1.0e-6f) {
                    springBone.stiffnessForce = getFloatValueSafe(boneGroupObj, "stiffnessForce", 0.0f);
                }
                springBone.gravityPower = getFloatValueSafe(boneGroupObj, "gravityPower", 0.0f);
                springBone.gravityDir = getVector3Value(boneGroupObj, "gravityDir", new float[]{0.0f, -1.0f, 0.0f});
                springBone.dragForce = getFloatValueSafe(boneGroupObj, "dragForce", 0.0f);
                appendColliderGroups(springBone.colliderIndices, colliderGroups, colliderGroupMap);
                modelData.springBones.add(springBone);
            }
        }
    }

    private static List<List<Integer>> parseVrm0ColliderGroups(
            String secondaryObj,
            ModelData modelData,
            Map<Integer, Integer> nodeToBone
    ) {
        List<List<Integer>> colliderGroupMap = new ArrayList<>();
        List<String> colliderGroupObjects = extractTopLevelArray(secondaryObj, "colliderGroups");
        for (String colliderGroupObj : colliderGroupObjects) {
            List<Integer> groupColliders = new ArrayList<>();
            int nodeIdx = getIntValueSafe(colliderGroupObj, "node", -1);
            Integer boneIndex = nodeToBone.get(nodeIdx);
            if (boneIndex != null) {
                List<String> colliders = extractTopLevelArray(colliderGroupObj, "colliders");
                for (String colliderObj : colliders) {
                    ModelData.SpringCollider collider = new ModelData.SpringCollider();
                    collider.boneIndex = boneIndex;
                    collider.offset = getVector3Value(colliderObj, "offset", new float[]{0.0f, 0.0f, 0.0f});
                    collider.radius = getFloatValueSafe(colliderObj, "radius", 0.0f);
                    modelData.springColliders.add(collider);
                    groupColliders.add(modelData.springColliders.size() - 1);
                }
            }
            colliderGroupMap.add(groupColliders);
        }
        return colliderGroupMap;
    }

    private static List<Integer> buildLinearBoneChain(ModelData modelData, int rootBoneIndex) {
        List<Integer> chain = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();
        int current = rootBoneIndex;
        while (current >= 0 && current < modelData.bones.size() && visited.add(current)) {
            chain.add(current);
            current = findFirstChildBoneIndex(modelData, current);
        }
        return chain;
    }

    private static int findFirstChildBoneIndex(ModelData modelData, int parentBoneIndex) {
        for (int i = 0; i < modelData.bones.size(); i++) {
            if (modelData.bones.get(i).parentIndex == parentBoneIndex) {
                return i;
            }
        }
        return -1;
    }

    private static void appendColliderGroups(
            List<Integer> colliderIndices,
            int[] colliderGroups,
            List<List<Integer>> colliderGroupMap
    ) {
        if (colliderGroups == null) {
            return;
        }
        for (int colliderGroup : colliderGroups) {
            if (colliderGroup < 0 || colliderGroup >= colliderGroupMap.size()) {
                continue;
            }
            for (Integer colliderIndex : colliderGroupMap.get(colliderGroup)) {
                if (!colliderIndices.contains(colliderIndex)) {
                    colliderIndices.add(colliderIndex);
                }
            }
        }
    }

    private static float[] getVector3Value(String json, String key, float[] defaultValue) {
        int keyPos = json.indexOf("\"" + key + "\"");
        if (keyPos >= 0) {
            String obj = extractJsonObject(json, keyPos);
            if (obj != null) {
                return new float[]{
                        getFloatValueSafe(obj, "x", defaultValue[0]),
                        getFloatValueSafe(obj, "y", defaultValue[1]),
                        getFloatValueSafe(obj, "z", defaultValue[2])
                };
            }
        }

        float[] arr = getFloatArray(json, key);
        if (arr != null && arr.length >= 3) {
            return new float[]{arr[0], arr[1], arr[2]};
        }
        return new float[]{defaultValue[0], defaultValue[1], defaultValue[2]};
    }

    private static String extractJsonObject(String json, int keyPos) {
        if (json == null || keyPos < 0 || keyPos >= json.length()) {
            return null;
        }

        boolean inString = false;
        boolean escape = false;
        int braceStart = -1;
        for (int i = keyPos; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\' && inString) {
                escape = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (inString) {
                continue;
            }
            if (c == '{') {
                braceStart = i;
                break;
            }
            if (c == ',' || c == ']' || c == '}') {
                break;
            }
        }
        if (braceStart < 0) {
            return null;
        }

        int depth = 0;
        inString = false;
        escape = false;
        for (int i = braceStart; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\' && inString) {
                escape = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (inString) {
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return json.substring(braceStart, i + 1);
                }
            }
        }
        return null;
    }

    // ================================================================
    // Blend Shapes
    // ================================================================

    private static void parseBlendShapes(String json, ModelData modelData, boolean isVrm1) {
        int rawMorphCount = 0;
        for (ModelData.Morph morph : modelData.morphs) {
            if (morph.gltfMeshIndex >= 0 && morph.gltfTargetIndex >= 0) {
                rawMorphCount++;
            }
        }

        if (rawMorphCount > 0) {
            CustomModelMod.LOGGER.info("VRM/glTF morph targets loaded: {}", rawMorphCount);
        }
        if (modelData.morphs.isEmpty()) {
            return;
        }

        Map<String, List<Integer>> morphTargetLookup = buildMorphTargetLookup(modelData);
        int applied = isVrm1
                ? parseVrm1Expressions(json, modelData, morphTargetLookup)
                : parseVrm0BlendShapeMaster(json, modelData, morphTargetLookup);

        if (applied > 0) {
            CustomModelMod.LOGGER.info("VRM expression morph mapping applied: {} entries", applied);
        }
    }

    private static int parseVrm0BlendShapeMaster(
            String json,
            ModelData modelData,
            Map<String, List<Integer>> morphTargetLookup
    ) {
        int vrmStart = json.indexOf("\"VRM\"");
        if (vrmStart < 0) return 0;

        String vrmBlock = extractJsonObject(json, vrmStart);
        if (vrmBlock == null) return 0;

        int masterStart = vrmBlock.indexOf("\"blendShapeMaster\"");
        if (masterStart < 0) return 0;

        String masterBlock = extractJsonObject(vrmBlock, masterStart);
        if (masterBlock == null) return 0;

        List<String> groups = extractTopLevelArray(masterBlock, "blendShapeGroups");
        int applied = 0;
        for (String groupObj : groups) {
            String presetName = getStringValueSafe(groupObj, "presetName");
            String groupName = getStringValueSafe(groupObj, "name");
            String sourceName = !presetName.isEmpty() && !"unknown".equalsIgnoreCase(presetName)
                    ? presetName : groupName;
            List<String> binds = extractTopLevelArray(groupObj, "binds");
            applied += applyExpressionMorph(modelData, morphTargetLookup, sourceName, binds, null);
        }
        return applied;
    }

    private static int parseVrm1Expressions(
            String json,
            ModelData modelData,
            Map<String, List<Integer>> morphTargetLookup
    ) {
        int vrmcKeyPos = json.indexOf("\"VRMC_vrm\"");
        if (vrmcKeyPos < 0) return 0;

        String vrmcBlock = extractJsonObject(json, vrmcKeyPos);
        if (vrmcBlock == null) return 0;

        int expressionsPos = vrmcBlock.indexOf("\"expressions\"");
        if (expressionsPos < 0) return 0;

        String expressionsObj = extractJsonObject(vrmcBlock, expressionsPos);
        if (expressionsObj == null) return 0;

        Map<Integer, Integer> nodeToMesh = buildNodeToMeshMap(json);
        int applied = 0;
        String[] expressionKeys = {
                "happy", "angry", "sad", "relaxed",
                "aa", "ih", "ou", "ee", "oh",
                "blink", "blinkLeft", "blinkRight",
                "joy", "sorrow", "fun",
                "a", "i", "u", "e", "o"
        };

        for (String key : expressionKeys) {
            int keyPos = expressionsObj.indexOf("\"" + key + "\"");
            if (keyPos < 0) continue;
            String expressionObj = extractJsonObject(expressionsObj, keyPos);
            if (expressionObj == null) continue;
            List<String> binds = extractTopLevelArray(expressionObj, "morphTargetBinds");
            applied += applyExpressionMorph(modelData, morphTargetLookup, key, binds, nodeToMesh);
        }

        return applied;
    }

    private static int applyExpressionMorph(
            ModelData modelData,
            Map<String, List<Integer>> morphTargetLookup,
            String sourceName,
            List<String> bindObjects,
            Map<Integer, Integer> nodeToMesh
    ) {
        if (bindObjects == null || bindObjects.isEmpty()) {
            return 0;
        }

        String resolvedName = translateExpressionName(sourceName);
        if (resolvedName.isEmpty()) {
            return 0;
        }

        Map<Integer, Float> morphWeights = new LinkedHashMap<>();
        for (String bindObj : bindObjects) {
            int meshIndex = getIntValueSafe(bindObj, "mesh", -1);
            if (meshIndex < 0 && nodeToMesh != null) {
                int nodeIndex = getIntValueSafe(bindObj, "node", -1);
                meshIndex = nodeToMesh.containsKey(nodeIndex) ? nodeToMesh.get(nodeIndex) : -1;
            }
            int targetIndex = getIntValueSafe(bindObj, "index", -1);
            if (meshIndex < 0 || targetIndex < 0) {
                continue;
            }

            float weight = normalizeExpressionWeight(getFloatValueSafe(bindObj, "weight", 100.0f));
            List<Integer> morphIndices = morphTargetLookup.get(buildMorphTargetKey(meshIndex, targetIndex));
            if (morphIndices == null || morphIndices.isEmpty()) {
                continue;
            }

            for (Integer morphIndex : morphIndices) {
                float current = morphWeights.containsKey(morphIndex) ? morphWeights.get(morphIndex) : 0.0f;
                morphWeights.put(morphIndex, current + weight);
            }
        }

        if (morphWeights.isEmpty()) {
            return 0;
        }

        if (morphWeights.size() == 1) {
            Map.Entry<Integer, Float> entry = morphWeights.entrySet().iterator().next();
            if (Math.abs(entry.getValue() - 1.0f) <= 1.0e-4f) {
                ModelData.Morph morph = modelData.morphs.get(entry.getKey());
                morph.name = resolvedName;
                morph.nameEn = sourceName;
                return 1;
            }
        }

        ModelData.Morph groupMorph = findGroupMorph(modelData, resolvedName);
        if (groupMorph == null) {
            int existingIndex = modelData.findMorphIndex(resolvedName);
            if (existingIndex >= 0 && modelData.morphs.get(existingIndex).type != 0) {
                return 0;
            }

            groupMorph = new ModelData.Morph();
            groupMorph.type = 0;
            groupMorph.panel = 4;
            groupMorph.name = resolvedName;
            groupMorph.nameEn = sourceName;
            modelData.morphs.add(groupMorph);
        } else {
            groupMorph.groupMorphOffsets.clear();
            groupMorph.nameEn = sourceName;
        }

        for (Map.Entry<Integer, Float> entry : morphWeights.entrySet()) {
            ModelData.GroupMorphOffset offset = new ModelData.GroupMorphOffset();
            offset.morphIndex = entry.getKey();
            offset.ratio = Math.max(0.0f, entry.getValue());
            groupMorph.groupMorphOffsets.add(offset);
        }
        return 1;
    }

    private static Map<String, List<Integer>> buildMorphTargetLookup(ModelData modelData) {
        Map<String, List<Integer>> lookup = new HashMap<>();
        for (int i = 0; i < modelData.morphs.size(); i++) {
            ModelData.Morph morph = modelData.morphs.get(i);
            if (morph.gltfMeshIndex < 0 || morph.gltfTargetIndex < 0 || morph.type != 1) {
                continue;
            }
            String key = buildMorphTargetKey(morph.gltfMeshIndex, morph.gltfTargetIndex);
            lookup.computeIfAbsent(key, ignored -> new ArrayList<>()).add(i);
        }
        return lookup;
    }

    private static String buildMorphTargetKey(int meshIndex, int targetIndex) {
        return meshIndex + ":" + targetIndex;
    }

    private static ModelData.Morph findGroupMorph(ModelData modelData, String morphName) {
        for (ModelData.Morph morph : modelData.morphs) {
            if (morph.type == 0 && morphName.equals(morph.name)) {
                return morph;
            }
        }
        return null;
    }

    private static Map<Integer, Integer> buildNodeToMeshMap(String json) {
        Map<Integer, Integer> nodeToMesh = new HashMap<>();
        List<String> nodes = extractTopLevelArray(json, "nodes");
        for (int i = 0; i < nodes.size(); i++) {
            int meshIndex = getIntValueSafe(nodes.get(i), "mesh", -1);
            if (meshIndex >= 0) {
                nodeToMesh.put(i, meshIndex);
            }
        }
        return nodeToMesh;
    }

    private static float normalizeExpressionWeight(float weight) {
        float normalized = weight > 1.0f ? weight / 100.0f : weight;
        if (normalized < 0.0f) return 0.0f;
        if (normalized > 1.0f) return 1.0f;
        return normalized;
    }

    private static String translateExpressionName(String sourceName) {
        if (sourceName == null) return "";
        String trimmed = sourceName.trim();
        if (trimmed.isEmpty()) return "";
        String mapped = VRM_EXPRESSION_TO_MMD_MORPH.get(trimmed.toLowerCase(Locale.ROOT));
        return mapped != null ? mapped : trimmed;
    }

    // ================================================================
    // VRM Meta
    // ================================================================

    private static String extractVrmTitle(String json) {
        if (json == null) return "";
        // VRM 0.x: extensions.VRM.meta.title
        // VRM 1.0: extensions.VRMC_vrm.meta.name
        int metaStart = json.indexOf("\"meta\"");
        if (metaStart < 0) return "";

        int braceStart = json.indexOf('{', metaStart);
        if (braceStart < 0) return "";
        int depth = 0;
        int braceEnd = braceStart;
        for (int i = braceStart; i < json.length(); i++) {
            if (json.charAt(i) == '{') depth++;
            else if (json.charAt(i) == '}') {
                depth--;
                if (depth == 0) { braceEnd = i; break; }
            }
        }
        String metaObj = json.substring(braceStart, braceEnd + 1);

        String title = getStringValueSafe(metaObj, "title");
        if (title.isEmpty()) title = getStringValueSafe(metaObj, "name");
        return title;
    }

    // ================================================================
    // JSON Helpers (standalone, no dependency on GltfLoader internals)
    // ================================================================

    private static String getStringValueSafe(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return "";
        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return "";
        int firstQuote = json.indexOf('"', colonIdx + 1);
        if (firstQuote < 0) return "";
        // Handle escaped quotes and unicode
        int i = firstQuote + 1;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == '"') { sb.append('"'); i += 2; continue; }
                if (next == '\\') { sb.append('\\'); i += 2; continue; }
                if (next == 'n') { sb.append('\n'); i += 2; continue; }
                if (next == 'u' && i + 5 < json.length()) {
                    String hex = json.substring(i + 2, i + 6);
                    try { sb.append((char) Integer.parseInt(hex, 16)); i += 6; continue; }
                    catch (NumberFormatException e) { /* fall through */ }
                }
                sb.append(c); i++;
            } else if (c == '"') { break; }
            else { sb.append(c); i++; }
        }
        return sb.toString();
    }

    private static int getIntValueSafe(String json, String key, int def) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return def;
        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return def;
        StringBuilder num = new StringBuilder();
        for (int i = colonIdx + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '-' || (c >= '0' && c <= '9')) num.append(c);
            else if (num.length() > 0) break;
        }
        try { return Integer.parseInt(num.toString()); }
        catch (NumberFormatException e) { return def; }
    }

    private static float getFloatValueSafe(String json, String key, float def) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return def;
        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return def;
        StringBuilder num = new StringBuilder();
        for (int i = colonIdx + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E' || (c >= '0' && c <= '9')) {
                num.append(c);
            } else if (num.length() > 0) {
                break;
            }
        }
        try { return Float.parseFloat(num.toString()); }
        catch (NumberFormatException e) { return def; }
    }

    private static float[] getFloatArray(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return null;
        int arrStart = json.indexOf('[', idx);
        if (arrStart < 0) return null;
        int arrEnd = json.indexOf(']', arrStart);
        if (arrEnd < 0) return null;
        String arrStr = json.substring(arrStart + 1, arrEnd);
        String[] parts = arrStr.split(",");
        float[] result = new float[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                result[i] = Float.parseFloat(parts[i].trim());
            }
            return result;
        } catch (NumberFormatException e) { return null; }
    }

    private static int[] getIntArray(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return null;
        int arrStart = json.indexOf('[', idx);
        if (arrStart < 0) return null;
        int arrEnd = json.indexOf(']', arrStart);
        if (arrEnd < 0) return null;
        String arrStr = json.substring(arrStart + 1, arrEnd);
        String[] parts = arrStr.split(",");
        int[] result = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                result[i] = Integer.parseInt(parts[i].trim());
            }
            return result;
        } catch (NumberFormatException e) { return null; }
    }

    /**
     * Top-level JSON array extraction (same approach as GltfLoader)
     */
    private static List<String> extractTopLevelArray(String json, String key) {
        String searchKey = "\"" + key + "\"";
        boolean inStr = false;
        boolean esc = false;
        int depth = 0;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (esc) { esc = false; continue; }
            if (c == '\\' && inStr) { esc = true; continue; }
            if (c == '"') {
                if (!inStr && depth == 1 && i + searchKey.length() <= json.length()
                        && json.regionMatches(i, searchKey, 0, searchKey.length())) {
                    int afterKey = i + searchKey.length();
                    for (int j = afterKey; j < json.length(); j++) {
                        char jc = json.charAt(j);
                        if (jc == ' ' || jc == '\t' || jc == '\n' || jc == '\r' || jc == ':') continue;
                        if (jc == '[') {
                            int aDepth = 0;
                            boolean aInStr = false, aEsc = false;
                            for (int k = j; k < json.length(); k++) {
                                char kc = json.charAt(k);
                                if (aEsc) { aEsc = false; continue; }
                                if (kc == '\\' && aInStr) { aEsc = true; continue; }
                                if (kc == '"') { aInStr = !aInStr; continue; }
                                if (aInStr) continue;
                                if (kc == '[') aDepth++;
                                else if (kc == ']') {
                                    aDepth--;
                                    if (aDepth == 0) {
                                        return splitObjects(json.substring(j, k + 1));
                                    }
                                }
                            }
                        }
                        break;
                    }
                }
                inStr = !inStr;
                continue;
            }
            if (inStr) continue;
            if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
        }
        return new ArrayList<>();
    }

    private static List<String> splitObjects(String arrayStr) {
        List<String> objects = new ArrayList<>();
        int arrayStart = arrayStr.indexOf('[');
        int arrayEnd = arrayStr.lastIndexOf(']');
        if (arrayStart < 0 || arrayEnd < 0) return objects;
        boolean inStr = false, esc = false;
        int depth = 0, objStart = -1;
        for (int i = arrayStart + 1; i < arrayEnd; i++) {
            char c = arrayStr.charAt(i);
            if (esc) { esc = false; continue; }
            if (c == '\\' && inStr) { esc = true; continue; }
            if (c == '"') { inStr = !inStr; continue; }
            if (inStr) continue;
            if (c == '{') { if (depth == 0) objStart = i; depth++; }
            else if (c == '}') { depth--; if (depth == 0 && objStart >= 0) { objects.add(arrayStr.substring(objStart, i + 1)); objStart = -1; } }
        }
        return objects;
    }

    private static byte[] readAllBytes(File file) throws IOException {
        byte[] data = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            int offset = 0;
            while (offset < data.length) {
                int read = fis.read(data, offset, data.length - offset);
                if (read < 0) break;
                offset += read;
            }
        }
        return data;
    }

    /**
     * VRM humanoid bone name -> Minecraft part name
     */
    public static Map<String, String> getVrmToMcMapping() {
        return Collections.unmodifiableMap(VRM_TO_MC_PARTS);
    }

    /**
     * VRM humanoid bone name -> MMD bone name (Japanese)
     */
    public static String vrmToMmd(String vrmBoneName) {
        return VRM_TO_MMD.get(vrmBoneName);
    }

    /**
     * MMD bone name (Japanese) -> VRM humanoid bone name
     */
    public static String mmdToVrm(String mmdBoneName) {
        return MMD_TO_VRM.get(mmdBoneName);
    }
}
