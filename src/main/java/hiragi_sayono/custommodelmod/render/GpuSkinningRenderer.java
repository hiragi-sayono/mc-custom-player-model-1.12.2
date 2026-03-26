package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBTextureFloat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * GPU skinning renderer for OpenGL 2.1 / GLSL 120.
 *
 * Supports:
 * - GPU palette skinning (uniform matrix array)
 * - GPU texture skinning (bone matrices stored in float texture)
 * - VBO with interleaved vertex format (64 bytes/vertex)
 * - Morph displacement via dynamic VBO attribute
 * - GPU-skinned outline rendering (backface extrusion)
 * - Full toon fragment shader (visual parity with ToonShaderManager)
 */
public final class GpuSkinningRenderer {

    // ===================================================================
    // State
    // ===================================================================

    private static boolean initialized = false;
    private static boolean shaderAvailable = false;
    private static boolean textureSkinningAvailable = false;
    private static int paletteBoneLimit = 0;

    // ===================================================================
    // Shader programs
    // ===================================================================

    private static int paletteProgram = 0;
    private static int textureProgram = 0;
    private static int outlinePaletteProgram = 0;
    private static int outlineTextureProgram = 0;

    // ===================================================================
    // Attribute / uniform locations (per program)
    // ===================================================================

    private static int attrBoneIdxPal = -1, attrBoneWtPal = -1, attrMorphPal = -1;
    private static int attrBoneIdxTex = -1, attrBoneWtTex = -1, attrMorphTex = -1;
    private static int attrBoneIdxOutPal = -1, attrBoneWtOutPal = -1, attrMorphOutPal = -1;
    private static int attrBoneIdxOutTex = -1, attrBoneWtOutTex = -1, attrMorphOutTex = -1;

    private static int uniformBonesPalette = -1;
    private static int uniformBoneTex = -1, uniformBoneTexelSize = -1;
    private static int uniformBonesOutPal = -1;
    private static int uniformBoneTexOut = -1, uniformBoneTexelSizeOut = -1;

    // ===================================================================
    // Bone texture
    // ===================================================================

    private static int boneTextureId = 0;

    // ===================================================================
    // Upload buffer (shared)
    // ===================================================================

    private static FloatBuffer uploadBuffer = BufferUtils.createFloatBuffer(16 * 1024);

    // ===================================================================
    // Active render state
    // ===================================================================

    private static int activeProgram = 0;
    private static int activeSkinningMode = ModConfig.SKINNING_CPU;
    private static boolean inOutlinePass = false;
    private static int activeAttrBoneIdx = -1;
    private static int activeAttrBoneWt = -1;
    private static int activeAttrMorph = -1;

    // ===================================================================
    // VBO cache
    // ===================================================================

    private static final Map<String, MeshGpuData[]> vboCache = new HashMap<>();
    private static String vboCachePath = "";

    private static class MeshGpuData {
        int vboId;
        int iboId;
        int morphVboId;
        int vertexCount;
        int indexCount;
        boolean hasSkinning;
        boolean valid;
    }

    // VBO interleaved layout: pos(3f) + uv(2f) + nrm(3f) + boneIdx(4f) + boneWt(4f) = 16 floats
    private static final int FLOATS_PER_VERTEX = 16;
    private static final int STRIDE = FLOATS_PER_VERTEX * 4; // 64 bytes
    private static final int POS_OFFSET = 0;
    private static final int UV_OFFSET = 12;
    private static final int NRM_OFFSET = 20;
    private static final int BONE_IDX_OFFSET = 32;
    private static final int BONE_WT_OFFSET = 48;

    private GpuSkinningRenderer() {
    }

    // ===================================================================
    // Public API: mode resolution
    // ===================================================================

    public static int resolveSkinningMode(int requestedMode, int boneCount) {
        init();
        if (boneCount <= 0 || !shaderAvailable) {
            return ModConfig.SKINNING_CPU;
        }
        if (requestedMode == ModConfig.SKINNING_CPU) {
            return ModConfig.SKINNING_CPU;
        }

        boolean paletteOk = boneCount <= paletteBoneLimit && paletteProgram != 0;
        boolean textureOk = textureSkinningAvailable && textureProgram != 0;

        if (requestedMode == ModConfig.SKINNING_GPU_PALETTE) {
            if (paletteOk) return ModConfig.SKINNING_GPU_PALETTE;
            if (textureOk) return ModConfig.SKINNING_GPU_TEXTURE;
            return ModConfig.SKINNING_CPU;
        }
        if (requestedMode == ModConfig.SKINNING_GPU_TEXTURE) {
            if (textureOk) return ModConfig.SKINNING_GPU_TEXTURE;
            if (paletteOk) return ModConfig.SKINNING_GPU_PALETTE;
            return ModConfig.SKINNING_CPU;
        }
        // AUTO
        if (paletteOk) return ModConfig.SKINNING_GPU_PALETTE;
        if (textureOk) return ModConfig.SKINNING_GPU_TEXTURE;
        return ModConfig.SKINNING_CPU;
    }

    // ===================================================================
    // Public API: main pass begin / end
    // ===================================================================

