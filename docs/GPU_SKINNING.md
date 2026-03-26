# GPU Skinning Architecture & Implementation Guide

## Overview

GPU skinning は Minecraft 1.12.2 Forge MOD でのプレイヤーカスタムモデル（PMX/VRM/glTF/OBJ）のボーン変形を GPU（GLSL 120）で実装する高性能なレンダリングパスです。

**特性**:
- CPU-to-GPU 転送削減 → FPS 向上
- 複数ボーン重み（BDEF1/2/4）対応
- モルフターゲット（blend shapes）動的対応
- SDEF フォールバック対応（CPU スキニング）
- OpenGL 2.1 / GLSL 120 互換性

---

## Architecture Overview

```
┌─ CustomPlayerRenderer ──────────────────────────────┐
│                                                      │
│  1. Model load & animation update                   │
│  2. Bone matrix compute (CPU: BoneAnimator)         │
│  3. Morph displacement update                       │
│                                                      │
│  4. Per-mesh GPU/CPU decision                       │
│     └─ GpuSkinningRenderer.meshRequiresCpuSkinning()│
│                                                      │
│  5a. GPU Path (non-SDEF meshes)                     │
│  ├─ VBO bind (interleaved vertex data)             │
│  ├─ Bone matrices upload (uniform array/texture)   │
│  ├─ Vertex shader: morph + bone skinning           │
│  ├─ Fragment shader: full toon shading             │
│  └─ glDrawElements (indexed triangles)             │
│                                                      │
│  5b. CPU Path (SDEF meshes)                        │
│  ├─ Tessellator mode (immediate mode)             │
│  └─ CPU-skinned positions passed to GL            │
└──────────────────────────────────────────────────────┘
```

---

## Key Components

### 1. GpuSkinningRenderer.java

#### Public API

| Method | Purpose |
|--------|---------|
| `resolveSkinningMode(requestedMode, boneCount)` | Auto-select palette/texture/CPU based on hardware & bone count |
| `begin(mode, boneCount, matrices)` | Activate GPU skinning shader, upload bone matrices |
| `end()` | Deactivate GPU skinning, restore GL state |
| `beginOutline(mode, boneCount, matrices)` | Activate outline shader with backface extrusion |
| `endOutline()` | Deactivate outline, restore culling |
| `ensureVboBuilt(model)` | Cache VBOs for all meshes (lazy build, one-time cost) |
| `drawMesh(mesh, index, globalOffset, morphDisp, model)` | Draw single mesh with VBO or fallback to immediate |
| `meshRequiresCpuSkinning(mesh)` | Check if mesh has SDEF (spherical deformation) |
| `cleanup()` | Release all shader programs & VBO cache |

#### Shader Programs

##### Main Pass (Toon Shading)
- **palette**: `uBones[N]` uniform array (N = 96-256 depending on GL_MAX_VERTEX_UNIFORM_COMPONENTS)
- **texture**: bone matrices in float texture (4 pixels × boneCount rows)

**Vertex shader input:**
```glsl
attribute vec4 aBoneIndex;      // bone indices (0-3)
attribute vec4 aBoneWeight;     // bone weights (0.0-1.0)
attribute vec3 aMorphDisp;      // morph vertex displacement
```

**Vertex shader output:**
```glsl
varying vec3 vNormal;           // skinned normal (view space)
varying vec2 vTexCoord;         // texture coordinates
varying vec3 vViewPos;          // position (view space)
```

**Fragment shader** (full toon):
- Multi-light toon shading (2 main + block light)
- Rim lighting
- Specular highlights (toon-quantized)
- Metallic & roughness
- Fresnel reflectivity
- Emission
- Saturation control
- Block light contribution (daylight cycle)

##### Outline Pass
- **outlinePaletteProgram**: palette-based bone skinning + backface extrusion
- **outlineTextureProgram**: texture-based bone skinning + backface extrusion

**Vertex transformation**:
1. Apply morph displacement: `position += aMorphDisp`
2. Skin with bone matrices: weighted sum of transformed vertices
3. Transform to view space: `gl_ModelViewMatrix * skinnedPos`
4. Push along view-space normal: `viewPos += viewNorm * outlineWidth`
5. Apply distance fade: `outlineWidth *= clamp(distance * 0.1, 0.3, 2.0)`

#### VBO Infrastructure

