package hiragi_sayono.custommodelmod.model.mmd;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.vrm.VrmLoader;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Minimal CPU bone animator used by ModelManager.
 *
 * This implementation focuses on stability:
 * - updates local/world/skinning matrices from VMD poses
 * - applies vertex morph displacements
 * - performs CPU skinning when output buffers are provided
 */
public class BoneAnimator {

    private static final float MORPH_EPS = 0.0001f;
    private static final float IK_EPS = 1.0e-6f;
    private static final float[] IDENTITY_QUAT = new float[]{0.0f, 0.0f, 0.0f, 1.0f};

    private int boneCount;
    private boolean initialized;

    private float[][] localMatrices;
    private float[][] worldMatrices;
    private float[][] inverseBindMatrices;
    private float[][] skinningMatrices;
    private int[] transformOrder;
    private float[][] localAxisBasis;
    private float[][] localAxisBasisInverse;
    private float[][] grantRotationCache;
    private float[][] grantTranslationCache;
    private boolean hasPostPhysicsBones;

    private String[] resolvedBoneNames;
    private boolean boneNamesCached;
    private String lastMotionId = "";
    private int activePhysicsMode = Integer.MIN_VALUE;
    private int activePhysicsConfigHash = Integer.MIN_VALUE;
    private final Map<Integer, float[]> springPrevPositions = new HashMap<>();
    private final Map<Integer, float[]> springCurrentPositions = new HashMap<>();

    private final float[] tmpTrans = new float[16];
    private final float[] tmpRot = new float[16];
    private final float[] tmpMul = new float[16];
    private final float[] tmpRel = new float[16];
    private final float[] tmpOff = new float[16];

    public void init(ModelData model) {
        destroyPhysics();
        initialized = false;
        if (model == null || !model.hasSkeleton || model.bones.isEmpty()) {
            return;
        }

        boneCount = model.bones.size();
        localMatrices = new float[boneCount][16];
        worldMatrices = new float[boneCount][16];
        inverseBindMatrices = new float[boneCount][16];
        skinningMatrices = new float[boneCount][16];
        transformOrder = new int[boneCount];
        localAxisBasis = new float[boneCount][];
        localAxisBasisInverse = new float[boneCount][];
        grantRotationCache = new float[boneCount][4];
        grantTranslationCache = new float[boneCount][3];
        resolvedBoneNames = new String[boneCount];
        boneNamesCached = false;
        lastMotionId = "";
        hasPostPhysicsBones = false;
        springPrevPositions.clear();
        springCurrentPositions.clear();

        for (int i = 0; i < boneCount; i++) {
            if (model.bones.get(i).deformAfterPhysics) {
                hasPostPhysicsBones = true;
                break;
            }
        }

        computeBindPose(model);
        cacheTransformOrder(model);
        cacheLocalAxisBasis(model);
        initPhysics(model);
        initialized = true;
    }

    public void animate(ModelData model, VmdLoader.VmdMotion motion, float frame,
                        float[] morphDisplacements, float[] outPositions, float[] outNormals) {
        if (!initialized || model == null || !model.hasSkeleton) {
            return;
        }

        if (activePhysicsConfigHash != buildPhysicsConfigHash()) {
            initPhysics(model);
        }

        if (motion != null) {
            String motionId = motion.toString();
            if (!boneNamesCached || !motionId.equals(lastMotionId)) {
                cacheBoneNames(model, motion);
                lastMotionId = motionId;
            }
        }

        buildBaseLocalPose(model, motion, frame);
        applyBoneMorphs(model, motion, frame);
        captureGrantStateFromLocalMatrices();
        applyTransformStages(model, motion, frame, false);
        computeWorldMatrices(model);

        if (ModConfig.physicsMode != ModConfig.PHYSICS_OFF && !model.springBones.isEmpty()) {
            simulateVrmSpringBones(model);
        }

        if (hasPostPhysicsBones) {
            captureGrantStateFromLocalMatrices();
            applyTransformStages(model, motion, frame, true);
            computeWorldMatrices(model);
        }

        if (outPositions != null && outNormals != null) {
            skinVertices(model, morphDisplacements, outPositions, outNormals);
        }
    }

    public void computeMorphs(ModelData model, VmdLoader.VmdMotion motion, float frame, float[] displacements) {
        if (model == null || motion == null || displacements == null || model.morphs == null) {
            return;
        }

        boolean[] visiting = new boolean[model.morphs.size()];
        for (int i = 0; i < model.morphs.size(); i++) {
            float weight = getMorphWeight(motion, model.morphs.get(i), frame);
            if (Math.abs(weight) <= MORPH_EPS) {
                continue;
            }
            applyMorphRecursive(model, i, weight, displacements, false, visiting);
        }
    }

    private void buildBaseLocalPose(ModelData model, VmdLoader.VmdMotion motion, float frame) {
        for (int i = 0; i < boneCount; i++) {
            setIdentity(localMatrices[i]);
            if (motion == null) {
                continue;
            }

            String key = resolvedBoneNames[i];
            if (key == null) {
                continue;
            }

            motion.getBonePoseInto(key, frame, tmpTrans, tmpRot);
            if (tmpTrans[15] == 0.0f) {
                continue;
            }
            multiply(tmpTrans, tmpRot, localMatrices[i]);
        }
    }

    private void applyBoneMorphs(ModelData model, VmdLoader.VmdMotion motion, float frame) {
        if (motion == null || model.morphs == null || model.morphs.isEmpty()) {
            return;
        }

        boolean[] visiting = new boolean[model.morphs.size()];
        for (int i = 0; i < model.morphs.size(); i++) {
            float weight = getMorphWeight(motion, model.morphs.get(i), frame);
            if (Math.abs(weight) <= MORPH_EPS) {
                continue;
            }
            applyMorphRecursive(model, i, weight, null, true, visiting);
        }
    }

    private void applyMorphRecursive(ModelData model, int morphIndex, float weight,
                                     float[] displacements, boolean applyBoneMorphs, boolean[] visiting) {
        if (Math.abs(weight) <= MORPH_EPS || morphIndex < 0 || morphIndex >= model.morphs.size()) {
            return;
        }
        if (visiting[morphIndex]) {
            return;
        }

        visiting[morphIndex] = true;
        ModelData.Morph morph = model.morphs.get(morphIndex);
        switch (morph.type) {
            case 0:
                for (ModelData.GroupMorphOffset group : morph.groupMorphOffsets) {
                    applyMorphRecursive(model, group.morphIndex, weight * group.ratio,
                            displacements, applyBoneMorphs, visiting);
                }
                break;
            case 1:
                if (displacements != null) {
                    applyVertexMorph(weight, morph, displacements);
                }
                break;
            case 2:
                if (applyBoneMorphs) {
                    applyBoneMorph(model, weight, morph);
                }
                break;
            default:
                break;
        }
        visiting[morphIndex] = false;
    }

    private void applyVertexMorph(float weight, ModelData.Morph morph, float[] displacements) {
        for (ModelData.MorphOffset offset : morph.offsets) {
            int base = offset.vertexIndex * 3;
            if (base + 2 >= displacements.length) {
                continue;
            }
            displacements[base] += offset.offsetX * weight;
            displacements[base + 1] += offset.offsetY * weight;
            displacements[base + 2] += offset.offsetZ * weight;
        }
    }