    public static boolean begin(int resolvedMode, int boneCount, float[][] skinningMatrices) {
        init();
        end();

        if (resolvedMode == ModConfig.SKINNING_CPU || !shaderAvailable
                || boneCount <= 0 || skinningMatrices == null) {
            return false;
        }

        if (resolvedMode == ModConfig.SKINNING_GPU_PALETTE) {
            if (paletteProgram == 0 || boneCount > paletteBoneLimit) return false;
            GL20.glUseProgram(paletteProgram);
            activeProgram = paletteProgram;
            activeSkinningMode = ModConfig.SKINNING_GPU_PALETTE;
            activeAttrBoneIdx = attrBoneIdxPal;
            activeAttrBoneWt = attrBoneWtPal;
            activeAttrMorph = attrMorphPal;
            uploadPaletteMatrices(uniformBonesPalette, skinningMatrices, boneCount);
            ToonShaderManager.applyToonUniforms(paletteProgram);
            return true;
        }

        if (resolvedMode == ModConfig.SKINNING_GPU_TEXTURE) {
            if (textureProgram == 0 || !textureSkinningAvailable) return false;
            GL20.glUseProgram(textureProgram);
            activeProgram = textureProgram;
            activeSkinningMode = ModConfig.SKINNING_GPU_TEXTURE;
            activeAttrBoneIdx = attrBoneIdxTex;
            activeAttrBoneWt = attrBoneWtTex;
            activeAttrMorph = attrMorphTex;
            uploadBoneTexture(uniformBoneTex, uniformBoneTexelSize, skinningMatrices, boneCount);
            ToonShaderManager.applyToonUniforms(textureProgram);
            return true;
        }
        return false;
    }

    public static void end() {
        if (activeProgram != 0) {
            // Disable any enabled vertex attrib arrays
            if (activeAttrBoneIdx >= 0) GL20.glDisableVertexAttribArray(activeAttrBoneIdx);
            if (activeAttrBoneWt >= 0) GL20.glDisableVertexAttribArray(activeAttrBoneWt);
            if (activeAttrMorph >= 0) GL20.glDisableVertexAttribArray(activeAttrMorph);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
            GL20.glUseProgram(0);
        }
        activeProgram = 0;
        activeSkinningMode = ModConfig.SKINNING_CPU;
        inOutlinePass = false;
        activeAttrBoneIdx = -1;
        activeAttrBoneWt = -1;
        activeAttrMorph = -1;
    }

    // ===================================================================
    // Public API: outline pass begin / end
    // ===================================================================

    public static boolean beginOutline(int resolvedMode, int boneCount, float[][] skinningMatrices) {
        init();
        end();

        if (resolvedMode == ModConfig.SKINNING_CPU || !shaderAvailable
                || boneCount <= 0 || skinningMatrices == null) {
            return false;
        }

        int program = 0;
        if (resolvedMode == ModConfig.SKINNING_GPU_PALETTE) {
            if (outlinePaletteProgram == 0 || boneCount > paletteBoneLimit) return false;
            program = outlinePaletteProgram;
            activeAttrBoneIdx = attrBoneIdxOutPal;
            activeAttrBoneWt = attrBoneWtOutPal;
            activeAttrMorph = attrMorphOutPal;
            GL20.glUseProgram(program);
            uploadPaletteMatrices(uniformBonesOutPal, skinningMatrices, boneCount);
        } else if (resolvedMode == ModConfig.SKINNING_GPU_TEXTURE) {
            if (outlineTextureProgram == 0 || !textureSkinningAvailable) return false;
            program = outlineTextureProgram;
            activeAttrBoneIdx = attrBoneIdxOutTex;
            activeAttrBoneWt = attrBoneWtOutTex;
            activeAttrMorph = attrMorphOutTex;
            GL20.glUseProgram(program);
            uploadBoneTexture(uniformBoneTexOut, uniformBoneTexelSizeOut, skinningMatrices, boneCount);
        } else {
            return false;
        }

        activeProgram = program;
        activeSkinningMode = resolvedMode;
        inOutlinePass = true;

        ToonShaderManager.applyOutlineUniforms(program);

        // Outline GL state: cull front faces, depth bias
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_FRONT);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(1.0f, 1.0f);

