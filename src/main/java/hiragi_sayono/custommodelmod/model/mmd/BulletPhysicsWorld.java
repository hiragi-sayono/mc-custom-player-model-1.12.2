package hiragi_sayono.custommodelmod.model.mmd;

import com.bulletphysics.collision.broadphase.BroadphaseInterface;
import com.bulletphysics.collision.broadphase.DbvtBroadphase;
import com.bulletphysics.collision.dispatch.CollisionConfiguration;
import com.bulletphysics.collision.dispatch.CollisionDispatcher;
import com.bulletphysics.collision.dispatch.CollisionFlags;
import com.bulletphysics.collision.dispatch.CollisionObject;
import com.bulletphysics.collision.dispatch.DefaultCollisionConfiguration;
import com.bulletphysics.collision.shapes.BoxShape;
import com.bulletphysics.collision.shapes.CapsuleShape;
import com.bulletphysics.collision.shapes.CollisionShape;
import com.bulletphysics.collision.shapes.SphereShape;
import com.bulletphysics.dynamics.DiscreteDynamicsWorld;
import com.bulletphysics.dynamics.RigidBody;
import com.bulletphysics.dynamics.RigidBodyConstructionInfo;
import com.bulletphysics.dynamics.constraintsolver.ConstraintSolver;
import com.bulletphysics.dynamics.constraintsolver.Generic6DofConstraint;
import com.bulletphysics.dynamics.constraintsolver.RotationalLimitMotor;
import com.bulletphysics.dynamics.constraintsolver.SequentialImpulseConstraintSolver;
import com.bulletphysics.dynamics.constraintsolver.TranslationalLimitMotor;
import com.bulletphysics.dynamics.constraintsolver.TypedConstraint;
import com.bulletphysics.linearmath.DefaultMotionState;
import com.bulletphysics.linearmath.Transform;
import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;

import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;
import java.util.ArrayList;
import java.util.List;

/**
 * Full PMX rigid-body simulation backed by JBullet.
 *
 * This implementation keeps the existing BoneAnimator architecture and
 * applies Bullet results back into the bone local matrices after each step.
 */
public class BulletPhysicsWorld {

    private static class BodyBinding {
        ModelData.RigidBody source;
        RigidBody rigidBody;
        CollisionShape shape;
        int boneIndex;
        int physicsMode;
        short group;
        short mask;
        float[] bindWorldMatrix;
        float[] boneToBodyMatrix;
        float[] bodyToBoneMatrix;
    }

    private boolean initialized;

    private DiscreteDynamicsWorld dynamicsWorld;
    private CollisionConfiguration collisionConfiguration;
    private CollisionDispatcher dispatcher;
    private BroadphaseInterface broadphase;
    private ConstraintSolver solver;

    private final List<BodyBinding> bodyBindings = new ArrayList<>();
    private final List<TypedConstraint> constraints = new ArrayList<>();
    private final List<CollisionShape> collisionShapes = new ArrayList<>();

    private float[][] bindWorldMatrices;
    private float[][] bindLocalMatrices;
    private float[][] inverseBindLocalMatrices;

    private long lastSimNanos;

    public boolean isInitialized() {
        return initialized;
    }

    public void init(ModelData model) {
        destroy();
        if (model == null || model.rigidBodies.isEmpty()) {
            return;
        }

        try {
            collisionConfiguration = new DefaultCollisionConfiguration();
            dispatcher = new CollisionDispatcher(collisionConfiguration);
            broadphase = new DbvtBroadphase();
            solver = new SequentialImpulseConstraintSolver();
            dynamicsWorld = new DiscreteDynamicsWorld(dispatcher, broadphase, solver, collisionConfiguration);
            dynamicsWorld.setGravity(new Vector3f(0.0f, ModConfig.physicsGravity, 0.0f));

            computeBindMatrices(model);
            initRigidBodies(model);
            initConstraints(model);

            initialized = !bodyBindings.isEmpty();
            lastSimNanos = System.nanoTime();

            if (initialized) {
                CustomModelMod.LOGGER.info(
                        "Initialized Bullet physics world (rigid bodies: {}, joints: {})",
                        model.rigidBodies.size(), model.joints.size());
            }
        } catch (Throwable t) {
            CustomModelMod.LOGGER.error("Failed to initialize Bullet physics world.", t);
            destroy();
        }
    }