    private void applyBoneMorph(ModelData model, float weight, ModelData.Morph morph) {
        for (ModelData.BoneMorphOffset offset : morph.boneMorphOffsets) {
            int boneIndex = offset.boneIndex;
            if (boneIndex < 0 || boneIndex >= boneCount) {
                continue;
            }

            localMatrices[boneIndex][12] += offset.posX * weight;
            localMatrices[boneIndex][13] += offset.posY * weight;
            localMatrices[boneIndex][14] += offset.posZ * weight;

            float[] morphQuat = normalizeQuat(new float[]{offset.rotX, offset.rotY, offset.rotZ, offset.rotW});
            float[] weightedQuat = slerpQuat(IDENTITY_QUAT, morphQuat, weight);
            float[] currentQuat = matrixToQuat(localMatrices[boneIndex]);
            float[] newQuat = multiplyQuat(weightedQuat, currentQuat);
            setRotation(localMatrices[boneIndex], newQuat);
        }
    }

    private void applyTransformStages(ModelData model, VmdLoader.VmdMotion motion, float frame, boolean postPhysicsPhase) {
        for (int orderIndex = 0; orderIndex < transformOrder.length; orderIndex++) {
            int boneIndex = transformOrder[orderIndex];
            ModelData.Bone bone = model.bones.get(boneIndex);
            if (bone.deformAfterPhysics != postPhysicsPhase) {
                continue;
            }

            applyGrant(model, boneIndex);
            if (!bone.isIK || bone.ikData == null || !isIkEnabled(motion, bone, frame)) {
                updateGrantStateForBone(boneIndex);
                continue;
            }

            computeWorldMatrices(model);
            solveIk(model, boneIndex);
            updateGrantStateForBone(boneIndex);
        }
    }

    private void applyGrant(ModelData model, int boneIndex) {
        ModelData.Bone bone = model.bones.get(boneIndex);
        int grantParent = bone.grantParentIndex;
        if (grantParent < 0 || grantParent >= boneCount || Math.abs(bone.grantRatio) <= MORPH_EPS) {
            return;
        }

        if (bone.hasTranslationGrant) {
            float[] parentTranslation = selectGrantTranslation(model, bone);
            localMatrices[boneIndex][12] += parentTranslation[0] * bone.grantRatio;
            localMatrices[boneIndex][13] += parentTranslation[1] * bone.grantRatio;
            localMatrices[boneIndex][14] += parentTranslation[2] * bone.grantRatio;
        }

        if (bone.hasRotationGrant) {
            float[] parentQuat = selectGrantRotation(model, bone);
            float[] weightedQuat = slerpQuat(IDENTITY_QUAT, parentQuat, bone.grantRatio);
            float[] currentQuat = matrixToQuat(localMatrices[boneIndex]);
            float[] newQuat = multiplyQuat(weightedQuat, currentQuat);
            setRotation(localMatrices[boneIndex], newQuat);
        }
    }

    private float[] selectGrantRotation(ModelData model, ModelData.Bone bone) {
        int grantParent = bone.grantParentIndex;
        if (bone.isLocalGrant) {
            return matrixToQuat(localMatrices[grantParent]);
        }
        if (hasGrantTransform(model.bones.get(grantParent), grantParent)) {
            return grantRotationCache[grantParent];
        }
        return matrixToQuat(localMatrices[grantParent]);
    }

    private float[] selectGrantTranslation(ModelData model, ModelData.Bone bone) {
        int grantParent = bone.grantParentIndex;
        if (bone.isLocalGrant) {
            return new float[]{
                    localMatrices[grantParent][12],
                    localMatrices[grantParent][13],
                    localMatrices[grantParent][14]
            };
        }
        if (hasGrantTransform(model.bones.get(grantParent), grantParent)) {
            return grantTranslationCache[grantParent];
        }
        return new float[]{
                localMatrices[grantParent][12],
                localMatrices[grantParent][13],
                localMatrices[grantParent][14]
        };
    }

    private boolean hasGrantTransform(ModelData.Bone bone, int boneIndex) {
        return (bone.hasRotationGrant || bone.hasTranslationGrant)
                && (Math.abs(grantTranslationCache[boneIndex][0]) > MORPH_EPS
                || Math.abs(grantTranslationCache[boneIndex][1]) > MORPH_EPS
                || Math.abs(grantTranslationCache[boneIndex][2]) > MORPH_EPS
                || Math.abs(grantRotationCache[boneIndex][0]) > MORPH_EPS
                || Math.abs(grantRotationCache[boneIndex][1]) > MORPH_EPS
                || Math.abs(grantRotationCache[boneIndex][2]) > MORPH_EPS
                || Math.abs(grantRotationCache[boneIndex][3] - 1.0f) > MORPH_EPS);
    }

    private void captureGrantStateFromLocalMatrices() {
        for (int i = 0; i < boneCount; i++) {
            updateGrantStateForBone(i);
        }
    }

    private void updateGrantStateForBone(int boneIndex) {
        float[] quat = matrixToQuat(localMatrices[boneIndex]);
        System.arraycopy(quat, 0, grantRotationCache[boneIndex], 0, 4);
        grantTranslationCache[boneIndex][0] = localMatrices[boneIndex][12];
        grantTranslationCache[boneIndex][1] = localMatrices[boneIndex][13];
        grantTranslationCache[boneIndex][2] = localMatrices[boneIndex][14];
    }

    private boolean isIkEnabled(VmdLoader.VmdMotion motion, ModelData.Bone bone, float frame) {
        if (motion == null) {
            return true;
        }
        boolean enabled = motion.isIKEnabled(bone.name, frame);
        if (bone.nameEn != null && !bone.nameEn.isEmpty()) {
            enabled = enabled && motion.isIKEnabled(bone.nameEn, frame);
        }
        return enabled;
    }