**Interleaved Vertex Buffer (GL_STATIC_DRAW)**:
```
Stride = 64 bytes per vertex
Offset  0: position (3f)  [12 bytes]
Offset 12: texCoord (2f)  [8 bytes]
Offset 20: normal   (3f)  [12 bytes]
Offset 32: boneIdx  (4f)  [16 bytes]
Offset 48: boneWt   (4f)  [16 bytes]
```

**Index Buffer (GL_UNSIGNED_INT)**:
- Triangle indices (GL_TRIANGLES mode)

**Morph VBO (GL_STREAM_DRAW)**:
```
Stride = 12 bytes per vertex
Offset 0: morphDisp (3f)  [12 bytes]
```
- Only created/updated when morph target active
- Per-frame update with `glBufferData(..., GL_STREAM_DRAW)`

#### Bone Matrix Upload

**Palette mode** (fast, limited bones):
```java
// GL_MAX_VERTEX_UNIFORM_COMPONENTS query
// Allocate N bones where N = (available - reserved) / 16
GL20.glUniformMatrix4(loc, false, matrices);  // 16 floats per bone
```

**Texture mode** (slower, unlimited bones):
```java
// 4 pixels wide × boneCount rows
// Each pixel = one vec4 (one matrix row)
// Fetch via GLSL: texture2D(uBoneTex, vec2(x_frac, bone_index_norm))
GL11.glTexImage2D(..., GL_RGBA32F, 4, boneCount, ...)
```

---

### 2. CustomPlayerRenderer.java

#### Render Flow

```
renderPlayer(player, x, y, z, partialTicks):
  ├─ Load model & textures
  ├─ Setup transforms (rotation, scale, sneaking)
  │
  ├─ Animation phase:
  │  ├─ Update action animator
  │  ├─ Get bone count & matrices (ModelManager)
  │  ├─ Resolve skinning mode (GPU palette / texture / CPU)
  │  ├─ Check for SDEF meshes
  │  ├─ Build VBOs (GPU path)
  │  └─ Compute CPU skinning if needed (SDEF + outline)
  │
  ├─ Outline pass (if active):
  │  ├─ GPU outline (non-SDEF) → beginOutline() / drawMesh() / endOutline()
  │  └─ CPU outline (SDEF present) → ToonShaderManager path
  │
  └─ Main pass:
     ├─ GPU sub-pass (non-SDEF meshes)
     │  └─ begin() / drawMesh() per mesh / end()
     └─ CPU sub-pass (SDEF + fallback meshes)
        └─ ToonShaderManager.enableToon() / drawStatic/Animated() / disableToon()
```

#### Per-Mesh GPU/CPU Decision

```java
boolean gpuAvailable = hasAnimation && resolvedMode != CPU;
boolean anySdef = any(model.meshes, m -> meshRequiresCpuSkinning(m));
boolean needCpuOutput = !gpuAvailable || anySdef;

// GPU sub-pass: only non-SDEF meshes
if (gpuAvailable) {
    for (mesh : model.meshes) {
        if (!meshRequiresCpuSkinning(mesh)) {
            drawMesh_GPU(mesh);
        }
    }
}

// CPU sub-pass: SDEF meshes + fallback
if (hasCpuMeshes) {
    for (mesh : model.meshes) {
        if (!gpuAvailable || meshRequiresCpuSkinning(mesh)) {
            drawMesh_CPU(mesh);
        }
    }
}
```

**Benefit**: Models with mostly GPU-compatible meshes + few SDEF meshes still get GPU performance for the majority.

---

### 3. ToonShaderManager.java

#### New Shared Uniform Upload

```java
public static void applyToonUniforms(int program);
public static void applyOutlineUniforms(int program);
```

Allows GpuSkinningRenderer (and future renderers) to reuse toon parameters without code duplication.

**Uniforms set**:
- `toonLevels`, `shadowBrightness`, `rimPower`, `rimColor`
- `specularEnabled`, `specularPower`, `specularStrength`
- `metallic`, `roughness`, `reflectivity`, `glossiness`
- `ambient`, `emission`, `fresnelPower`, `saturation`
- `blockLightDir`, `blockLightColor`, `blockLightIntensity`

---

## SDEF (Spherical Deformation) Handling

### Detection
```java
mesh.hasSdef = (PMX flag 0x0080 set)  // isLocalGrant
&& any(mesh.weightTypes) == 3         // BDEF4 with SDEF
```

### Fallback Strategy
1. **Per-mesh check**: `GpuSkinningRenderer.meshRequiresCpuSkinning(mesh)`
2. **GPU unavailable for SDEF**: Fall back to CPU skinning (BoneAnimator.skinVertices)
3. **Mixed rendering**: Same model can have GPU + CPU meshes in one frame