    public void simulate(ModelData model, float[][] worldMatrices, float[][] localMatrices) {
        if (!initialized || dynamicsWorld == null || model == null) {
            return;
        }

        float fixedStep = 1.0f / Math.max(30, ModConfig.physicsFps);
        float deltaTime = getDeltaTime(fixedStep);
        dynamicsWorld.setGravity(new Vector3f(0.0f, ModConfig.physicsGravity, 0.0f));

        syncKinematicBodies(worldMatrices);
        dynamicsWorld.stepSimulation(deltaTime, Math.max(1, ModConfig.physicsMaxSteps), fixedStep);
        applyDynamicBodiesToBones(model, worldMatrices, localMatrices);
    }

    public void reset(ModelData model) {
        if (!initialized) {
            return;
        }

        for (BodyBinding binding : bodyBindings) {
            Transform transform = toTransform(binding.bindWorldMatrix);
            binding.rigidBody.setWorldTransform(transform);
            if (binding.rigidBody.getMotionState() != null) {
                binding.rigidBody.getMotionState().setWorldTransform(transform);
            }
            binding.rigidBody.setInterpolationWorldTransform(transform);
            binding.rigidBody.setLinearVelocity(new Vector3f());
            binding.rigidBody.setAngularVelocity(new Vector3f());
            binding.rigidBody.clearForces();
            binding.rigidBody.activate();
        }
        lastSimNanos = System.nanoTime();
    }

    public void destroy() {
        if (dynamicsWorld != null) {
            for (TypedConstraint constraint : constraints) {
                dynamicsWorld.removeConstraint(constraint);
            }
            for (BodyBinding binding : bodyBindings) {
                dynamicsWorld.removeRigidBody(binding.rigidBody);
            }
        }

        constraints.clear();
        bodyBindings.clear();
        collisionShapes.clear();

        dynamicsWorld = null;
        solver = null;
        broadphase = null;
        dispatcher = null;
        collisionConfiguration = null;

        bindWorldMatrices = null;
        bindLocalMatrices = null;
        inverseBindLocalMatrices = null;
        lastSimNanos = 0L;
        initialized = false;
    }

    private void initRigidBodies(ModelData model) {
        for (ModelData.RigidBody source : model.rigidBodies) {
            CollisionShape shape = createShape(source);
            collisionShapes.add(shape);

            float[] bodyWorld = composeTransform(source.posX, source.posY, source.posZ,
                    source.rotX, source.rotY, source.rotZ);

            BodyBinding binding = new BodyBinding();
            binding.source = source;
            binding.shape = shape;
            binding.boneIndex = source.boneIndex;
            binding.physicsMode = source.physicsMode;
            binding.group = toBulletGroup(source.group);
            binding.mask = toBulletMask(source.collisionGroup);
            binding.bindWorldMatrix = bodyWorld;
            binding.boneToBodyMatrix = new float[16];
            binding.bodyToBoneMatrix = new float[16];

            if (binding.boneIndex >= 0 && binding.boneIndex < bindWorldMatrices.length) {
                float[] invBoneWorld = new float[16];
                invertMatrix(bindWorldMatrices[binding.boneIndex], invBoneWorld);
                multiply(invBoneWorld, bodyWorld, binding.boneToBodyMatrix);
                invertMatrix(binding.boneToBodyMatrix, binding.bodyToBoneMatrix);
            } else {
                setIdentity(binding.boneToBodyMatrix);
                setIdentity(binding.bodyToBoneMatrix);
            }

            float mass = source.physicsMode == 0 ? 0.0f : Math.max(source.mass, 0.0001f);
            Vector3f localInertia = new Vector3f();
            if (mass > 0.0f) {
                shape.calculateLocalInertia(mass, localInertia);
            }

            Transform initialTransform = toTransform(bodyWorld);
            DefaultMotionState motionState = new DefaultMotionState(initialTransform);
            RigidBodyConstructionInfo info = new RigidBodyConstructionInfo(mass, motionState, shape, localInertia);
            info.linearDamping = clamp01(source.linearDamping);
            info.angularDamping = clamp01(source.angularDamping);
            info.restitution = Math.max(0.0f, source.restitution);
            info.friction = Math.max(0.0f, source.friction);

            RigidBody body = new RigidBody(info);
            body.setDamping(clamp01(source.linearDamping), clamp01(source.angularDamping));
            body.setRestitution(Math.max(0.0f, source.restitution));
            body.setFriction(Math.max(0.0f, source.friction));
            body.setSleepingThresholds(0.0f, 0.0f);

            if (source.physicsMode == 0) {
                body.setCollisionFlags(body.getCollisionFlags() | CollisionFlags.KINEMATIC_OBJECT);
            }
            body.setActivationState(CollisionObject.DISABLE_DEACTIVATION);

            dynamicsWorld.addRigidBody(body, binding.group, binding.mask);

            binding.rigidBody = body;
            bodyBindings.add(binding);
        }
    }