    private void solveIk(ModelData model, int ikBoneIndex) {
        ModelData.Bone ikBone = model.bones.get(ikBoneIndex);
        ModelData.IKData ik = ikBone.ikData;
        if (ik == null || ik.targetBoneIndex < 0 || ik.targetBoneIndex >= boneCount) {
            return;
        }

        int loopCount = Math.max(1, Math.min(ik.loopCount, 256));
        float angleLimit = ik.limitAngle > 0.0f ? ik.limitAngle : (float) Math.PI;

        for (int loop = 0; loop < loopCount; loop++) {
            float targetX = worldMatrices[ikBoneIndex][12];
            float targetY = worldMatrices[ikBoneIndex][13];
            float targetZ = worldMatrices[ikBoneIndex][14];
            float effX = worldMatrices[ik.targetBoneIndex][12];
            float effY = worldMatrices[ik.targetBoneIndex][13];
            float effZ = worldMatrices[ik.targetBoneIndex][14];

            if (distanceSq(targetX, targetY, targetZ, effX, effY, effZ) <= IK_EPS) {
                break;
            }

            boolean adjusted = false;
            for (ModelData.IKLink link : ik.links) {
                int linkBoneIndex = link.boneIndex;
                if (linkBoneIndex < 0 || linkBoneIndex >= boneCount) {
                    continue;
                }

                float linkX = worldMatrices[linkBoneIndex][12];
                float linkY = worldMatrices[linkBoneIndex][13];
                float linkZ = worldMatrices[linkBoneIndex][14];

                float toEffX = effX - linkX;
                float toEffY = effY - linkY;
                float toEffZ = effZ - linkZ;
                float toTargetX = targetX - linkX;
                float toTargetY = targetY - linkY;
                float toTargetZ = targetZ - linkZ;

                float effLen = length(toEffX, toEffY, toEffZ);
                float targetLen = length(toTargetX, toTargetY, toTargetZ);
                if (effLen <= IK_EPS || targetLen <= IK_EPS) {
                    continue;
                }

                toEffX /= effLen;
                toEffY /= effLen;
                toEffZ /= effLen;
                toTargetX /= targetLen;
                toTargetY /= targetLen;
                toTargetZ /= targetLen;

                float dot = clamp(toEffX * toTargetX + toEffY * toTargetY + toEffZ * toTargetZ, -1.0f, 1.0f);
                float angle = (float) Math.acos(dot);
                if (angle <= IK_EPS) {
                    continue;
                }
                angle = Math.min(angle, angleLimit);

                float axisX = toEffY * toTargetZ - toEffZ * toTargetY;
                float axisY = toEffZ * toTargetX - toEffX * toTargetZ;
                float axisZ = toEffX * toTargetY - toEffY * toTargetX;
                float axisLen = length(axisX, axisY, axisZ);
                if (axisLen <= IK_EPS) {
                    continue;
                }
                axisX /= axisLen;
                axisY /= axisLen;
                axisZ /= axisLen;

                float[] axisLocal = worldAxisToLocal(model, linkBoneIndex, axisX, axisY, axisZ);
                float localAxisLen = length(axisLocal[0], axisLocal[1], axisLocal[2]);
                if (localAxisLen <= IK_EPS) {
                    continue;
                }
                axisLocal[0] /= localAxisLen;
                axisLocal[1] /= localAxisLen;
                axisLocal[2] /= localAxisLen;

                float[] deltaQuat = createAxisRotation(linkBoneIndex, axisLocal, angle);
                float[] currentQuat = matrixToQuat(localMatrices[linkBoneIndex]);
                float[] newQuat = multiplyQuat(deltaQuat, currentQuat);
                newQuat = constrainLocalRotationQuat(model, linkBoneIndex, newQuat, link);
                setRotation(localMatrices[linkBoneIndex], newQuat);

                computeWorldMatrices(model);
                effX = worldMatrices[ik.targetBoneIndex][12];
                effY = worldMatrices[ik.targetBoneIndex][13];
                effZ = worldMatrices[ik.targetBoneIndex][14];
                adjusted = true;

                if (distanceSq(targetX, targetY, targetZ, effX, effY, effZ) <= IK_EPS) {
                    break;
                }
            }

            if (!adjusted) {
                break;
            }
        }
    }

    private float[] createAxisRotation(int boneIndex, float[] axisLocal, float angle) {
        float[] basis = localAxisBasis[boneIndex];
        if (basis == null) {
            return quatFromAxisAngle(axisLocal[0], axisLocal[1], axisLocal[2], angle);
        }

        float[] invBasis = localAxisBasisInverse[boneIndex];
        float[] axisBasis = rotateVector(invBasis, axisLocal[0], axisLocal[1], axisLocal[2]);
        float[] deltaBasis = quatFromAxisAngle(axisBasis[0], axisBasis[1], axisBasis[2], angle);
        return multiplyQuat(multiplyQuat(basis, deltaBasis), invBasis);
    }

    private float[] constrainLocalRotationQuat(ModelData model, int boneIndex, float[] quat, ModelData.IKLink link) {
        quat = normalizeQuat(quat);
        if (link == null) {
            return quat;
        }
        float[] basis = localAxisBasis[boneIndex];
        float[] workingQuat = quat;

        if (basis != null) {
            float[] invBasis = localAxisBasisInverse[boneIndex];
            workingQuat = multiplyQuat(multiplyQuat(invBasis, quat), basis);
        }

        ModelData.Bone bone = model.bones.get(boneIndex);
        if (bone.hasFixedAxis) {
            float axisX = bone.fixedAxisX;
            float axisY = bone.fixedAxisY;
            float axisZ = bone.fixedAxisZ;
            if (basis != null) {
                float[] invBasis = localAxisBasisInverse[boneIndex];
                float[] axisBasis = rotateVector(invBasis, axisX, axisY, axisZ);
                axisX = axisBasis[0];
                axisY = axisBasis[1];
                axisZ = axisBasis[2];
            }
            workingQuat = projectQuatToAxis(workingQuat, axisX, axisY, axisZ);
        }

        if (link != null && link.hasLimit) {
            float[] euler = quatToEulerXYZ(workingQuat);
            euler[0] = clamp(euler[0], link.limitMinX, link.limitMaxX);
            euler[1] = clamp(euler[1], link.limitMinY, link.limitMaxY);
            euler[2] = clamp(euler[2], link.limitMinZ, link.limitMaxZ);
            workingQuat = quatFromEulerXYZ(euler[0], euler[1], euler[2]);
        }

        if (basis != null) {
            float[] invBasis = localAxisBasisInverse[boneIndex];
            workingQuat = multiplyQuat(multiplyQuat(basis, workingQuat), invBasis);
        }
        return normalizeQuat(workingQuat);
    }

    private float[] worldAxisToLocal(ModelData model, int boneIndex, float axisX, float axisY, float axisZ) {
        int parentIndex = model.bones.get(boneIndex).parentIndex;
        if (parentIndex < 0 || parentIndex >= boneCount) {
            return new float[]{axisX, axisY, axisZ};
        }

        float[] parentQuat = matrixToQuat(worldMatrices[parentIndex]);
        float[] invParentQuat = inverseQuat(parentQuat);
        return rotateVector(invParentQuat, axisX, axisY, axisZ);
    }

    private float getMorphWeight(VmdLoader.VmdMotion motion, ModelData.Morph morph, float frame) {
        if (motion == null || morph == null) {
            return 0.0f;
        }
        float weight = motion.getMorphWeight(morph.name, frame);
        if (Math.abs(weight) <= MORPH_EPS && morph.nameEn != null && !morph.nameEn.isEmpty()) {
            weight = motion.getMorphWeight(morph.nameEn, frame);
        }
        return weight;
    }

    private void cacheBoneNames(ModelData model, VmdLoader.VmdMotion motion) {
        for (int i = 0; i < boneCount; i++) {
            ModelData.Bone bone = model.bones.get(i);
            String resolved = null;

            if (motion.hasBoneKeys(bone.name)) {
                resolved = bone.name;
            }
            if (resolved == null && bone.nameEn != null && !bone.nameEn.isEmpty() && motion.hasBoneKeys(bone.nameEn)) {
                resolved = bone.nameEn;
            }
            if (resolved == null && bone.nameEn != null) {
                String mmdName = VrmLoader.vrmToMmd(bone.nameEn);
                if (mmdName != null && motion.hasBoneKeys(mmdName)) {
                    resolved = mmdName;
                }
            }
            if (resolved == null && bone.name != null) {
                String vrmName = VrmLoader.mmdToVrm(bone.name);
                if (vrmName != null && motion.hasBoneKeys(vrmName)) {
                    resolved = vrmName;
                }
            }

            resolvedBoneNames[i] = resolved;
        }
        boneNamesCached = true;
    }

    private void computeBindPose(ModelData model) {
        float[][] bindWorld = new float[boneCount][16];
        boolean[] done = new boolean[boneCount];
        boolean[] stack = new boolean[boneCount];

        for (int i = 0; i < boneCount; i++) {
            computeBindWorldRecursive(model, i, bindWorld, done, stack);
            invertMatrix(bindWorld[i], inverseBindMatrices[i]);
        }
    }