### Why?
- SDEF requires quaternion slerp-based spherical blend on GPU (complex, limited hardware support)
- CPU SDEF is mature & reliable (BoneAnimator has full SDEF logic)
- Keeping GPU for non-SDEF meshes maintains performance benefit

---

## Performance Characteristics

### GPU Skinning (non-SDEF)
| Metric | Benefit |
|--------|---------|
| CPU load | ↓↓↓ (bone matrix math → GPU) |
| GPU load | ↑ (vertex shader) |
| Memory bandwidth | ↓ (VBO cache, no CPU→GPU per-frame) |
| Latency | ↓ (GPU parallel processing) |
| Model size | 30k vertices = ~2-3ms GPU (vs 5-10ms CPU) |

### CPU Skinning (SDEF fallback)
| Metric | Impact |
|--------|--------|
| CPU load | ↑↑ (SDEF quaternion math) |
| Throughput | ~3k-5k vertices/ms (single thread) |
| Best for | Small models, animations with complex SDEF |

### VBO Overhead
- **One-time cost**: `ensureVboBuilt()` called once per model load
  - 30k vertices × 64 bytes = 1.92 MB upload
  - ~1-5ms depending on system
- **Per-frame cost**: None (VBO is immutable, only morph VBO updates if needed)

---

## Configuration

### ModConfig.java

```java
// Skinning mode selection
public static int skinningMode = SKINNING_AUTO;  // 0=auto, 1=cpu, 2=gpu_palette, 3=gpu_texture

// GPU mode thresholds
public static boolean gpuOutlineEnabled = true;  // Use GPU for outline when available
```

### Resolution Algorithm

```
resolveSkinningMode(requested, boneCount):
  IF boneCount > MAX_BONES:
    RETURN CPU
  IF requested == AUTO:
    IF boneCount <= palette_limit && palette_ok:
      RETURN PALETTE
    IF texture_skinning_ok:
      RETURN TEXTURE
    RETURN CPU
  IF requested == PALETTE:
    IF boneCount <= palette_limit && palette_ok:
      RETURN PALETTE
    IF texture_ok:
      RETURN TEXTURE
    RETURN CPU
  IF requested == TEXTURE:
    IF texture_ok:
      RETURN TEXTURE
    IF palette_ok:
      RETURN PALETTE
    RETURN CPU
```

---

## Troubleshooting

### GPU Outline not appearing
- **Check**: Does model have SDEF meshes? (`GpuSkinningRenderer.meshRequiresCpuSkinning()`)
- **Solution**: If SDEF present, GPU outline disabled (falls back to CPU)
- **Workaround**: Minimize SDEF usage in model; use BDEF4 instead

### Visual artifacts (black/corrupted meshes)
- **Likely**: Morph VBO not uploading correctly
- **Debug**: Check `updateMorphVbo()` buffer bounds
- **Check**: `globalVertexOffset + vertexCount * 3 <= morphDisplacements.length`

### Performance regression (slower than CPU skinning)
- **Likely**: GPU upload overhead exceeds shader savings
- **Check**: Model size (small models < 5k vertices favor CPU)
- **Check**: GPU shader complexity (toon shading is relatively expensive)
- **Solution**: Profile with `-Dfogame.vertexarraydebugging=true` if available

### Bone limit exceeded
- **Error**: `boneCount > paletteBoneLimit`
- **Resolution**: Auto-falls back to CPU or texture skinning
- **Check logs**: GPU skinning initialization message

---

## Future Optimizations

### P4 (Low Priority)
1. **Skeletal LOD**: Use fewer bones for distant players
2. **GPU morph merging**: Pack multiple morph targets into single texture
3. **Deferred outline**: Stencil-based outline (cheaper)
4. **Instancing**: Multi-player rendering with one draw call

### P5 (Research)
1. **Compute shader skinning**: Offload to compute stage (faster, but requires GL 4.3)
2. **Double-buffering VBO**: Avoid stalls with ring buffer
3. **Ray-traced morphs**: GPU-side blend shape interpolation

---

## References

- **OpenGL 2.1 Spec**: https://www.khronos.org/opengl/wiki/OpenGL_2.1
- **GLSL 120**: https://www.khronos.org/opengl/wiki/OpenGL_Shading_Language
- **PMX Format**: https://github.com/benikabocha/saba/wiki/PMX-Format
- **VRM Spec**: https://github.com/vrm-c/vrm-specification