    private void initConstraints(ModelData model) {
        for (ModelData.Joint joint : model.joints) {
            if (joint.type != 0) {
                continue;
            }
            if (joint.rigidBodyIndexA < 0 || joint.rigidBodyIndexA >= bodyBindings.size()
                    || joint.rigidBodyIndexB < 0 || joint.rigidBodyIndexB >= bodyBindings.size()) {
                continue;
            }

            BodyBinding bodyA = bodyBindings.get(joint.rigidBodyIndexA);
            BodyBinding bodyB = bodyBindings.get(joint.rigidBodyIndexB);

            float[] jointWorld = composeTransform(joint.posX, joint.posY, joint.posZ,
                    joint.rotX, joint.rotY, joint.rotZ);
            float[] invBodyA = new float[16];
            float[] invBodyB = new float[16];
            float[] frameA = new float[16];
            float[] frameB = new float[16];

            invertMatrix(bodyA.bindWorldMatrix, invBodyA);
            invertMatrix(bodyB.bindWorldMatrix, invBodyB);
            multiply(invBodyA, jointWorld, frameA);
            multiply(invBodyB, jointWorld, frameB);

            Generic6DofConstraint constraint = new Generic6DofConstraint(
                    bodyA.rigidBody, bodyB.rigidBody, toTransform(frameA), toTransform(frameB), true);

            Vector3f linearLower = new Vector3f(
                    joint.posLowerX,
                    joint.posLowerY,
                    -joint.posUpperZ);
            Vector3f linearUpper = new Vector3f(
                    joint.posUpperX,
                    joint.posUpperY,
                    -joint.posLowerZ);
            Vector3f angularLower = new Vector3f(
                    joint.rotLowerX,
                    -joint.rotUpperY,
                    -joint.rotUpperZ);
            Vector3f angularUpper = new Vector3f(
                    joint.rotUpperX,
                    -joint.rotLowerY,
                    -joint.rotLowerZ);

            constraint.setLinearLowerLimit(linearLower);
            constraint.setLinearUpperLimit(linearUpper);
            constraint.setAngularLowerLimit(angularLower);
            constraint.setAngularUpperLimit(angularUpper);

            configureConstraintResponse(constraint, joint);

            dynamicsWorld.addConstraint(constraint, true);
            constraints.add(constraint);
        }
    }

    private void syncKinematicBodies(float[][] worldMatrices) {
        for (BodyBinding binding : bodyBindings) {
            if (binding.physicsMode != 0 || binding.boneIndex < 0 || binding.boneIndex >= worldMatrices.length) {
                continue;
            }

            float[] targetWorld = new float[16];
            multiply(worldMatrices[binding.boneIndex], binding.boneToBodyMatrix, targetWorld);

            Transform transform = toTransform(targetWorld);
            binding.rigidBody.setWorldTransform(transform);
            if (binding.rigidBody.getMotionState() != null) {
                binding.rigidBody.getMotionState().setWorldTransform(transform);
            }
            binding.rigidBody.setInterpolationWorldTransform(transform);
            binding.rigidBody.setLinearVelocity(new Vector3f());
            binding.rigidBody.setAngularVelocity(new Vector3f());
            binding.rigidBody.clearForces();
            binding.rigidBody.activate();
        }
    }

    private void applyDynamicBodiesToBones(ModelData model, float[][] worldMatrices, float[][] localMatrices) {
        float[][] physicsWorldByBone = new float[model.bones.size()][];

        for (BodyBinding binding : bodyBindings) {
            if (binding.physicsMode == 0 || binding.boneIndex < 0 || binding.boneIndex >= model.bones.size()) {
                continue;
            }

            Transform transform = new Transform();
            transform.setIdentity();
            if (binding.rigidBody.getMotionState() != null) {
                binding.rigidBody.getMotionState().getWorldTransform(transform);
            } else {
                binding.rigidBody.getWorldTransform(transform);
            }

            float[] bodyWorld = fromTransform(transform);
            float[] targetBoneWorld = new float[16];
            multiply(bodyWorld, binding.bodyToBoneMatrix, targetBoneWorld);

            if (binding.physicsMode == 2 && binding.boneIndex < worldMatrices.length) {
                targetBoneWorld[12] = worldMatrices[binding.boneIndex][12];
                targetBoneWorld[13] = worldMatrices[binding.boneIndex][13];
                targetBoneWorld[14] = worldMatrices[binding.boneIndex][14];
            }

            physicsWorldByBone[binding.boneIndex] = targetBoneWorld;
        }

        for (BodyBinding binding : bodyBindings) {
            if (binding.physicsMode == 0 || binding.boneIndex < 0 || binding.boneIndex >= model.bones.size()) {
                continue;
            }

            float[] targetWorld = physicsWorldByBone[binding.boneIndex];
            if (targetWorld == null) {
                continue;
            }

            float[] targetLocal = new float[16];
            ModelData.Bone bone = model.bones.get(binding.boneIndex);
            int parentIndex = bone.parentIndex;

            if (parentIndex >= 0 && parentIndex < model.bones.size()) {
                float[] parentWorld = physicsWorldByBone[parentIndex] != null
                        ? physicsWorldByBone[parentIndex]
                        : worldMatrices[parentIndex];
                float[] invParentWorld = new float[16];
                invertMatrix(parentWorld, invParentWorld);
                multiply(invParentWorld, targetWorld, targetLocal);
            } else {
                System.arraycopy(targetWorld, 0, targetLocal, 0, 16);
            }

            multiply(inverseBindLocalMatrices[binding.boneIndex], targetLocal, localMatrices[binding.boneIndex]);
        }
    }