    private void computeBindWorldRecursive(ModelData model, int index, float[][] bindWorld,
                                           boolean[] done, boolean[] stack) {
        if (done[index]) return;
        if (stack[index]) {
            setIdentity(bindWorld[index]);
            done[index] = true;
            return;
        }
        stack[index] = true;

        ModelData.Bone bone = model.bones.get(index);
        setTranslation(tmpOff, bone.posX, bone.posY, bone.posZ);

        int parent = bone.parentIndex;
        if (parent >= 0 && parent < boneCount) {
            computeBindWorldRecursive(model, parent, bindWorld, done, stack);
            ModelData.Bone pb = model.bones.get(parent);
            setTranslation(tmpRel, bone.posX - pb.posX, bone.posY - pb.posY, bone.posZ - pb.posZ);
            multiply(bindWorld[parent], tmpRel, bindWorld[index]);
        } else {
            System.arraycopy(tmpOff, 0, bindWorld[index], 0, 16);
        }

        stack[index] = false;
        done[index] = true;
    }

    private void cacheTransformOrder(ModelData model) {
        Integer[] ordered = new Integer[boneCount];
        for (int i = 0; i < boneCount; i++) {
            ordered[i] = i;
        }
        Arrays.sort(ordered, (left, right) -> {
            int orderDiff = Integer.compare(model.bones.get(left).transformOrder, model.bones.get(right).transformOrder);
            if (orderDiff != 0) {
                return orderDiff;
            }
            return Integer.compare(left, right);
        });
        for (int i = 0; i < boneCount; i++) {
            transformOrder[i] = ordered[i];
        }
    }

    private void cacheLocalAxisBasis(ModelData model) {
        for (int i = 0; i < boneCount; i++) {
            ModelData.Bone bone = model.bones.get(i);
            float[] basis = null;
            if (bone.hasLocalAxis) {
                basis = buildAxisBasisQuaternion(
                        bone.localAxisXx, bone.localAxisXy, bone.localAxisXz,
                        bone.localAxisZx, bone.localAxisZy, bone.localAxisZz);
            }
            if (basis == null) {
                localAxisBasis[i] = null;
                localAxisBasisInverse[i] = null;
            } else {
                localAxisBasis[i] = basis;
                localAxisBasisInverse[i] = inverseQuat(basis);
            }
        }
    }

    private float[] buildAxisBasisQuaternion(float xx, float xy, float xz, float zx, float zy, float zz) {
        float[] xAxis = normalizeVector(xx, xy, xz);
        float[] zAxis = normalizeVector(zx, zy, zz);
        if (xAxis == null || zAxis == null) {
            return null;
        }

        float[] yAxis = normalizeVector(
                zAxis[1] * xAxis[2] - zAxis[2] * xAxis[1],
                zAxis[2] * xAxis[0] - zAxis[0] * xAxis[2],
                zAxis[0] * xAxis[1] - zAxis[1] * xAxis[0]);
        if (yAxis == null) {
            return null;
        }

        zAxis = normalizeVector(
                xAxis[1] * yAxis[2] - xAxis[2] * yAxis[1],
                xAxis[2] * yAxis[0] - xAxis[0] * yAxis[2],
                xAxis[0] * yAxis[1] - xAxis[1] * yAxis[0]);
        if (zAxis == null) {
            return null;
        }

        float[] basisMatrix = new float[16];
        basisMatrix[0] = xAxis[0];
        basisMatrix[1] = xAxis[1];
        basisMatrix[2] = xAxis[2];
        basisMatrix[3] = 0.0f;
        basisMatrix[4] = yAxis[0];
        basisMatrix[5] = yAxis[1];
        basisMatrix[6] = yAxis[2];
        basisMatrix[7] = 0.0f;
        basisMatrix[8] = zAxis[0];
        basisMatrix[9] = zAxis[1];
        basisMatrix[10] = zAxis[2];
        basisMatrix[11] = 0.0f;
        basisMatrix[12] = 0.0f;
        basisMatrix[13] = 0.0f;
        basisMatrix[14] = 0.0f;
        basisMatrix[15] = 1.0f;
        return matrixToQuat(basisMatrix);
    }

    private void computeWorldMatrices(ModelData model) {
        boolean[] done = new boolean[boneCount];
        boolean[] stack = new boolean[boneCount];
        for (int i = 0; i < boneCount; i++) {
            computeWorldRecursive(model, i, done, stack);
        }
        for (int i = 0; i < boneCount; i++) {
            multiply(worldMatrices[i], inverseBindMatrices[i], skinningMatrices[i]);
        }
    }

    private void computeWorldRecursive(ModelData model, int index, boolean[] done, boolean[] stack) {
        if (done[index]) return;
        if (stack[index]) {
            setIdentity(worldMatrices[index]);
            done[index] = true;
            return;
        }
        stack[index] = true;

        ModelData.Bone bone = model.bones.get(index);
        int parent = bone.parentIndex;
        if (parent >= 0 && parent < boneCount) {
            computeWorldRecursive(model, parent, done, stack);
            ModelData.Bone pb = model.bones.get(parent);
            setTranslation(tmpRel, bone.posX - pb.posX, bone.posY - pb.posY, bone.posZ - pb.posZ);
            multiply(tmpRel, localMatrices[index], tmpMul);
            multiply(worldMatrices[parent], tmpMul, worldMatrices[index]);
        } else {
            setTranslation(tmpOff, bone.posX, bone.posY, bone.posZ);
            multiply(tmpOff, localMatrices[index], worldMatrices[index]);
        }

        stack[index] = false;
        done[index] = true;
    }

    private void simulateVrmSpringBones(ModelData model) {
        if (model.springBones.isEmpty()) {
            return;
        }

        float deltaTime = 1.0f / Math.max(1, ModConfig.physicsFps);
        for (ModelData.SpringBone spring : model.springBones) {
            simulateVrmSpringChain(model, spring, deltaTime);
        }
        computeWorldMatrices(model);
    }

