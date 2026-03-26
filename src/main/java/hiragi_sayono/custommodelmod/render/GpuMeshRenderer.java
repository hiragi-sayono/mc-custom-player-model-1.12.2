package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.model.ModelData;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import java.util.*;

/**
 * GPU Mesh Renderer
 * =================
 * 静的: Display List (glCallList 1回)
 * アニメーション: Tessellator (Minecraftのバッチ最適化を活用)
 * 影: バウンディングボックス (8頂点)
 */
public class GpuMeshRenderer {

    private static final Map<String, int[]> dlCache = new HashMap<>();
    private static String dlPath = "";
    private static boolean staticModel = false;

    // ===================================================================
    // Display List (静的モデル)
    // ===================================================================

    public static boolean ensureCompiled(ModelData model) {
        if (model == null || !model.isValid) return false;
        String path = model.sourcePath != null ? model.sourcePath : "";

        for (ModelData.Mesh m : model.meshes) {
            if (m.hasSkinning()) { staticModel = false; return false; }
        }
        staticModel = true;

        if (dlCache.containsKey(path) && path.equals(dlPath)) return true;
        cleanup();
        dlPath = path;

        int[] ids = new int[model.meshes.size()];
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();

        for (int i = 0; i < model.meshes.size(); i++) {
            ModelData.Mesh mesh = model.meshes.get(i);
            if (mesh.positions == null || mesh.positions.length == 0) { ids[i] = 0; continue; }
            ids[i] = GL11.glGenLists(1);
            GL11.glNewList(ids[i], GL11.GL_COMPILE);
            drawTessellator(mesh, null, null, 0, tess, buf);
            GL11.glEndList();
        }
        dlCache.put(path, ids);
        return true;
    }

    public static boolean drawStatic(ModelData model, int mi) {
        if (!staticModel) return false;
        String path = model.sourcePath != null ? model.sourcePath : "";
        int[] ids = dlCache.get(path);
        if (ids == null || mi >= ids.length || ids[mi] == 0) return false;
        GL11.glCallList(ids[mi]);
        return true;
    }

    // ===================================================================
    // Tessellator描画 (アニメーション/Display Listコンパイル共用)
    // ===================================================================

    public static void drawAnimated(ModelData.Mesh mesh, float[] animPos, float[] animNorm,
                                     int globalOff, Tessellator tess, BufferBuilder buf) {
        drawTessellator(mesh, animPos, animNorm, globalOff, tess, buf);
    }

    private static void drawTessellator(ModelData.Mesh mesh, float[] aPos, float[] aNrm,
                                         int gOff, Tessellator tess, BufferBuilder buf) {
        if (mesh.positions == null || mesh.positions.length == 0) return;

        boolean ha = aPos != null && aPos.length >= (gOff + mesh.vertexCount) * 3;
        boolean hn = aNrm != null && aNrm.length >= (gOff + mesh.vertexCount) * 3;
        boolean huv = mesh.texCoords != null && mesh.texCoords.length >= mesh.vertexCount * 2;
        boolean hnm = mesh.normals != null && mesh.normals.length >= mesh.vertexCount * 3;

        float[] p = ha ? aPos : mesh.positions;
        float[] n = hn ? aNrm : (hnm ? mesh.normals : null);
        float[] uv = mesh.texCoords;
        int po = ha ? gOff * 3 : 0;
        int no = hn ? gOff * 3 : 0;

        buf.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_NORMAL);

        if (mesh.indices != null && mesh.indices.length > 0) {
            int[] idx = mesh.indices;
            int maxVi = mesh.vertexCount - 1;
            for (int i = 0; i < idx.length; i++) {
                int vi = idx[i];
                if (vi < 0 || vi > maxVi) continue;
                int pi = po + vi * 3;
                buf.pos(p[pi], p[pi + 1], p[pi + 2])
                   .tex(huv ? uv[vi * 2] : 0f, huv ? uv[vi * 2 + 1] : 0f)
                   .normal(n != null ? n[no + vi * 3] : 0f,
                           n != null ? n[no + vi * 3 + 1] : 1f,
                           n != null ? n[no + vi * 3 + 2] : 0f)
                   .endVertex();
            }
        } else {
            for (int i = 0; i < mesh.vertexCount; i++) {
                int pi = po + i * 3;
                buf.pos(p[pi], p[pi + 1], p[pi + 2])
                   .tex(huv ? uv[i * 2] : 0f, huv ? uv[i * 2 + 1] : 0f)
                   .normal(n != null ? n[no + i * 3] : 0f,
                           n != null ? n[no + i * 3 + 1] : 1f,
                           n != null ? n[no + i * 3 + 2] : 0f)
                   .endVertex();
            }
        }
        tess.draw();
    }

    // ===================================================================
    // バウンディングボックス (影用)
    // ===================================================================

    private static float[] bounds;
    private static String boundsPath = "";

    /**
     * モデルのバウンディングボックスを取得 [minX, maxX, minY, maxY, minZ, maxZ]
     */
    public static float[] getShadowBounds(ModelData model) {
        return getBounds(model);
    }

    private static float[] getBounds(ModelData model) {
        String path = model.sourcePath != null ? model.sourcePath : "";
        if (path.equals(boundsPath) && bounds != null) return bounds;
        float minX=1e9f, maxX=-1e9f, minY=1e9f, maxY=-1e9f, minZ=1e9f, maxZ=-1e9f;
        boolean found = false;
        for (ModelData.Mesh m : model.meshes) {
            if (!m.visible || m.positions == null) continue;
            int step = Math.max(1, m.vertexCount / 100);
            for (int i = 0; i < m.vertexCount; i += step) {
                float x=m.positions[i*3], y=m.positions[i*3+1], z=m.positions[i*3+2];
                if(x<minX)minX=x; if(x>maxX)maxX=x;
                if(y<minY)minY=y; if(y>maxY)maxY=y;
                if(z<minZ)minZ=z; if(z>maxZ)maxZ=z;
                found=true;
            }
        }
        if (!found) return null;
        bounds = new float[]{minX,maxX,minY,maxY,minZ,maxZ};
        boundsPath = path;
        return bounds;
    }

    public static boolean isStatic() { return staticModel; }

    public static void cleanup() {
        for (int[] ids : dlCache.values()) for (int id : ids) if (id!=0) GL11.glDeleteLists(id,1);
        dlCache.clear(); dlPath = ""; bounds = null; boundsPath = "";
    }
}