    private void computeBindMatrices(ModelData model) {
        int boneCount = model.bones.size();
        bindLocalMatrices = new float[boneCount][16];
        inverseBindLocalMatrices = new float[boneCount][16];
        bindWorldMatrices = new float[boneCount][16];

        for (int i = 0; i < boneCount; i++) {
            ModelData.Bone bone = model.bones.get(i);
            if (bone.parentIndex >= 0 && bone.parentIndex < boneCount) {
                ModelData.Bone parent = model.bones.get(bone.parentIndex);
                setTranslation(bindLocalMatrices[i],
                        bone.posX - parent.posX,
                        bone.posY - parent.posY,
                        bone.posZ - parent.posZ);
            } else {
                setTranslation(bindLocalMatrices[i], bone.posX, bone.posY, bone.posZ);
            }
            invertMatrix(bindLocalMatrices[i], inverseBindLocalMatrices[i]);
        }

        boolean[] done = new boolean[boneCount];
        boolean[] stack = new boolean[boneCount];
        for (int i = 0; i < boneCount; i++) {
            computeBindWorldRecursive(model, i, done, stack);
        }
    }

    private void computeBindWorldRecursive(ModelData model, int boneIndex, boolean[] done, boolean[] stack) {
        if (done[boneIndex]) {
            return;
        }
        if (stack[boneIndex]) {
            setIdentity(bindWorldMatrices[boneIndex]);
            done[boneIndex] = true;
            return;
        }

        stack[boneIndex] = true;
        ModelData.Bone bone = model.bones.get(boneIndex);
        if (bone.parentIndex >= 0 && bone.parentIndex < model.bones.size()) {
            computeBindWorldRecursive(model, bone.parentIndex, done, stack);
            multiply(bindWorldMatrices[bone.parentIndex], bindLocalMatrices[boneIndex], bindWorldMatrices[boneIndex]);
        } else {
            System.arraycopy(bindLocalMatrices[boneIndex], 0, bindWorldMatrices[boneIndex], 0, 16);
        }
        stack[boneIndex] = false;
        done[boneIndex] = true;
    }

    private static CollisionShape createShape(ModelData.RigidBody rigidBody) {
        switch (rigidBody.shapeType) {
            case 0:
                return new SphereShape(Math.max(0.001f, rigidBody.sizeX));
            case 1:
                return new BoxShape(new Vector3f(
                        Math.max(0.001f, rigidBody.sizeX),
                        Math.max(0.001f, rigidBody.sizeY),
                        Math.max(0.001f, rigidBody.sizeZ)));
            case 2:
                return new CapsuleShape(
                        Math.max(0.001f, rigidBody.sizeX),
                        Math.max(0.0f, rigidBody.sizeY));
            default:
                return new SphereShape(Math.max(0.001f, rigidBody.sizeX));
        }
    }

    private static void configureConstraintResponse(Generic6DofConstraint constraint, ModelData.Joint joint) {
        float linearSpring = Math.max(Math.max(Math.abs(joint.springPosX), Math.abs(joint.springPosY)), Math.abs(joint.springPosZ));
        TranslationalLimitMotor linearMotor = constraint.getTranslationalLimitMotor();
        linearMotor.limitSoftness = 0.7f + Math.min(linearSpring, 1.0f) * 0.25f;
        linearMotor.damping = Math.max(0.05f, clamp01(ModConfig.physicsDamping));
        linearMotor.restitution = Math.min(0.2f, linearSpring * 0.05f);

        float[] angularSprings = {joint.springRotX, joint.springRotY, joint.springRotZ};
        for (int axis = 0; axis < 3; axis++) {
            float spring = Math.abs(angularSprings[axis]);
            RotationalLimitMotor motor = constraint.getRotationalLimitMotor(axis);
            motor.damping = Math.max(0.05f, clamp01(ModConfig.physicsDamping));
            motor.limitSoftness = 0.7f + Math.min(spring, 1.0f) * 0.25f;
            motor.ERP = 0.1f + Math.min(spring, 1.0f) * 0.5f;
            motor.bounce = 0.0f;
        }
    }