    private void simulateVrmSpringChain(ModelData model, ModelData.SpringBone spring, float deltaTime) {
        for (int chainIndex = 0; chainIndex < spring.boneIndices.size(); chainIndex++) {
            int boneIndex = spring.boneIndices.get(chainIndex);
            if (boneIndex < 0 || boneIndex >= boneCount) {
                continue;
            }

            float[] tailLocalOffset = resolveSpringTailLocalOffset(model, spring, chainIndex, boneIndex);
            if (tailLocalOffset == null) {
                continue;
            }

            float tailLength = length(tailLocalOffset[0], tailLocalOffset[1], tailLocalOffset[2]);
            if (tailLength <= IK_EPS) {
                continue;
            }

            ModelData.Bone bone = model.bones.get(boneIndex);
            float[] boneOrigin = new float[]{
                    worldMatrices[boneIndex][12],
                    worldMatrices[boneIndex][13],
                    worldMatrices[boneIndex][14]
            };

            float[] currentLocalQuat = matrixToQuat(localMatrices[boneIndex]);
            float[] parentWorldQuat = bone.parentIndex >= 0 && bone.parentIndex < boneCount
                    ? matrixToQuat(worldMatrices[bone.parentIndex])
                    : IDENTITY_QUAT;
            float[] worldQuat = bone.parentIndex >= 0 && bone.parentIndex < boneCount
                    ? multiplyQuat(parentWorldQuat, currentLocalQuat)
                    : currentLocalQuat;

            float[] localTailDir = normalizeVector(tailLocalOffset[0], tailLocalOffset[1], tailLocalOffset[2]);
            if (localTailDir == null) {
                continue;
            }

            float[] animatedWorldDir = rotateVector(worldQuat, localTailDir[0], localTailDir[1], localTailDir[2]);
            float[] animatedTip = new float[]{
                    boneOrigin[0] + animatedWorldDir[0] * tailLength,
                    boneOrigin[1] + animatedWorldDir[1] * tailLength,
                    boneOrigin[2] + animatedWorldDir[2] * tailLength
            };

            float[] currentTip = springCurrentPositions.get(boneIndex);
            if (currentTip == null) {
                currentTip = animatedTip.clone();
                springCurrentPositions.put(boneIndex, currentTip);
            }

            float[] prevTip = springPrevPositions.get(boneIndex);
            if (prevTip == null) {
                prevTip = currentTip.clone();
                springPrevPositions.put(boneIndex, prevTip);
            }

            float drag = clamp(spring.dragForce, 0.0f, 1.0f);
            float[] gravityDir = spring.gravityDir != null && spring.gravityDir.length >= 3
                    ? normalizeVector(spring.gravityDir[0], spring.gravityDir[1], spring.gravityDir[2])
                    : null;
            if (gravityDir == null) {
                gravityDir = new float[]{0.0f, -1.0f, 0.0f};
            }

            float inertiaScale = 1.0f - drag;
            float stiffnessScale = Math.max(0.0f, spring.stiffnessForce) * deltaTime * deltaTime;
            float gravityScale = spring.gravityPower * deltaTime * deltaTime;

            float[] nextTip = new float[]{
                    currentTip[0] + (currentTip[0] - prevTip[0]) * inertiaScale
                            + (animatedTip[0] - currentTip[0]) * stiffnessScale
                            + gravityDir[0] * gravityScale,
                    currentTip[1] + (currentTip[1] - prevTip[1]) * inertiaScale
                            + (animatedTip[1] - currentTip[1]) * stiffnessScale
                            + gravityDir[1] * gravityScale,
                    currentTip[2] + (currentTip[2] - prevTip[2]) * inertiaScale
                            + (animatedTip[2] - currentTip[2]) * stiffnessScale
                            + gravityDir[2] * gravityScale
            };

            constrainTailLength(boneOrigin, nextTip, tailLength, animatedWorldDir);
            applySpringColliderConstraints(model, spring, boneOrigin, nextTip, spring.hitRadius, tailLength, animatedWorldDir);
            constrainTailLength(boneOrigin, nextTip, tailLength, animatedWorldDir);

            springPrevPositions.put(boneIndex, currentTip.clone());
            springCurrentPositions.put(boneIndex, nextTip.clone());
            applySpringRotation(model, boneIndex, tailLocalOffset, nextTip);
            computeWorldMatrices(model);
        }
    }

    private float[] resolveSpringTailLocalOffset(
            ModelData model,
            ModelData.SpringBone spring,
            int chainIndex,
            int boneIndex
    ) {
        if (chainIndex + 1 < spring.boneIndices.size()) {
            int childBoneIndex = spring.boneIndices.get(chainIndex + 1);
            if (childBoneIndex >= 0 && childBoneIndex < boneCount) {
                ModelData.Bone bone = model.bones.get(boneIndex);
                ModelData.Bone child = model.bones.get(childBoneIndex);
                return new float[]{
                        child.posX - bone.posX,
                        child.posY - bone.posY,
                        child.posZ - bone.posZ
                };
            }
        }

        int childBoneIndex = findFirstChildBoneIndex(model, boneIndex);
        if (childBoneIndex >= 0) {
            ModelData.Bone bone = model.bones.get(boneIndex);
            ModelData.Bone child = model.bones.get(childBoneIndex);
            return new float[]{
                    child.posX - bone.posX,
                    child.posY - bone.posY,
                    child.posZ - bone.posZ
            };
        }

        return buildFallbackTailOffset(model, boneIndex);
    }

    private int findFirstChildBoneIndex(ModelData model, int parentBoneIndex) {
        for (int i = 0; i < model.bones.size(); i++) {
            if (model.bones.get(i).parentIndex == parentBoneIndex) {
                return i;
            }
        }
        return -1;
    }

    private float[] buildFallbackTailOffset(ModelData model, int boneIndex) {
        ModelData.Bone bone = model.bones.get(boneIndex);
        if (bone.parentIndex >= 0 && bone.parentIndex < boneCount) {
            ModelData.Bone parent = model.bones.get(bone.parentIndex);
            float[] dir = normalizeVector(
                    bone.posX - parent.posX,
                    bone.posY - parent.posY,
                    bone.posZ - parent.posZ);
            if (dir != null) {
                return new float[]{dir[0] * 0.07f, dir[1] * 0.07f, dir[2] * 0.07f};
            }
        }
        return new float[]{0.0f, 0.07f, 0.0f};
    }

    private void applySpringColliderConstraints(
            ModelData model,
            ModelData.SpringBone spring,
            float[] boneOrigin,
            float[] tipPosition,
            float hitRadius,
            float tailLength,
            float[] fallbackDir
    ) {
        if (spring.colliderIndices.isEmpty() || model.springColliders.isEmpty()) {
            return;
        }

        for (Integer colliderIndex : spring.colliderIndices) {
            if (colliderIndex == null || colliderIndex < 0 || colliderIndex >= model.springColliders.size()) {
                continue;
            }

            ModelData.SpringCollider collider = model.springColliders.get(colliderIndex);
            if (collider.boneIndex < 0 || collider.boneIndex >= boneCount) {
                continue;
            }

            float[] colliderCenter = transformPoint(worldMatrices[collider.boneIndex], collider.offset);
            float dx = tipPosition[0] - colliderCenter[0];
            float dy = tipPosition[1] - colliderCenter[1];
            float dz = tipPosition[2] - colliderCenter[2];
            float distance = length(dx, dy, dz);
            float minDistance = Math.max(0.0f, hitRadius) + Math.max(0.0f, collider.radius);
            if (distance >= minDistance) {
                continue;
            }

            if (distance <= IK_EPS) {
                dx = fallbackDir[0];
                dy = fallbackDir[1];
                dz = fallbackDir[2];
                distance = length(dx, dy, dz);
                if (distance <= IK_EPS) {
                    dx = 0.0f;
                    dy = 1.0f;
                    dz = 0.0f;
                    distance = 1.0f;
                }
            }

            float scale = minDistance / distance;
            tipPosition[0] = colliderCenter[0] + dx * scale;
            tipPosition[1] = colliderCenter[1] + dy * scale;
            tipPosition[2] = colliderCenter[2] + dz * scale;
            constrainTailLength(boneOrigin, tipPosition, tailLength, fallbackDir);
        }
    }

    private void constrainTailLength(float[] boneOrigin, float[] tipPosition, float tailLength, float[] fallbackDir) {
        float dx = tipPosition[0] - boneOrigin[0];
        float dy = tipPosition[1] - boneOrigin[1];
        float dz = tipPosition[2] - boneOrigin[2];
        float distance = length(dx, dy, dz);
        if (distance <= IK_EPS) {
            tipPosition[0] = boneOrigin[0] + fallbackDir[0] * tailLength;
            tipPosition[1] = boneOrigin[1] + fallbackDir[1] * tailLength;
            tipPosition[2] = boneOrigin[2] + fallbackDir[2] * tailLength;
            return;
        }

        float scale = tailLength / distance;
        tipPosition[0] = boneOrigin[0] + dx * scale;
        tipPosition[1] = boneOrigin[1] + dy * scale;
        tipPosition[2] = boneOrigin[2] + dz * scale;
    }