        return true;
    }

    public static void endOutline() {
        if (inOutlinePass) {
            GL11.glCullFace(GL11.GL_BACK);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        }
        end();
    }

    // ===================================================================
    // Public API: VBO management
    // ===================================================================

    /**
     * モデルのVBOを構築してキャッシュする (初回のみ)
     */
    public static boolean ensureVboBuilt(ModelData model) {
        if (model == null || !model.isValid) return false;
        String path = model.sourcePath != null ? model.sourcePath : "";
        if (vboCache.containsKey(path) && path.equals(vboCachePath)) return true;

        releaseVbo();
        vboCachePath = path;

        MeshGpuData[] meshData = new MeshGpuData[model.meshes.size()];
        for (int i = 0; i < model.meshes.size(); i++) {
            meshData[i] = buildMeshVbo(model.meshes.get(i));
        }
        vboCache.put(path, meshData);
        return true;
    }

    // ===================================================================
    // Public API: draw mesh (VBO with fallback to immediate mode)
    // ===================================================================

    public static void drawMesh(ModelData.Mesh mesh, int meshIndex, int globalVertexOffset,
                                float[] morphDisplacements, ModelData model) {
        if (mesh == null || activeProgram == 0) return;

        String path = model != null && model.sourcePath != null ? model.sourcePath : "";
        MeshGpuData[] cached = vboCache.get(path);
        MeshGpuData gpuData = (cached != null && meshIndex < cached.length) ? cached[meshIndex] : null;

        if (gpuData != null && gpuData.valid) {
            drawMeshVbo(gpuData, mesh, globalVertexOffset, morphDisplacements);
        } else {
            drawMeshImmediate(mesh, globalVertexOffset, morphDisplacements);
        }
    }

    // ===================================================================
    // Per-mesh SDEF check
    // ===================================================================

    public static boolean meshRequiresCpuSkinning(ModelData.Mesh mesh) {
        if (mesh == null || !ModConfig.sdefEnabled || !mesh.hasSdef || mesh.weightTypes == null) {
            return false;
        }
        for (byte wt : mesh.weightTypes) {
            if (wt == 3) return true;
        }
        return false;
    }

    // ===================================================================
    // VBO drawing
    // ===================================================================

    private static void drawMeshVbo(MeshGpuData data, ModelData.Mesh mesh,
                                    int globalVertexOffset, float[] morphDisp) {
        // Bind main VBO and set up vertex attrib pointers
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, data.vboId);

        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, POS_OFFSET);

        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, UV_OFFSET);

        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glNormalPointer(GL11.GL_FLOAT, STRIDE, NRM_OFFSET);

        if (activeAttrBoneIdx >= 0) {
            GL20.glEnableVertexAttribArray(activeAttrBoneIdx);
            GL20.glVertexAttribPointer(activeAttrBoneIdx, 4, GL11.GL_FLOAT, false, STRIDE, BONE_IDX_OFFSET);
        }
        if (activeAttrBoneWt >= 0) {
            GL20.glEnableVertexAttribArray(activeAttrBoneWt);
            GL20.glVertexAttribPointer(activeAttrBoneWt, 4, GL11.GL_FLOAT, false, STRIDE, BONE_WT_OFFSET);
        }

        // Morph displacement VBO
        if (activeAttrMorph >= 0) {
            if (morphDisp != null && mesh.vertexCount > 0) {
                updateMorphVbo(data, mesh.vertexCount, globalVertexOffset, morphDisp);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, data.morphVboId);
                GL20.glEnableVertexAttribArray(activeAttrMorph);
                GL20.glVertexAttribPointer(activeAttrMorph, 3, GL11.GL_FLOAT, false, 0, 0);
            } else {
                GL20.glDisableVertexAttribArray(activeAttrMorph);
                GL20.glVertexAttrib3f(activeAttrMorph, 0f, 0f, 0f);
            }
        }

        // Draw
        if (data.iboId != 0) {
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, data.iboId);
            GL11.glDrawElements(GL11.GL_TRIANGLES, data.indexCount, GL11.GL_UNSIGNED_INT, 0);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        } else {
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, data.vertexCount);
        }

        // Cleanup per-mesh state
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
        if (activeAttrBoneIdx >= 0) GL20.glDisableVertexAttribArray(activeAttrBoneIdx);
        if (activeAttrBoneWt >= 0) GL20.glDisableVertexAttribArray(activeAttrBoneWt);
        if (activeAttrMorph >= 0) GL20.glDisableVertexAttribArray(activeAttrMorph);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    // ===================================================================
    // Immediate mode fallback (for meshes without VBO)
    // ===================================================================

    private static void drawMeshImmediate(ModelData.Mesh mesh, int globalVertexOffset, float[] morphDisp) {
        boolean hasUv = mesh.texCoords != null && mesh.texCoords.length >= mesh.vertexCount * 2;
        boolean hasNrm = mesh.normals != null && mesh.normals.length >= mesh.vertexCount * 3;
        boolean hasSkin = mesh.hasSkinning()
                && mesh.boneIndices.length >= mesh.vertexCount * 4
                && mesh.boneWeights.length >= mesh.vertexCount * 4;

        GL11.glBegin(GL11.GL_TRIANGLES);
        if (mesh.indices != null && mesh.indices.length > 0) {
            int maxIndex = mesh.vertexCount - 1;
            for (int i = 0; i < mesh.indices.length; i++) {
                int vi = mesh.indices[i];
                if (vi < 0 || vi > maxIndex) continue;
                emitVertex(mesh, vi, globalVertexOffset, morphDisp, hasUv, hasNrm, hasSkin);
            }
        } else {
            for (int vi = 0; vi < mesh.vertexCount; vi++) {
                emitVertex(mesh, vi, globalVertexOffset, morphDisp, hasUv, hasNrm, hasSkin);
            }
        }
        GL11.glEnd();
    }

    private static void emitVertex(ModelData.Mesh mesh, int vi, int globalVertexOffset,
                                   float[] morphDisp, boolean hasUv, boolean hasNrm, boolean hasSkin) {
        int posIdx = vi * 3;
        float px = mesh.positions[posIdx];
        float py = mesh.positions[posIdx + 1];
        float pz = mesh.positions[posIdx + 2];

        if (morphDisp != null) {
            int gpi = (globalVertexOffset + vi) * 3;
            if (gpi + 2 < morphDisp.length) {
                px += morphDisp[gpi];
                py += morphDisp[gpi + 1];
                pz += morphDisp[gpi + 2];
            }
        }

        if (hasSkin && activeAttrBoneIdx >= 0 && activeAttrBoneWt >= 0) {
            int bi = vi * 4;
            GL20.glVertexAttrib4f(activeAttrBoneIdx,
                    mesh.boneIndices[bi], mesh.boneIndices[bi + 1],
                    mesh.boneIndices[bi + 2], mesh.boneIndices[bi + 3]);
            GL20.glVertexAttrib4f(activeAttrBoneWt,
                    mesh.boneWeights[bi], mesh.boneWeights[bi + 1],
                    mesh.boneWeights[bi + 2], mesh.boneWeights[bi + 3]);
        } else {
            if (activeAttrBoneIdx >= 0) GL20.glVertexAttrib4f(activeAttrBoneIdx, 0f, 0f, 0f, 0f);
            if (activeAttrBoneWt >= 0) GL20.glVertexAttrib4f(activeAttrBoneWt, 0f, 0f, 0f, 0f);
        }

        if (activeAttrMorph >= 0) {
            GL20.glVertexAttrib3f(activeAttrMorph, 0f, 0f, 0f);
        }

        if (hasNrm) {
            GL11.glNormal3f(mesh.normals[posIdx], mesh.normals[posIdx + 1], mesh.normals[posIdx + 2]);
        } else {
            GL11.glNormal3f(0f, 1f, 0f);
        }
        if (hasUv) {
            GL11.glTexCoord2f(mesh.texCoords[vi * 2], mesh.texCoords[vi * 2 + 1]);
        }
        GL11.glVertex3f(px, py, pz);
    }

    // ===================================================================
    // VBO construction
    // ===================================================================

    private static MeshGpuData buildMeshVbo(ModelData.Mesh mesh) {
        MeshGpuData data = new MeshGpuData();
        if (mesh == null || mesh.positions == null || mesh.positions.length == 0) {
            return data;
        }

        int vc = mesh.vertexCount;
        boolean hasUv = mesh.texCoords != null && mesh.texCoords.length >= vc * 2;
        boolean hasNrm = mesh.normals != null && mesh.normals.length >= vc * 3;
        boolean hasSkin = mesh.hasSkinning()
                && mesh.boneIndices.length >= vc * 4
                && mesh.boneWeights.length >= vc * 4;
        data.hasSkinning = hasSkin;
        data.vertexCount = vc;

        // Build interleaved vertex buffer
        FloatBuffer vbuf = BufferUtils.createFloatBuffer(vc * FLOATS_PER_VERTEX);
        for (int i = 0; i < vc; i++) {
            int pi = i * 3;
            // position
            vbuf.put(mesh.positions[pi]);
            vbuf.put(mesh.positions[pi + 1]);
            vbuf.put(mesh.positions[pi + 2]);
            // uv
            if (hasUv) {
                vbuf.put(mesh.texCoords[i * 2]);
                vbuf.put(mesh.texCoords[i * 2 + 1]);
            } else {
                vbuf.put(0f).put(0f);
            }
            // normal
            if (hasNrm) {
                vbuf.put(mesh.normals[pi]);
                vbuf.put(mesh.normals[pi + 1]);
                vbuf.put(mesh.normals[pi + 2]);
            } else {
                vbuf.put(0f).put(1f).put(0f);
            }
            // bone indices (as float for glVertexAttribPointer)
            if (hasSkin) {
                int bi = i * 4;
                vbuf.put((float) mesh.boneIndices[bi]);
                vbuf.put((float) mesh.boneIndices[bi + 1]);
                vbuf.put((float) mesh.boneIndices[bi + 2]);
                vbuf.put((float) mesh.boneIndices[bi + 3]);
            } else {
                vbuf.put(0f).put(0f).put(0f).put(0f);
            }
            // bone weights
            if (hasSkin) {
                int bi = i * 4;
                vbuf.put(mesh.boneWeights[bi]);
                vbuf.put(mesh.boneWeights[bi + 1]);
                vbuf.put(mesh.boneWeights[bi + 2]);
                vbuf.put(mesh.boneWeights[bi + 3]);
            } else {
                vbuf.put(0f).put(0f).put(0f).put(0f);
            }
        }
        vbuf.flip();

        data.vboId = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, data.vboId);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vbuf, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        // Index buffer
        if (mesh.indices != null && mesh.indices.length > 0) {
            data.indexCount = mesh.indices.length;
            IntBuffer ibuf = BufferUtils.createIntBuffer(data.indexCount);
            ibuf.put(mesh.indices);
            ibuf.flip();
            data.iboId = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, data.iboId);
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, ibuf, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        }

        data.valid = true;
        return data;
    }

    private static void updateMorphVbo(MeshGpuData data, int vertexCount,
                                       int globalVertexOffset, float[] morphDisp) {
        int floats = vertexCount * 3;
        ensureUploadBuffer(floats);
        uploadBuffer.clear();
        int base = globalVertexOffset * 3;
        if (base + floats <= morphDisp.length) {
            uploadBuffer.put(morphDisp, base, floats);
        } else {
            for (int i = 0; i < floats; i++) uploadBuffer.put(0f);
        }
        uploadBuffer.flip();

        if (data.morphVboId == 0) {
            data.morphVboId = GL15.glGenBuffers();
        }
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, data.morphVboId);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, uploadBuffer, GL15.GL_STREAM_DRAW);
    }

    private static void releaseVbo() {
        for (MeshGpuData[] arr : vboCache.values()) {
            for (MeshGpuData d : arr) {
                if (d.vboId != 0) GL15.glDeleteBuffers(d.vboId);
                if (d.iboId != 0) GL15.glDeleteBuffers(d.iboId);
                if (d.morphVboId != 0) GL15.glDeleteBuffers(d.morphVboId);
            }
        }
        vboCache.clear();
        vboCachePath = "";
    }

    // ===================================================================
    // Bone matrix upload
    // ===================================================================

    private static void uploadPaletteMatrices(int uniformLoc, float[][] matrices, int boneCount) {
        int floats = boneCount * 16;
        ensureUploadBuffer(floats);
        uploadBuffer.clear();
        for (int i = 0; i < boneCount; i++) {
            float[] m = matrices[i];
            if (m == null || m.length < 16) {
                putIdentity();
            } else {
                uploadBuffer.put(m, 0, 16);
            }
        }
        uploadBuffer.flip();
        GL20.glUniformMatrix4(uniformLoc, false, uploadBuffer);
    }

    private static void uploadBoneTexture(int texUniform, int texelSizeUniform,
                                          float[][] matrices, int boneCount) {
        if (boneTextureId == 0) {
            boneTextureId = GL11.glGenTextures();
        }

        int floats = boneCount * 16;
        ensureUploadBuffer(floats);
        uploadBuffer.clear();
        for (int i = 0; i < boneCount; i++) {
            float[] m = matrices[i];
            if (m == null || m.length < 16) {
                putIdentity();
            } else {
                uploadBuffer.put(m, 0, 16);
            }
        }
        uploadBuffer.flip();

        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, boneTextureId);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, ARBTextureFloat.GL_RGBA32F_ARB,
                4, boneCount, 0, GL11.GL_RGBA, GL11.GL_FLOAT, uploadBuffer);

        GL20.glUniform1i(texUniform, 1);
        GL20.glUniform2f(texelSizeUniform, 1.0f / 4.0f, 1.0f / (float) boneCount);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }

    private static void putIdentity() {
        uploadBuffer.put(1f).put(0f).put(0f).put(0f);
        uploadBuffer.put(0f).put(1f).put(0f).put(0f);
        uploadBuffer.put(0f).put(0f).put(1f).put(0f);
        uploadBuffer.put(0f).put(0f).put(0f).put(1f);
    }

    private static void ensureUploadBuffer(int requiredFloats) {
        if (uploadBuffer.capacity() >= requiredFloats) return;
        uploadBuffer = BufferUtils.createFloatBuffer(requiredFloats);
    }

    // ===================================================================
    // Initialization
    // ===================================================================

    private static void init() {
        if (initialized) return;
        initialized = true;

        if (GLContext.getCapabilities() == null || !GLContext.getCapabilities().OpenGL20) {
            shaderAvailable = false;
            return;
        }

        int uniformComponents = GL11.glGetInteger(GL20.GL_MAX_VERTEX_UNIFORM_COMPONENTS);
        int usableComponents = Math.max(0, uniformComponents - 128);
        paletteBoneLimit = Math.max(16, Math.min(256, usableComponents / 16));

        textureSkinningAvailable = GL11.glGetInteger(GL20.GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS) > 0
                && GLContext.getCapabilities().GL_ARB_texture_float;

        // --- Main shaders ---
        String palVs = buildMainPaletteVs(paletteBoneLimit);
        paletteProgram = createProgram(palVs, TOON_FRAGMENT_SHADER, "GpuSkin Palette");
        if (paletteProgram != 0) {
            attrBoneIdxPal = GL20.glGetAttribLocation(paletteProgram, "aBoneIndex");
            attrBoneWtPal = GL20.glGetAttribLocation(paletteProgram, "aBoneWeight");
            attrMorphPal = GL20.glGetAttribLocation(paletteProgram, "aMorphDisp");
            uniformBonesPalette = GL20.glGetUniformLocation(paletteProgram, "uBones");
        }

        if (textureSkinningAvailable) {
            textureProgram = createProgram(MAIN_TEXTURE_VS, TOON_FRAGMENT_SHADER, "GpuSkin Texture");
            if (textureProgram != 0) {
                attrBoneIdxTex = GL20.glGetAttribLocation(textureProgram, "aBoneIndex");
                attrBoneWtTex = GL20.glGetAttribLocation(textureProgram, "aBoneWeight");
                attrMorphTex = GL20.glGetAttribLocation(textureProgram, "aMorphDisp");
                uniformBoneTex = GL20.glGetUniformLocation(textureProgram, "uBoneTex");
                uniformBoneTexelSize = GL20.glGetUniformLocation(textureProgram, "uBoneTexelSize");
            }
        }

        // --- Outline shaders ---
        String outPalVs = buildOutlinePaletteVs(paletteBoneLimit);
        outlinePaletteProgram = createProgram(outPalVs, OUTLINE_FRAGMENT_SHADER, "GpuSkin Outline Palette");
        if (outlinePaletteProgram != 0) {
            attrBoneIdxOutPal = GL20.glGetAttribLocation(outlinePaletteProgram, "aBoneIndex");
            attrBoneWtOutPal = GL20.glGetAttribLocation(outlinePaletteProgram, "aBoneWeight");
            attrMorphOutPal = GL20.glGetAttribLocation(outlinePaletteProgram, "aMorphDisp");
            uniformBonesOutPal = GL20.glGetUniformLocation(outlinePaletteProgram, "uBones");
        }

        if (textureSkinningAvailable) {
            outlineTextureProgram = createProgram(OUTLINE_TEXTURE_VS, OUTLINE_FRAGMENT_SHADER, "GpuSkin Outline Texture");
            if (outlineTextureProgram != 0) {
                attrBoneIdxOutTex = GL20.glGetAttribLocation(outlineTextureProgram, "aBoneIndex");
                attrBoneWtOutTex = GL20.glGetAttribLocation(outlineTextureProgram, "aBoneWeight");
                attrMorphOutTex = GL20.glGetAttribLocation(outlineTextureProgram, "aMorphDisp");
                uniformBoneTexOut = GL20.glGetUniformLocation(outlineTextureProgram, "uBoneTex");
                uniformBoneTexelSizeOut = GL20.glGetUniformLocation(outlineTextureProgram, "uBoneTexelSize");
            }
        }

        shaderAvailable = paletteProgram != 0 || textureProgram != 0;
        if (shaderAvailable) {
            CustomModelMod.LOGGER.info("GPU skinning initialized. paletteLimit={}, texture={}, outlinePal={}, outlineTex={}",
                    paletteBoneLimit, textureProgram != 0, outlinePaletteProgram != 0, outlineTextureProgram != 0);
        } else {
            CustomModelMod.LOGGER.warn("GPU skinning unavailable. Falling back to CPU.");
        }
    }

    // ===================================================================
    // Shader compilation helpers
    // ===================================================================

    private static int createProgram(String vertexSource, String fragmentSource, String label) {
        int vs = compileShader(GL20.GL_VERTEX_SHADER, vertexSource, label + " VS");
        int fs = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource, label + " FS");
        if (vs == 0 || fs == 0) {
            if (vs != 0) GL20.glDeleteShader(vs);
            if (fs != 0) GL20.glDeleteShader(fs);
            return 0;
        }

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glLinkProgram(program);

        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program, 2048);
            CustomModelMod.LOGGER.error("{} link failed: {}", label, log);
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            GL20.glDeleteProgram(program);
            return 0;
        }

        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return program;
    }

    private static int compileShader(int type, String source, String label) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 2048);
            CustomModelMod.LOGGER.error("{} compile failed: {}", label, log);
            GL20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    // ===================================================================
    // Cleanup
    // ===================================================================

    public static void cleanup() {
        end();
        releaseVbo();

        if (paletteProgram != 0) { GL20.glDeleteProgram(paletteProgram); paletteProgram = 0; }
        if (textureProgram != 0) { GL20.glDeleteProgram(textureProgram); textureProgram = 0; }
        if (outlinePaletteProgram != 0) { GL20.glDeleteProgram(outlinePaletteProgram); outlinePaletteProgram = 0; }
        if (outlineTextureProgram != 0) { GL20.glDeleteProgram(outlineTextureProgram); outlineTextureProgram = 0; }
        if (boneTextureId != 0) { GL11.glDeleteTextures(boneTextureId); boneTextureId = 0; }

        initialized = false;
        shaderAvailable = false;
        textureSkinningAvailable = false;
        activeProgram = 0;
        activeSkinningMode = ModConfig.SKINNING_CPU;
    }

    // ===================================================================
    // Vertex Shaders: Main pass (palette / texture)
    // ===================================================================

    // Skinning loop + morph displacement, outputs vNormal/vTexCoord/vViewPos for toon fragment
    private static final String SKINNING_BODY =
            "    vec4 srcPos = gl_Vertex;\n" +
            "    srcPos.xyz += aMorphDisp;\n" +
            "    vec3 srcNrm = gl_Normal;\n" +
            "    vec4 pos = vec4(0.0);\n" +
            "    vec3 nrm = vec3(0.0);\n" +
            "    float totalW = 0.0;\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        float w = aBoneWeight[i];\n" +
            "        if (w <= 0.0) continue;\n" +
            "        BONE_FETCH\n" +
            "        pos += (m * srcPos) * w;\n" +
            "        nrm += (mat3(m) * srcNrm) * w;\n" +
            "        totalW += w;\n" +
            "    }\n" +
            "    if (totalW <= 0.0001) {\n" +
            "        pos = srcPos;\n" +
            "        nrm = srcNrm;\n" +
            "    }\n";

    private static final String MAIN_OUTPUT =
            "    gl_Position = gl_ModelViewProjectionMatrix * pos;\n" +
            "    vViewPos = (gl_ModelViewMatrix * pos).xyz;\n" +
            "    vNormal = normalize(gl_NormalMatrix * nrm);\n" +
            "    vTexCoord = gl_MultiTexCoord0.xy;\n" +
            "}\n";

    private static String buildMainPaletteVs(int maxBones) {
        return "#version 120\n" +
                "attribute vec4 aBoneIndex;\n" +
                "attribute vec4 aBoneWeight;\n" +
                "attribute vec3 aMorphDisp;\n" +
                "uniform mat4 uBones[" + maxBones + "];\n" +
                "varying vec2 vTexCoord;\n" +
                "varying vec3 vNormal;\n" +
                "varying vec3 vViewPos;\n" +
                "void main() {\n" +
                SKINNING_BODY.replace("BONE_FETCH", "int bi = int(aBoneIndex[i] + 0.5); mat4 m = uBones[bi];") +
                MAIN_OUTPUT;
    }

    private static final String MAIN_TEXTURE_VS =
            "#version 120\n" +
            "attribute vec4 aBoneIndex;\n" +
            "attribute vec4 aBoneWeight;\n" +
            "attribute vec3 aMorphDisp;\n" +
            "uniform sampler2D uBoneTex;\n" +
            "uniform vec2 uBoneTexelSize;\n" +
            "varying vec2 vTexCoord;\n" +
            "varying vec3 vNormal;\n" +
            "varying vec3 vViewPos;\n" +
            "mat4 fetchBone(float idx) {\n" +
            "    float v = (idx + 0.5) * uBoneTexelSize.y;\n" +
            "    vec4 c0 = texture2D(uBoneTex, vec2(0.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c1 = texture2D(uBoneTex, vec2(1.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c2 = texture2D(uBoneTex, vec2(2.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c3 = texture2D(uBoneTex, vec2(3.5 * uBoneTexelSize.x, v));\n" +
            "    return mat4(c0, c1, c2, c3);\n" +
            "}\n" +
            "void main() {\n" +
            SKINNING_BODY.replace("BONE_FETCH", "mat4 m = fetchBone(aBoneIndex[i]);") +
            MAIN_OUTPUT;

    // ===================================================================
    // Vertex Shaders: Outline pass (palette / texture)
    // ===================================================================

    private static final String OUTLINE_OUTPUT =
            "    vec3 viewNrm = normalize(gl_NormalMatrix * nrm);\n" +
            "    vec4 viewPos = gl_ModelViewMatrix * pos;\n" +
            "    vDist = length(viewPos.xyz);\n" +
            "    float ow = outlineWidth;\n" +
            "    if (distanceFade) ow *= clamp(vDist * 0.1, 0.3, 2.0);\n" +
            "    viewPos.xyz += viewNrm * ow;\n" +
            "    gl_Position = gl_ProjectionMatrix * viewPos;\n" +
            "    vTexCoord = gl_MultiTexCoord0.xy;\n" +
            "}\n";

    private static String buildOutlinePaletteVs(int maxBones) {
        return "#version 120\n" +
                "attribute vec4 aBoneIndex;\n" +
                "attribute vec4 aBoneWeight;\n" +
                "attribute vec3 aMorphDisp;\n" +
                "uniform mat4 uBones[" + maxBones + "];\n" +
                "uniform float outlineWidth;\n" +
                "uniform bool distanceFade;\n" +
                "varying vec2 vTexCoord;\n" +
                "varying float vDist;\n" +
                "void main() {\n" +
                SKINNING_BODY.replace("BONE_FETCH", "int bi = int(aBoneIndex[i] + 0.5); mat4 m = uBones[bi];") +
                OUTLINE_OUTPUT;
    }

    private static final String OUTLINE_TEXTURE_VS =
            "#version 120\n" +
            "attribute vec4 aBoneIndex;\n" +
            "attribute vec4 aBoneWeight;\n" +
            "attribute vec3 aMorphDisp;\n" +
            "uniform sampler2D uBoneTex;\n" +
            "uniform vec2 uBoneTexelSize;\n" +
            "uniform float outlineWidth;\n" +
            "uniform bool distanceFade;\n" +
            "varying vec2 vTexCoord;\n" +
            "varying float vDist;\n" +
            "mat4 fetchBone(float idx) {\n" +
            "    float v = (idx + 0.5) * uBoneTexelSize.y;\n" +
            "    vec4 c0 = texture2D(uBoneTex, vec2(0.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c1 = texture2D(uBoneTex, vec2(1.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c2 = texture2D(uBoneTex, vec2(2.5 * uBoneTexelSize.x, v));\n" +
            "    vec4 c3 = texture2D(uBoneTex, vec2(3.5 * uBoneTexelSize.x, v));\n" +
            "    return mat4(c0, c1, c2, c3);\n" +
            "}\n" +
            "void main() {\n" +
            SKINNING_BODY.replace("BONE_FETCH", "mat4 m = fetchBone(aBoneIndex[i]);") +
            OUTLINE_OUTPUT;

    // ===================================================================
    // Fragment Shader: Full toon (matches ToonShaderManager.TOON_FRAG)
    // ===================================================================

    private static final String TOON_FRAGMENT_SHADER =
        "#version 120\n" +
        "varying vec3 vNormal;\n" +
        "varying vec2 vTexCoord;\n" +
        "varying vec3 vViewPos;\n" +
        "uniform sampler2D textureSampler;\n" +
        "uniform int   toonLevels;\n" +
        "uniform float shadowBrightness;\n" +
        "uniform float rimPower;\n" +
        "uniform vec3  rimColor;\n" +
        "uniform bool  specularEnabled;\n" +
        "uniform float specularPower;\n" +
        "uniform float specularStrength;\n" +
        "uniform float metallic;\n" +
        "uniform float roughness;\n" +
        "uniform float reflectivity;\n" +
        "uniform float glossiness;\n" +
        "uniform float ambient;\n" +
        "uniform float emission;\n" +
        "uniform float fresnelPower;\n" +
        "uniform float saturation;\n" +
        "uniform vec3  blockLightDir;\n" +
        "uniform vec3  blockLightColor;\n" +
        "uniform float blockLightIntensity;\n" +
        "\n" +
        "float toonShade(vec3 N, vec3 L, float levels, float rough) {\n" +
        "    float NdotL = dot(N, L);\n" +
        "    float brightness = NdotL * 0.5 + 0.5;\n" +
        "    float smth = mix(1.0, levels, 1.0 - rough);\n" +
        "    return floor(brightness * smth) / smth;\n" +
        "}\n" +
        "\n" +
        "float calcSpec(vec3 N, vec3 L, vec3 V, float power, float gloss) {\n" +
        "    vec3 halfDir = normalize(L + V);\n" +
        "    float specAngle = max(dot(N, halfDir), 0.0);\n" +
        "    float glossExp = power * (1.0 + gloss * 3.0);\n" +
        "    return pow(specAngle, glossExp);\n" +
        "}\n" +
        "\n" +
        "void main() {\n" +
        "    vec4 texColor = texture2D(textureSampler, vTexCoord);\n" +
        "    vec3 N = normalize(vNormal);\n" +
        "    vec3 viewDir = normalize(-vViewPos);\n" +
        "    float levels = float(toonLevels);\n" +
        "\n" +
        "    vec3 L0 = normalize(gl_LightSource[0].position.xyz);\n" +
        "    float toon0 = toonShade(N, L0, levels, roughness);\n" +
        "    toon0 = max(toon0, shadowBrightness);\n" +
        "\n" +
        "    vec3 L1 = normalize(gl_LightSource[1].position.xyz);\n" +
        "    float toon1 = toonShade(N, L1, levels, roughness) * 0.4;\n" +
        "\n" +
        "    float blockToon = 0.0;\n" +
        "    vec3 blockContrib = vec3(0.0);\n" +
        "    if (blockLightIntensity > 0.01) {\n" +
        "        blockToon = toonShade(N, blockLightDir, levels, roughness);\n" +
        "        blockContrib = blockLightColor * blockToon * blockLightIntensity;\n" +
        "    }\n" +
        "\n" +
        "    float toonBright = max(toon0, toon1);\n" +
        "\n" +
        "    float rim = 1.0 - max(dot(viewDir, N), 0.0);\n" +
        "    rim = smoothstep(0.6, 1.0, rim) * rimPower;\n" +
        "\n" +
        "    float spec = 0.0;\n" +
        "    if (specularEnabled) {\n" +
        "        float s0 = calcSpec(N, L0, viewDir, specularPower, glossiness);\n" +
        "        float s1 = calcSpec(N, L1, viewDir, specularPower, glossiness) * 0.3;\n" +
        "        float sBlock = 0.0;\n" +
        "        if (blockLightIntensity > 0.01) {\n" +
        "            sBlock = calcSpec(N, blockLightDir, viewDir, specularPower, glossiness) * blockLightIntensity;\n" +
        "        }\n" +
        "        float totalSpec = max(s0, max(s1, sBlock));\n" +
        "        float toonSpec = mix(totalSpec, step(0.5, totalSpec), 1.0 - roughness);\n" +
        "        spec = toonSpec * specularStrength;\n" +
        "    }\n" +
        "\n" +
        "    float fresnel = pow(1.0 - max(dot(viewDir, N), 0.0), fresnelPower);\n" +
        "    float refl = fresnel * reflectivity;\n" +
        "\n" +
        "    vec3 baseColor = texColor.rgb;\n" +
        "    vec3 metallicColor = mix(baseColor, baseColor * 0.5 + vec3(0.5), metallic);\n" +
        "\n" +
        "    vec3 finalColor = metallicColor * (toonBright + ambient);\n" +
        "    finalColor += metallicColor * blockContrib;\n" +
        "    finalColor += rimColor * rim;\n" +
        "    finalColor += vec3(1.0) * spec;\n" +
        "    finalColor += vec3(refl);\n" +
        "    finalColor += baseColor * emission;\n" +
        "\n" +
        "    float gray = dot(finalColor, vec3(0.299, 0.587, 0.114));\n" +
        "    finalColor = mix(vec3(gray), finalColor, saturation);\n" +
        "    gl_FragColor = vec4(finalColor, texColor.a);\n" +
        "}\n";

    // ===================================================================
    // Fragment Shader: Outline (matches ToonShaderManager.OUTLINE_FRAG)
    // ===================================================================

    private static final String OUTLINE_FRAGMENT_SHADER =
        "#version 120\n" +
        "uniform vec3 outlineColor;\n" +
        "uniform bool useTexture;\n" +
        "uniform float texBrightness;\n" +
        "uniform float alphaThreshold;\n" +
        "uniform sampler2D textureSampler;\n" +
        "varying vec2 vTexCoord;\n" +
        "varying float vDist;\n" +
        "void main() {\n" +
        "    vec4 texColor = texture2D(textureSampler, vTexCoord);\n" +
        "    if (texColor.a < alphaThreshold) discard;\n" +
        "    vec3 col = outlineColor;\n" +
        "    if (useTexture) col = texColor.rgb * texBrightness;\n" +
        "    gl_FragColor = vec4(col, 1.0);\n" +
        "}\n";
}