    private float getDeltaTime(float fixedStep) {
        long now = System.nanoTime();
        if (lastSimNanos == 0L) {
            lastSimNanos = now;
            return fixedStep;
        }

        float delta = (now - lastSimNanos) / 1_000_000_000.0f;
        lastSimNanos = now;
        if (delta <= 0.0f || delta > 0.5f) {
            return fixedStep;
        }
        return delta;
    }

    private static short toBulletGroup(int groupIndex) {
        int clamped = Math.max(0, Math.min(15, groupIndex));
        return (short) (1 << clamped);
    }

    private static short toBulletMask(int noCollisionMask) {
        return (short) (0xFFFF & ~noCollisionMask);
    }

    private static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private static float[] composeTransform(float tx, float ty, float tz, float rx, float ry, float rz) {
        float[] out = new float[16];
        setRotationXYZ(out, rx, ry, rz);
        out[12] = tx;
        out[13] = ty;
        out[14] = tz;
        return out;
    }

    private static Transform toTransform(float[] matrix) {
        Transform transform = new Transform();
        transform.setIdentity();
        transform.basis.m00 = matrix[0];
        transform.basis.m01 = matrix[4];
        transform.basis.m02 = matrix[8];
        transform.basis.m10 = matrix[1];
        transform.basis.m11 = matrix[5];
        transform.basis.m12 = matrix[9];
        transform.basis.m20 = matrix[2];
        transform.basis.m21 = matrix[6];
        transform.basis.m22 = matrix[10];
        transform.origin.set(matrix[12], matrix[13], matrix[14]);
        return transform;
    }

    private static float[] fromTransform(Transform transform) {
        float[] out = new float[16];
        Matrix3f basis = transform.basis;
        out[0] = basis.m00;
        out[1] = basis.m10;
        out[2] = basis.m20;
        out[3] = 0.0f;
        out[4] = basis.m01;
        out[5] = basis.m11;
        out[6] = basis.m21;
        out[7] = 0.0f;
        out[8] = basis.m02;
        out[9] = basis.m12;
        out[10] = basis.m22;
        out[11] = 0.0f;
        out[12] = transform.origin.x;
        out[13] = transform.origin.y;
        out[14] = transform.origin.z;
        out[15] = 1.0f;
        return out;
    }

    /**
     * Builds a column-major rotation matrix from Euler angles.
     * We apply rotations in X -> Y -> Z order.
     */
    private static void setRotationXYZ(float[] out, float rx, float ry, float rz) {
        float sx = (float) Math.sin(rx);
        float cx = (float) Math.cos(rx);
        float sy = (float) Math.sin(ry);
        float cy = (float) Math.cos(ry);
        float sz = (float) Math.sin(rz);
        float cz = (float) Math.cos(rz);

        float m00 = cy * cz;
        float m01 = cz * sx * sy - cx * sz;
        float m02 = sx * sz + cx * cz * sy;

        float m10 = cy * sz;
        float m11 = cx * cz + sx * sy * sz;
        float m12 = cx * sy * sz - cz * sx;

        float m20 = -sy;
        float m21 = cy * sx;
        float m22 = cx * cy;

        out[0] = m00;
        out[1] = m10;
        out[2] = m20;
        out[3] = 0.0f;
        out[4] = m01;
        out[5] = m11;
        out[6] = m21;
        out[7] = 0.0f;
        out[8] = m02;
        out[9] = m12;
        out[10] = m22;
        out[11] = 0.0f;
        out[12] = 0.0f;
        out[13] = 0.0f;
        out[14] = 0.0f;
        out[15] = 1.0f;
    }

    private static void setIdentity(float[] matrix) {
        for (int i = 0; i < 16; i++) {
            matrix[i] = 0.0f;
        }
        matrix[0] = 1.0f;
        matrix[5] = 1.0f;
        matrix[10] = 1.0f;
        matrix[15] = 1.0f;
    }

    private static void setTranslation(float[] matrix, float x, float y, float z) {
        setIdentity(matrix);
        matrix[12] = x;
        matrix[13] = y;
        matrix[14] = z;
    }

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
}