    private void applySpringRotation(ModelData model, int boneIndex, float[] tailLocalOffset, float[] targetTip) {
        float[] origin = new float[]{
                worldMatrices[boneIndex][12],
                worldMatrices[boneIndex][13],
                worldMatrices[boneIndex][14]
        };
        float[] desiredWorldDir = normalizeVector(
                targetTip[0] - origin[0],
                targetTip[1] - origin[1],
                targetTip[2] - origin[2]);
        float[] restLocalDir = normalizeVector(tailLocalOffset[0], tailLocalOffset[1], tailLocalOffset[2]);
        if (desiredWorldDir == null || restLocalDir == null) {
            return;
        }

        ModelData.Bone bone = model.bones.get(boneIndex);
        float[] currentLocalQuat = matrixToQuat(localMatrices[boneIndex]);
        float[] currentLocalDir = rotateVector(currentLocalQuat, restLocalDir[0], restLocalDir[1], restLocalDir[2]);
        float[] parentWorldQuat = bone.parentIndex >= 0 && bone.parentIndex < boneCount
                ? matrixToQuat(worldMatrices[bone.parentIndex])
                : IDENTITY_QUAT;
        float[] desiredLocalDir = bone.parentIndex >= 0 && bone.parentIndex < boneCount
                ? rotateVector(inverseQuat(parentWorldQuat), desiredWorldDir[0], desiredWorldDir[1], desiredWorldDir[2])
                : desiredWorldDir;

        float[] deltaQuat = quatBetweenVectors(currentLocalDir, desiredLocalDir);
        float[] newLocalQuat = multiplyQuat(deltaQuat, currentLocalQuat);
        setRotation(localMatrices[boneIndex], normalizeQuat(newLocalQuat));
    }

    private float[] transformPoint(float[] matrix, float[] point) {
        if (point == null || point.length < 3) {
            return new float[]{matrix[12], matrix[13], matrix[14]};
        }
        return new float[]{
                matrix[0] * point[0] + matrix[4] * point[1] + matrix[8] * point[2] + matrix[12],
                matrix[1] * point[0] + matrix[5] * point[1] + matrix[9] * point[2] + matrix[13],
                matrix[2] * point[0] + matrix[6] * point[1] + matrix[10] * point[2] + matrix[14]
        };
    }

    private void initPhysics(ModelData model) {
        destroyPhysics();
        activePhysicsMode = ModConfig.physicsMode;
        activePhysicsConfigHash = buildPhysicsConfigHash();
        springPrevPositions.clear();
        springCurrentPositions.clear();
    }

    private void destroyPhysics() {
        activePhysicsConfigHash = Integer.MIN_VALUE;
        springPrevPositions.clear();
        springCurrentPositions.clear();
    }

    private int buildPhysicsConfigHash() {
        int hash = 17;
        hash = 31 * hash + ModConfig.physicsMode;
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsGravity);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsStiffness);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsDamping);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsWindX);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsWindY);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsWindZ);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsWindStrength);
        hash = 31 * hash + ModConfig.physicsFps;
        hash = 31 * hash + ModConfig.physicsMaxSteps;
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsCollisionRadius);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsHairStiffness);
        hash = 31 * hash + Float.floatToIntBits(ModConfig.physicsSkirtStiffness);
        return hash;
    }

    private void skinVertices(ModelData model, float[] morphDisp, float[] outPos, float[] outNrm) {
        int globalOffset = 0;
        for (ModelData.Mesh mesh : model.meshes) {
            boolean hasNorm = mesh.normals != null && mesh.normals.length >= mesh.vertexCount * 3;
            for (int v = 0; v < mesh.vertexCount; v++) {
                int gi = globalOffset + v;
                int vi3 = v * 3;
                int gi3 = gi * 3;

                float srcX = mesh.positions[vi3];
                float srcY = mesh.positions[vi3 + 1];
                float srcZ = mesh.positions[vi3 + 2];
                if (morphDisp != null && gi3 + 2 < morphDisp.length) {
                    srcX += morphDisp[gi3];
                    srcY += morphDisp[gi3 + 1];
                    srcZ += morphDisp[gi3 + 2];
                }

                float srcNX = hasNorm ? mesh.normals[vi3] : 0.0f;
                float srcNY = hasNorm ? mesh.normals[vi3 + 1] : 1.0f;
                float srcNZ = hasNorm ? mesh.normals[vi3 + 2] : 0.0f;

                float dstX = 0.0f, dstY = 0.0f, dstZ = 0.0f;
                float dnX = 0.0f, dnY = 0.0f, dnZ = 0.0f;
                if (!mesh.hasSkinning()) {
                    dstX = srcX;
                    dstY = srcY;
                    dstZ = srcZ;
                    dnX = srcNX;
                    dnY = srcNY;
                    dnZ = srcNZ;
                } else if (mesh.hasSdef
                        && ModConfig.sdefEnabled
                        && mesh.weightTypes != null
                        && v < mesh.weightTypes.length
                        && mesh.weightTypes[v] == 3
                        && mesh.sdefC != null
                        && mesh.sdefR0 != null
                        && mesh.sdefR1 != null) {
                    int base = v * 4;
                    int bi0 = mesh.boneIndices[base];
                    int bi1 = mesh.boneIndices[base + 1];
                    float w0 = mesh.boneWeights[base];
                    float w1 = mesh.boneWeights[base + 1];

                    if (bi0 >= 0 && bi0 < boneCount && bi1 >= 0 && bi1 < boneCount) {
                        int si = v * 3;
                        float cx = mesh.sdefC[si];
                        float cy = mesh.sdefC[si + 1];
                        float cz = mesh.sdefC[si + 2];

                        float[] m0 = skinningMatrices[bi0];
                        float[] m1 = skinningMatrices[bi1];
                        float[] q0 = matrixToQuat(m0);
                        float[] q1 = matrixToQuat(m1);
                        float[] qs = slerpQuat(q0, q1, w1);
                        float[] rotMat = quatToMatrix(qs);

                        float tcx = (m0[0] * cx + m0[4] * cy + m0[8] * cz + m0[12]) * w0
                                + (m1[0] * cx + m1[4] * cy + m1[8] * cz + m1[12]) * w1;
                        float tcy = (m0[1] * cx + m0[5] * cy + m0[9] * cz + m0[13]) * w0
                                + (m1[1] * cx + m1[5] * cy + m1[9] * cz + m1[13]) * w1;
                        float tcz = (m0[2] * cx + m0[6] * cy + m0[10] * cz + m0[14]) * w0
                                + (m1[2] * cx + m1[6] * cy + m1[10] * cz + m1[14]) * w1;

                        float rx = srcX - cx;
                        float ry = srcY - cy;
                        float rz = srcZ - cz;
                        dstX = rotMat[0] * rx + rotMat[4] * ry + rotMat[8] * rz + tcx;
                        dstY = rotMat[1] * rx + rotMat[5] * ry + rotMat[9] * rz + tcy;
                        dstZ = rotMat[2] * rx + rotMat[6] * ry + rotMat[10] * rz + tcz;

                        dnX = rotMat[0] * srcNX + rotMat[4] * srcNY + rotMat[8] * srcNZ;
                        dnY = rotMat[1] * srcNX + rotMat[5] * srcNY + rotMat[9] * srcNZ;
                        dnZ = rotMat[2] * srcNX + rotMat[6] * srcNY + rotMat[10] * srcNZ;
                    } else {
                        dstX = srcX;
                        dstY = srcY;
                        dstZ = srcZ;
                        dnX = srcNX;
                        dnY = srcNY;
                        dnZ = srcNZ;
                    }
                } else {
                    int base = v * 4;
                    for (int b = 0; b < 4; b++) {
                        int bi = mesh.boneIndices[base + b];
                        float w = mesh.boneWeights[base + b];
                        if (w <= 0.0f || bi < 0 || bi >= boneCount) {
                            continue;
                        }
                        float[] m = skinningMatrices[bi];
                        dstX += (m[0] * srcX + m[4] * srcY + m[8] * srcZ + m[12]) * w;
                        dstY += (m[1] * srcX + m[5] * srcY + m[9] * srcZ + m[13]) * w;
                        dstZ += (m[2] * srcX + m[6] * srcY + m[10] * srcZ + m[14]) * w;

                        dnX += (m[0] * srcNX + m[4] * srcNY + m[8] * srcNZ) * w;
                        dnY += (m[1] * srcNX + m[5] * srcNY + m[9] * srcNZ) * w;
                        dnZ += (m[2] * srcNX + m[6] * srcNY + m[10] * srcNZ) * w;
                    }
                }

                outPos[gi3] = dstX;
                outPos[gi3 + 1] = dstY;
                outPos[gi3 + 2] = dstZ;

                float nLen = (float) Math.sqrt(dnX * dnX + dnY * dnY + dnZ * dnZ);
                if (nLen > 0.0001f) {
                    outNrm[gi3] = dnX / nLen;
                    outNrm[gi3 + 1] = dnY / nLen;
                    outNrm[gi3 + 2] = dnZ / nLen;
                } else {
                    outNrm[gi3] = srcNX;
                    outNrm[gi3 + 1] = srcNY;
                    outNrm[gi3 + 2] = srcNZ;
                }
            }

            globalOffset += mesh.vertexCount;
        }
    }

    private static float distanceSq(float ax, float ay, float az, float bx, float by, float bz) {
        float dx = ax - bx;
        float dy = ay - by;
        float dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }

    private static float length(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float[] normalizeVector(float x, float y, float z) {
        float len = length(x, y, z);
        if (len <= IK_EPS) {
            return null;
        }
        return new float[]{x / len, y / len, z / len};
    }

    private static float[] matrixToQuat(float[] m) {
        float[] q = new float[4];
        float trace = m[0] + m[5] + m[10];
        if (trace > 0.0f) {
            float s = (float) Math.sqrt(trace + 1.0f) * 2.0f;
            q[3] = 0.25f * s;
            q[0] = (m[9] - m[6]) / s;
            q[1] = (m[2] - m[8]) / s;
            q[2] = (m[4] - m[1]) / s;
        } else if (m[0] > m[5] && m[0] > m[10]) {
            float s = (float) Math.sqrt(1.0f + m[0] - m[5] - m[10]) * 2.0f;
            q[3] = (m[9] - m[6]) / s;
            q[0] = 0.25f * s;
            q[1] = (m[1] + m[4]) / s;
            q[2] = (m[2] + m[8]) / s;
        } else if (m[5] > m[10]) {
            float s = (float) Math.sqrt(1.0f + m[5] - m[0] - m[10]) * 2.0f;
            q[3] = (m[2] - m[8]) / s;
            q[0] = (m[1] + m[4]) / s;
            q[1] = 0.25f * s;
            q[2] = (m[6] + m[9]) / s;
        } else {
            float s = (float) Math.sqrt(1.0f + m[10] - m[0] - m[5]) * 2.0f;
            q[3] = (m[4] - m[1]) / s;
            q[0] = (m[2] + m[8]) / s;
            q[1] = (m[6] + m[9]) / s;
            q[2] = 0.25f * s;
        }
        return normalizeQuat(q);
    }

    private static float[] multiplyQuatRaw(float[] a, float[] b) {
        return new float[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
        };
    }

    private static float[] multiplyQuat(float[] a, float[] b) {
        return normalizeQuat(multiplyQuatRaw(a, b));
    }

    private static float[] inverseQuat(float[] q) {
        float lenSq = q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3];
        if (lenSq <= IK_EPS) {
            return new float[]{0.0f, 0.0f, 0.0f, 1.0f};
        }
        return new float[]{-q[0] / lenSq, -q[1] / lenSq, -q[2] / lenSq, q[3] / lenSq};
    }

    private static float[] quatFromAxisAngle(float x, float y, float z, float angle) {
        float len = length(x, y, z);
        if (len <= IK_EPS || Math.abs(angle) <= IK_EPS) {
            return new float[]{0.0f, 0.0f, 0.0f, 1.0f};
        }
        float half = angle * 0.5f;
        float scale = (float) Math.sin(half) / len;
        return normalizeQuat(new float[]{x * scale, y * scale, z * scale, (float) Math.cos(half)});
    }

    private static float[] quatFromEulerXYZ(float x, float y, float z) {
        float[] qx = quatFromAxisAngle(1.0f, 0.0f, 0.0f, x);
        float[] qy = quatFromAxisAngle(0.0f, 1.0f, 0.0f, y);
        float[] qz = quatFromAxisAngle(0.0f, 0.0f, 1.0f, z);
        return multiplyQuat(multiplyQuat(qz, qy), qx);
    }

    private static float[] quatToEulerXYZ(float[] q) {
        float[] m = quatToMatrix(q);
        float sy = clamp(-m[2], -1.0f, 1.0f);
        float y = (float) Math.asin(sy);
        float cy = (float) Math.cos(y);

        float x;
        float z;
        if (Math.abs(cy) > 1.0e-5f) {
            x = (float) Math.atan2(m[6], m[10]);
            z = (float) Math.atan2(m[1], m[0]);
        } else {
            x = (float) Math.atan2(-m[9], m[5]);
            z = 0.0f;
        }
        return new float[]{x, y, z};
    }

    private static float[] rotateVector(float[] quat, float x, float y, float z) {
        float[] p = new float[]{x, y, z, 0.0f};
        float[] result = multiplyQuatRaw(multiplyQuatRaw(quat, p), inverseQuat(quat));
        return new float[]{result[0], result[1], result[2]};
    }

    private static float[] quatBetweenVectors(float[] from, float[] to) {
        float[] fromDir = normalizeVector(from[0], from[1], from[2]);
        float[] toDir = normalizeVector(to[0], to[1], to[2]);
        if (fromDir == null || toDir == null) {
            return IDENTITY_QUAT.clone();
        }

        float dot = clamp(
                fromDir[0] * toDir[0] + fromDir[1] * toDir[1] + fromDir[2] * toDir[2],
                -1.0f,
                1.0f);
        if (dot >= 1.0f - IK_EPS) {
            return IDENTITY_QUAT.clone();
        }

        if (dot <= -1.0f + IK_EPS) {
            float[] axis = normalizeVector(-fromDir[1], fromDir[0], 0.0f);
            if (axis == null) {
                axis = normalizeVector(0.0f, -fromDir[2], fromDir[1]);
            }
            if (axis == null) {
                axis = new float[]{0.0f, 1.0f, 0.0f};
            }
            return quatFromAxisAngle(axis[0], axis[1], axis[2], (float) Math.PI);
        }

        float axisX = fromDir[1] * toDir[2] - fromDir[2] * toDir[1];
        float axisY = fromDir[2] * toDir[0] - fromDir[0] * toDir[2];
        float axisZ = fromDir[0] * toDir[1] - fromDir[1] * toDir[0];
        float s = (float) Math.sqrt((1.0f + dot) * 2.0f);
        float invS = 1.0f / s;
        return normalizeQuat(new float[]{
                axisX * invS,
                axisY * invS,
                axisZ * invS,
                s * 0.5f
        });
    }

    private static float[] projectQuatToAxis(float[] q, float axisX, float axisY, float axisZ) {
        float[] axis = normalizeVector(axisX, axisY, axisZ);
        if (axis == null) {
            return q;
        }
        float dot = q[0] * axis[0] + q[1] * axis[1] + q[2] * axis[2];
        float[] twist = new float[]{axis[0] * dot, axis[1] * dot, axis[2] * dot, q[3]};
        return normalizeQuat(twist);
    }

    private static float[] slerpQuat(float[] a, float[] b, float t) {
        float dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3];
        float[] end = new float[]{b[0], b[1], b[2], b[3]};
        if (dot < 0.0f) {
            dot = -dot;
            end[0] = -end[0];
            end[1] = -end[1];
            end[2] = -end[2];
            end[3] = -end[3];
        }

        if (dot > 0.9995f) {
            return normalizeQuat(new float[]{
                    a[0] + t * (end[0] - a[0]),
                    a[1] + t * (end[1] - a[1]),
                    a[2] + t * (end[2] - a[2]),
                    a[3] + t * (end[3] - a[3])
            });
        }

        float theta0 = (float) Math.acos(dot);
        float theta = theta0 * t;
        float sinTheta = (float) Math.sin(theta);
        float sinTheta0 = (float) Math.sin(theta0);
        float s0 = (float) Math.cos(theta) - dot * sinTheta / sinTheta0;
        float s1 = sinTheta / sinTheta0;

        return normalizeQuat(new float[]{
                a[0] * s0 + end[0] * s1,
                a[1] * s0 + end[1] * s1,
                a[2] * s0 + end[2] * s1,
                a[3] * s0 + end[3] * s1
        });
    }

    private static float[] normalizeQuat(float[] q) {
        float len = (float) Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]);
        if (len < 1e-8f) {
            return new float[]{0.0f, 0.0f, 0.0f, 1.0f};
        }
        q[0] /= len;
        q[1] /= len;
        q[2] /= len;
        q[3] /= len;
        return q;
    }

    private static float[] quatToMatrix(float[] q) {
        float x = q[0];
        float y = q[1];
        float z = q[2];
        float w = q[3];
        float[] m = new float[16];
        float xx = x * x;
        float yy = y * y;
        float zz = z * z;
        float xy = x * y;
        float xz = x * z;
        float yz = y * z;
        float wx = w * x;
        float wy = w * y;
        float wz = w * z;

        m[0] = 1.0f - 2.0f * (yy + zz);
        m[1] = 2.0f * (xy + wz);
        m[2] = 2.0f * (xz - wy);
        m[3] = 0.0f;
        m[4] = 2.0f * (xy - wz);
        m[5] = 1.0f - 2.0f * (xx + zz);
        m[6] = 2.0f * (yz + wx);
        m[7] = 0.0f;
        m[8] = 2.0f * (xz + wy);
        m[9] = 2.0f * (yz - wx);
        m[10] = 1.0f - 2.0f * (xx + yy);
        m[11] = 0.0f;
        m[12] = 0.0f;
        m[13] = 0.0f;
        m[14] = 0.0f;
        m[15] = 1.0f;
        return m;
    }

    private static void setRotation(float[] matrix, float[] quat) {
        float tx = matrix[12];
        float ty = matrix[13];
        float tz = matrix[14];
        float[] rot = quatToMatrix(quat);
        System.arraycopy(rot, 0, matrix, 0, 16);
        matrix[12] = tx;
        matrix[13] = ty;
        matrix[14] = tz;
    }

    private static void setIdentity(float[] m) {
        Arrays.fill(m, 0.0f);
        m[0] = 1.0f;
        m[5] = 1.0f;
        m[10] = 1.0f;
        m[15] = 1.0f;
    }

    private static void setTranslation(float[] m, float x, float y, float z) {
        m[0] = 1.0f; m[1] = 0.0f; m[2] = 0.0f; m[3] = 0.0f;
        m[4] = 0.0f; m[5] = 1.0f; m[6] = 0.0f; m[7] = 0.0f;
        m[8] = 0.0f; m[9] = 0.0f; m[10] = 1.0f; m[11] = 0.0f;
        m[12] = x;   m[13] = y;   m[14] = z;   m[15] = 1.0f;
    }

    /**
     * out = a * b (column-major).
     */
    private static void multiply(float[] a, float[] b, float[] out) {
        for (int col = 0; col < 4; col++) {
            int c4 = col * 4;
            for (int row = 0; row < 4; row++) {
                out[c4 + row] =
                        a[row] * b[c4] +
                        a[4 + row] * b[c4 + 1] +
                        a[8 + row] * b[c4 + 2] +
                        a[12 + row] * b[c4 + 3];
            }
        }
    }

    private static void invertMatrix(float[] m, float[] out) {
        float a00 = m[0], a01 = m[1], a02 = m[2], a03 = m[3];
        float a10 = m[4], a11 = m[5], a12 = m[6], a13 = m[7];
        float a20 = m[8], a21 = m[9], a22 = m[10], a23 = m[11];
        float a30 = m[12], a31 = m[13], a32 = m[14], a33 = m[15];

        float b00 = a00 * a11 - a01 * a10;
        float b01 = a00 * a12 - a02 * a10;
        float b02 = a00 * a13 - a03 * a10;
        float b03 = a01 * a12 - a02 * a11;
        float b04 = a01 * a13 - a03 * a11;
        float b05 = a02 * a13 - a03 * a12;
        float b06 = a20 * a31 - a21 * a30;
        float b07 = a20 * a32 - a22 * a30;
        float b08 = a20 * a33 - a23 * a30;
        float b09 = a21 * a32 - a22 * a31;
        float b10 = a21 * a33 - a23 * a31;
        float b11 = a22 * a33 - a23 * a32;

        float det = b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06;
        if (Math.abs(det) < 1e-10f) {
            setIdentity(out);
            return;
        }
        float inv = 1.0f / det;

        out[0] = (a11 * b11 - a12 * b10 + a13 * b09) * inv;
        out[4] = (-a10 * b11 + a12 * b08 - a13 * b07) * inv;
        out[8] = (a10 * b10 - a11 * b08 + a13 * b06) * inv;
        out[12] = (-a10 * b09 + a11 * b07 - a12 * b06) * inv;

        out[1] = (-a01 * b11 + a02 * b10 - a03 * b09) * inv;
        out[5] = (a00 * b11 - a02 * b08 + a03 * b07) * inv;
        out[9] = (-a00 * b10 + a01 * b08 - a03 * b06) * inv;
        out[13] = (a00 * b09 - a01 * b07 + a02 * b06) * inv;

        out[2] = (a31 * b05 - a32 * b04 + a33 * b03) * inv;
        out[6] = (-a30 * b05 + a32 * b02 - a33 * b01) * inv;
        out[10] = (a30 * b04 - a31 * b02 + a33 * b00) * inv;
        out[14] = (-a30 * b03 + a31 * b01 - a32 * b00) * inv;

        out[3] = (-a21 * b05 + a22 * b04 - a23 * b03) * inv;
        out[7] = (a20 * b05 - a22 * b02 + a23 * b01) * inv;
        out[11] = (-a20 * b04 + a21 * b02 - a23 * b00) * inv;
        out[15] = (a20 * b03 - a21 * b01 + a22 * b00) * inv;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public int getBoneCount() {
        return boneCount;
    }

    public float[][] getSkinningMatrices() {
        return skinningMatrices;
    }
}
