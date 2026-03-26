package hiragi_sayono.custommodelmod.model.mmd;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.model.ModelData;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * PMX驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驛｢譎｢・ｽ・ｭ驛｢譎｢・ｽ・ｼ驛｢謨鳴驛｢譎｢・ｽ・ｼ
 * ===================
 * MikuMikuDance PMX 2.0 / 2.1 髯溷私・ｽ・｢髯溷床・ｸ螂・ｽｽ蟶晏擅繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驛｢・ｧ・つ驍ｵ・ｲ郢晢ｽｻ *
 * 髫ｨ繝ｻ・｣・ｰ PMX驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ髫ｶ蝣､豢ｸ・つ繝ｻ・ｰ (髫ｶ蠑ｱ・翫・・ｦ郢晢ｽｻ:
 *   [驛｢譎渉・･郢晢ｽ｣驛｢謨鳴驛｢譎｢・ｽ・ｼ]   驕ｶ鄙ｫ繝ｻ驛｢譎・ｽｧ・ｭ邵ｺ螟ゑｽｹ譏ｴ繝ｻ邵ｺ繝ｻ"PMX ", 驛｢譎√・郢晢ｽｻ驛｢・ｧ繝ｻ・ｸ驛｢譎｢・ｽ・ｧ驛｢譎｢・ｽ・ｳ, 驛｢・ｧ繝ｻ・ｨ驛｢譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｳ驛｢譎｢・ｽ・ｼ驛｢譏ｴ繝ｻ邵ｺ繝ｻ・ｹ譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｰ鬩包ｽｲ郢晢ｽｻ *   [驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ・取凵・ｫ・ｰ郢晢ｽｻ繝ｻ・ｰ繝ｻ・ｱ] 驕ｶ鄙ｫ繝ｻ驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ・取凵諠ｺ郢晢ｽｻ 驛｢・ｧ繝ｻ・ｳ驛｢譎｢・ｽ・｡驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ *   [鬯ｯ繝ｻ・臥ｸｺ雖・      驕ｶ鄙ｫ繝ｻ髣厄ｽｴ陷･・ｲ繝ｻ・ｽ繝ｻ・ｮ, 髮主｢薙・繝ｻ・ｷ郢晢ｽｻ UV, 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｦ驛｢・ｧ繝ｻ・ｧ驛｢・ｧ繝ｻ・､驛｢譏ｴ繝ｻ *   [鬯ｮ・ｱ繝ｻ・｢]         驕ｶ鄙ｫ繝ｻ髣包ｽｳ髣・ｽｽ繝ｻ・ｧ髮区ｩｸ・ｽ・ｽ繝ｻ・｢驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ
 *   [驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・手ｩ・驕ｶ鄙ｫ繝ｻ驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｹ譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驛｢譏懶ｽｻ・｣邵ｺ蟶ｷ・ｹ譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・ｹ驛｢譏ｴ繝ｻ *   [驛｢譎・ｽｧ・ｭ郢晢ｽｦ驛｢譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｫ] 驕ｶ鄙ｫ繝ｻ髫ｴ螢ｼ鬆・・・ｳ繝ｻ・ｪ (驍ｵ・ｺ繝ｻ・ｩ驍ｵ・ｺ繝ｻ・ｮ驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｹ・ｧ陷代・・ｽ・ｽ繝ｻ・ｿ驍ｵ・ｺ郢晢ｽｻ・つ遶擾ｽｽ繝ｻ・ｽ隴会ｽｮ隰ｫ繝ｻ・ｬ・ｰ闕ｳ螂・ｽｿ・･驍ｵ・ｺ郢晢ｽｻ
 *   [驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ]     驕ｶ鄙ｫ繝ｻ驛｢・ｧ繝ｻ・ｹ驛｢・ｧ繝ｻ・ｱ驛｢譎｢・ｽ・ｫ驛｢譎冗樟・趣ｽｦ鬯ｮ・ｫ闕ｳ・ｻ繝ｻ・ｱ繝ｻ・､
 *   [驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譎・ｽｩ繝ｻ    驕ｶ鄙ｫ繝ｻ鬮ｯ・ｦ繝ｻ・ｨ髫ｲ・ｰ郢晢ｽｻ繝ｻ・､霑壼遜・ｽ・ｽ繝ｻ・｢驛｢譏ｴ繝ｻ郢晢ｽｻ驛｢・ｧ繝ｻ・ｿ
 *   [鬮ｯ・ｦ繝ｻ・ｨ鬩穂ｼ夲ｽｽ・ｺ髫ｴ・ｫ繝ｻ・ｰ]     驕ｶ鄙ｫ繝ｻUI鬨ｾ蛹・ｽｽ・ｨ (髫ｴ蟷｢・ｽ・ｬMOD驍ｵ・ｺ繝ｻ・ｧ驍ｵ・ｺ繝ｻ・ｯ髣包ｽｳ陝雜｣・ｽ・ｦ郢晢ｽｻ
 *   [髯ｷ螟ｧ・ｸ謇假ｽｽ・ｽ郢晢ｽｻJoint] 驕ｶ鄙ｫ繝ｻ髴大､ｲ・ｽ・ｩ鬨ｾ繝ｻ繝ｻ繝ｻ・ｼ騾ｧ・ｮ繝ｻ・ｮ驕会ｽｼ騾｡繝ｻ(髫ｴ蟷｢・ｽ・ｬMOD驍ｵ・ｺ繝ｻ・ｧ驍ｵ・ｺ繝ｻ・ｯ髣包ｽｳ陝雜｣・ｽ・ｦ郢晢ｽｻ
 *
 * 髫ｨ繝ｻ・｣・ｰ 髯溯ｶ｣・ｽ・ｧ髫ｶ轣倩｡ｷ繝ｻ・ｳ繝ｻ・ｻ驍ｵ・ｺ繝ｻ・ｮ鬯ｩ謌奇ｽｼ雋ｻ・ｼ繝ｻ
 *   PMX: 髯晢ｽｾ繝ｻ・ｦ髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ (Y=髣包ｽｳ郢晢ｽｻ Z=髯ｷ莉｣繝ｻ
 *   Minecraft (OpenGL): 髯ｷ・ｿ繝ｻ・ｳ髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ (Y=髣包ｽｳ郢晢ｽｻ Z=髯溯ｼ斐・
 *   驕ｶ鄙ｫ繝ｻZ髯溯ｶ｣・ｽ・ｧ髫ｶ轣倡函繝ｻ螳壽╂陝雜｣・ｽ・ｻ繝ｻ・｢驍ｵ・ｺ陷会ｽｱ遯ｶ・ｻ髯樊ｺｽ蛻､鬩ｪ・､驍ｵ・ｺ陷ｷ・ｶ繝ｻ繝ｻ
 */
public class PmxLoader {

    /**
     * PMX驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驛｢・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驛｢・ｧ髦ｮ蜷ｶﾂ繝ｻModelData 驛｢・ｧ陞ｳ螟ｲ・ｽ・ｿ隴∫ｵｶ繝ｻ
     */
    public static ModelData load(File file) {
        ModelData model = new ModelData();
        model.sourcePath = file.getAbsolutePath();

        try {
            byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());
            PmxReader reader = new PmxReader(fileBytes);

            // ---- 驛｢譎渉・･郢晢ｽ｣驛｢謨鳴驛｢譎｢・ｽ・ｼ ----
            readHeader(reader);

            // ---- 驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ・取凵・ｫ・ｰ郢晢ｽｻ繝ｻ・ｰ繝ｻ・ｱ ----
            model.modelName = reader.readText();
            reader.readText();
            reader.readText();
            reader.readText();

            // ---- 鬯ｯ繝ｻ・臥ｸｺ繝ｻ----
            int vertexCount = reader.readInt();
            float[] positions = new float[vertexCount * 3];
            float[] normals = new float[vertexCount * 3];
            float[] texCoords = new float[vertexCount * 2];
            int[] boneIndices = new int[vertexCount * 4];
            float[] boneWeights = new float[vertexCount * 4];
            byte[] weightTypes = new byte[vertexCount];
            // SDEF 驛｢譏ｴ繝ｻ郢晢ｽｻ驛｢・ｧ繝ｻ・ｿ (髯滂ｽ｢郢晢ｽｻ繝ｻ・ｦ遶擾ｽｵ陷・ｽｾ驍ｵ・ｺ繝ｻ・ｫ鬩墓慣・ｽ・ｺ髣厄ｽｫ郢晢ｽｻ
            float[] sdefC = null;
            float[] sdefR0 = null;
            float[] sdefR1 = null;
            boolean hasSdef = false;

            for (int i = 0; i < vertexCount; i++) {
                // 髣厄ｽｴ陷･・ｲ繝ｻ・ｽ繝ｻ・ｮ (Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢: 髯晢ｽｾ繝ｻ・ｦ髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ驕ｶ鬘假ｽｲ讓贋ｾ｡髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ)
                positions[i * 3]     = reader.readFloat();     // X
                positions[i * 3 + 1] = reader.readFloat();     // Y
                positions[i * 3 + 2] = -reader.readFloat();    // Z (髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢)

                // 髮主｢薙・繝ｻ・ｷ郢晢ｽｻ(Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢)
                normals[i * 3]     = reader.readFloat();
                normals[i * 3 + 1] = reader.readFloat();
                normals[i * 3 + 2] = -reader.readFloat();

                // UV
                texCoords[i * 2]     = reader.readFloat();
                texCoords[i * 2 + 1] = reader.readFloat();

                // 鬮ｴ謇假ｽｽ・ｽ髯ｷ莨夲ｽ｣・ｰUV (驛｢・ｧ繝ｻ・ｹ驛｢・ｧ繝ｻ・ｭ驛｢譏ｴ繝ｻ郢晢ｽｻ)
                for (int j = 0; j < reader.additionalUVCount; j++) {
                    reader.readFloat(); reader.readFloat();
                    reader.readFloat(); reader.readFloat();
                }

                weightTypes[i] = (byte) readBoneWeight(reader, i, boneIndices, boneWeights,
                        vertexCount, sdefC, sdefR0, sdefR1);
                if (weightTypes[i] == 3) {
                    if (!hasSdef) {
                        sdefC = new float[vertexCount * 3];
                        sdefR0 = new float[vertexCount * 3];
                        sdefR1 = new float[vertexCount * 3];
                        hasSdef = true;
                    }
                    // 髯ｷﾂ陝雜｣・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ (2驛｢譏懶ｽｻ・｣邵ｺ蟷δ・ｶ繝ｻ・ｮ: 鬯ｩ貊難ｽｦ鄙ｫ繝ｻ鬩墓慣・ｽ・ｺ髣厄ｽｫ隴取得・ｽ・ｾ陟募ｨｯ繝ｻ驛｢譏ｴ繝ｻ郢晢ｽｻ驛｢・ｧ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・ｯ髫ｴ魃会ｽｽ・｢驍ｵ・ｺ繝ｻ・ｫ髣包ｽｳ・つ髫ｴ蠑ｱ・・・・､騾包ｽｻ霎溷､ゑｽｸ・ｺ繝ｻ・ｫ髣厄ｽｫ隴取得・ｽ・ｭ闖ｫ・ｶ繝ｻ・ｸ陋ｹ・ｻ遶擾ｽｩ)
                }

                // 驛｢・ｧ繝ｻ・ｨ驛｢譏ｴ繝ｻ邵ｺ螟雁ｱ占悋・ｲ驍擾ｽｫ
                reader.readFloat();
            }

            // ---- 鬯ｮ・ｱ繝ｻ・｢ (驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ) ----
            int indexCount = reader.readInt();
            int[] indices = new int[indexCount];
            for (int i = 0; i < indexCount; i += 3) {
                // 鬯ｮ・ｱ繝ｻ・｢驍ｵ・ｺ繝ｻ・ｮ鬯ｯ繝ｻ・臥ｸｺ蟷・ｽｬ繝ｻ繝ｻ繝ｻ・ｺ闕ｳ螂・ｽｽ螳壽╂陝雜｣・ｽ・ｻ繝ｻ・｢ (髯晢ｽｾ繝ｻ・ｦ髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ驕ｶ鬘假ｽｲ讓贋ｾ｡髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ驍ｵ・ｺ繝ｻ・ｧ驛｢譎｢・ｽ・ｯ驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ邵ｺ繝ｻ・ｹ譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｰ鬯ｨ・ｾ郢晢ｽｻ繝ｻ・ｻ繝ｻ・｢)
                int i0 = reader.readVertexIndex();
                int i1 = reader.readVertexIndex();
                int i2 = reader.readVertexIndex();
                indices[i]     = i0;
                indices[i + 1] = i2;
                indices[i + 2] = i1;
            }

            // ---- 驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・弱・----
            int textureCount = reader.readInt();
            for (int i = 0; i < textureCount; i++) {
                String texPath = reader.readText();
                // 驛｢譎√・郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ驛｢譎｢・ｽ・ｩ驛｢譏ｴ繝ｻ邵ｺ蜥擾ｽｹ譎｢・ｽ・･驛｢・ｧ陋幢ｽｵ邵ｺ蟶ｷ・ｹ譎｢・ｽ・ｩ驛｢譏ｴ繝ｻ邵ｺ蜥擾ｽｹ譎｢・ｽ・･驍ｵ・ｺ繝ｻ・ｫ鬩搾ｽｨ繝ｻ・ｱ髣包ｽｳ・つ
                texPath = texPath.replace('\\', '/');
                model.texturePaths.add(texPath);
            }

            // ---- 驛｢譎・ｽｧ・ｭ郢晢ｽｦ驛｢譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｫ 驕ｶ鄙ｫ繝ｻ驛｢譎｢・ｽ・｡驛｢譏ｴ繝ｻ邵ｺ蜥擾ｽｹ譎｢・ｽ・･髯具ｽｻ郢晢ｽｻ霑夲ｽ｡ ----
            int materialCount = reader.readInt();
            int indexOffset = 0;

            for (int mi = 0; mi < materialCount; mi++) {
                String matName = reader.readText();
                reader.readText(); // 鬮｣謳ｾ・ｽ・ｱ鬮ｫ・ｱ隶抵ｽｫ鬪ｭ繝ｻ

                // 驛｢譏ｴ繝ｻ邵ｺ繝ｻ・ｹ譎・ｽｼ驥・､ｼ・ｹ譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｺ雎ｼ・ｶ繝ｻ・ｲ (RGBA)
                reader.readFloat(); reader.readFloat(); reader.readFloat(); reader.readFloat();
                // 驛｢・ｧ繝ｻ・ｹ驛｢譎擾ｽ｣・ｹ邵ｺ蜀暦ｽｹ譎｢・ｽ・･驛｢譎｢・ｽ・ｩ雎ｼ・ｶ繝ｻ・ｲ + 髯滓汚・ｽ・ｷ髯溯ｶ｣・ｽ・ｦ
                reader.readFloat(); reader.readFloat(); reader.readFloat(); reader.readFloat();
                // 驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｳ驛｢譎∽ｾｭ邵ｺ鬘費ｽｹ譎｢・ｽ・ｳ驛｢譎槭Γ霑夲ｽ｡
                reader.readFloat(); reader.readFloat(); reader.readFloat();
                // 髫ｰ・ｰ陷諤懈・驛｢譎・ｽｼ驥・ｸｷ・ｹ・ｧ繝ｻ・ｰ
                reader.readByte();
                // 驛｢・ｧ繝ｻ・ｨ驛｢譏ｴ繝ｻ邵ｺ螢ｽ・ｿ・ｶ繝ｻ・ｲ + 驛｢・ｧ繝ｻ・ｵ驛｢・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ
                reader.readFloat(); reader.readFloat(); reader.readFloat(); reader.readFloat();
                reader.readFloat();
                // 驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｹ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ
                int texIndex = reader.readTextureIndex();
                // 驛｢・ｧ繝ｻ・ｹ驛｢譎・ｽｼ譁絶襖驛｢・ｧ繝ｻ・｢驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・弱・
                reader.readTextureIndex();
                reader.readByte();
                // 驛｢譎冗樟邵ｺ繝ｻ・ｹ譎｢・ｽ・ｼ驛｢譎｢・ｽ・ｳ驛｢譎・ｽｼ驥・ｸｷ・ｹ・ｧ繝ｻ・ｰ
                int toonFlag = reader.readByte();
                if (toonFlag == 0) {
                    reader.readTextureIndex(); // 髯区ｺｷ蜚ｱ隰厄ｽｨ驛｢譎冗樟邵ｺ繝ｻ・ｹ譎｢・ｽ・ｼ驛｢譎｢・ｽ・ｳ
                } else {
                    reader.readByte(); // 髯ｷ闌ｨ・ｽ・ｱ髫ｴ蟶幢ｽｳ・ｨ郢晢ｽｨ驛｢・ｧ繝ｻ・･驛｢譎｢・ｽ・ｼ驛｢譎｢・ｽ・ｳ
                }
                // 驛｢譎｢・ｽ・｡驛｢譎｢・ｽ・｢
                reader.readText();
                // 鬯ｮ・ｱ繝ｻ・｢髫ｰ・ｨ繝ｻ・ｰ
                int faceVertexCount = reader.readInt();

                // 驛｢譎・ｽｧ・ｭ郢晢ｽｦ驛｢譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｫ驍ｵ・ｺ繝ｻ・ｫ髯昴・・ｽ・ｾ髯滂ｽ｢隲帛ｲｩ繝ｻ驛｢・ｧ闕ｵ譁滄豪・ｹ譏ｴ繝ｻ邵ｺ蜥擾ｽｹ譎｢・ｽ・･驛｢・ｧ陷代・・ｽ・ｽ隲帛現繝ｻ
                ModelData.Mesh mesh = new ModelData.Mesh(matName);
                mesh.vertexCount = vertexCount;
                mesh.positions = positions;
                mesh.normals = normals;
                mesh.texCoords = texCoords;
                mesh.boneIndices = boneIndices;
                mesh.boneWeights = boneWeights;
                mesh.weightTypes = weightTypes;
                mesh.hasSdef = hasSdef;
                if (hasSdef) {
                    mesh.sdefC = sdefC;
                    mesh.sdefR0 = sdefR0;
                    mesh.sdefR1 = sdefR1;
                }
                mesh.materialIndex = texIndex;

                mesh.indices = new int[faceVertexCount];
                System.arraycopy(indices, indexOffset, mesh.indices, 0, faceVertexCount);
                mesh.triangleCount = faceVertexCount / 3;

                model.meshes.add(mesh);
                indexOffset += faceVertexCount;
            }

            // ---- 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ ----
            int boneCount = reader.readInt();
            for (int i = 0; i < boneCount; i++) {
                ModelData.Bone bone = new ModelData.Bone();
                bone.name = reader.readText();
                bone.nameEn = reader.readText();

                // 髣厄ｽｴ陷･・ｲ繝ｻ・ｽ繝ｻ・ｮ (Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢)
                bone.posX = reader.readFloat();
                bone.posY = reader.readFloat();
                bone.posZ = -reader.readFloat();

                bone.parentIndex = reader.readBoneIndex();
                bone.transformOrder = reader.readInt();

                // 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ驛｢譎・ｽｼ驥・ｸｷ・ｹ・ｧ繝ｻ・ｰ
                int boneFlags = reader.readShort() & 0xFFFF;

                // 髫ｰ證ｦ・ｽ・･鬩搾ｽｯ陞｢・ｼ郢晢ｽｻ
                if ((boneFlags & 0x0001) != 0) {
                    reader.readBoneIndex();
                } else {
                    reader.readFloat(); reader.readFloat(); reader.readFloat(); // 驛｢・ｧ繝ｻ・ｪ驛｢譎・ｽｼ譁絶落驛｢譏ｴ繝ｻ郢晢ｽｨ
                }

                // 髯懃軸・ｫ繝ｻ・ｽ・ｻ繝ｻ・｢髣皮甥ﾂ繝ｻ・ｽ・ｸ郢晢ｽｻ/ 鬩募∞・ｽ・ｻ髯ｷ蜥ｲ・ｩ繧托ｽｽ・ｻ陋溘・・ｽ・ｸ郢晢ｽｻ
                bone.isLocalGrant = (boneFlags & 0x0080) != 0;
                boolean hasRotGrant = (boneFlags & 0x0100) != 0;
                boolean hasTransGrant = (boneFlags & 0x0200) != 0;
                if (hasRotGrant || hasTransGrant) {
                    bone.grantParentIndex = reader.readBoneIndex();
                    bone.grantRatio = reader.readFloat();
                    bone.hasRotationGrant = hasRotGrant;
                    bone.hasTranslationGrant = hasTransGrant;
                }

                if ((boneFlags & 0x0400) != 0) {
                    bone.hasFixedAxis = true;
                    bone.fixedAxisX = reader.readFloat();
                    bone.fixedAxisY = reader.readFloat();
                    bone.fixedAxisZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                }

                // 驛｢譎｢・ｽ・ｭ驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｫ驛｢譎｢・ｽ・ｫ鬮ｴ繝ｻ・ｽ・ｸ
                if ((boneFlags & 0x0800) != 0) {
                    bone.hasLocalAxis = true;
                    bone.localAxisXx = reader.readFloat();
                    bone.localAxisXy = reader.readFloat();
                    bone.localAxisXz = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    bone.localAxisZx = reader.readFloat();
                    bone.localAxisZy = reader.readFloat();
                    bone.localAxisZz = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                }


                bone.deformAfterPhysics = (boneFlags & 0x1000) != 0;
                // 髯樊ｺｷ・､諷壼､仙寰繝ｻ・ｪ髯樊ｺｽ逕･繝ｻ・ｽ繝ｻ・｢
                if ((boneFlags & 0x2000) != 0) {
                    bone.externalParentKey = reader.readInt();
                }

                // IK
                bone.isIK = (boneFlags & 0x0020) != 0;
                if (bone.isIK) {
                    ModelData.IKData ik = new ModelData.IKData();
                    ik.targetBoneIndex = reader.readBoneIndex();
                    ik.loopCount = reader.readInt();
                    ik.limitAngle = reader.readFloat();

                    int linkCount = reader.readInt();
                    for (int j = 0; j < linkCount; j++) {
                        ModelData.IKLink link = new ModelData.IKLink();
                        link.boneIndex = reader.readBoneIndex();
                        link.hasLimit = reader.readByte() != 0;
                        if (link.hasLimit) {
                            link.limitMinX = reader.readFloat();
                            float minY = reader.readFloat();
                            float minZ = reader.readFloat();
                            link.limitMaxX = reader.readFloat();
                            float maxY = reader.readFloat();
                            float maxZ = reader.readFloat();
                            // Y,Z鬮ｴ繝ｻ・ｽ・ｸ髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢ (髯晢ｽｾ繝ｻ・ｦ髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ驕ｶ鬘假ｽｲ讓贋ｾ｡髫ｰ繝ｻ霍昴・・ｳ繝ｻ・ｻ): min/max驛｢・ｧ郢ｧ繝ｻ繝ｻ驛｢・ｧ隴ｴ・ｧ陝蟶ｷ・ｸ・ｺ郢晢ｽｻ                            link.limitMinY = -maxY;
                            link.limitMaxY = -minY;
                            link.limitMinZ = -maxZ;
                            link.limitMaxZ = -minZ;
                        }
                        ik.links.add(link);
                    }
                    bone.ikData = ik;
                }

                model.bones.add(bone);
            }

            // ---- 驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譏ｴ繝ｻ----
            int morphCount = reader.readInt();
            for (int i = 0; i < morphCount; i++) {
                ModelData.Morph morph = new ModelData.Morph();
                morph.name = reader.readText();
                morph.nameEn = reader.readText();
                morph.panel = reader.readByte();
                morph.type = reader.readByte();

                int offsetCount = reader.readInt();

                if (morph.type == 1) {
                    for (int j = 0; j < offsetCount; j++) {
                        ModelData.MorphOffset offset = new ModelData.MorphOffset();
                        offset.vertexIndex = reader.readVertexIndex();
                        offset.offsetX = reader.readFloat();
                        offset.offsetY = reader.readFloat();
                        offset.offsetZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                        morph.offsets.add(offset);
                    }
                } else {
                    // 驍ｵ・ｺ隴擾ｽｴ郢晢ｽｻ髣皮判縺倡ｹ晢ｽｻ驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譎・ｽｼ譁絶蔓驛｢・ｧ繝ｻ・､驛｢譎丞ｹｲ繝ｻ蝣､・ｹ譏懶ｽｻ・｣郢晢ｽｻ驛｢・ｧ繝ｻ・ｹ
                    readMorphData(reader, morph, morph.type, offsetCount);
                }

                model.morphs.add(morph);
            }

            // ---- 鬮ｯ・ｦ繝ｻ・ｨ鬩穂ｼ夲ｽｽ・ｺ髫ｴ・ｫ繝ｻ・ｰ ----
            if (reader.buf.remaining() > 4) {
                int frameCount = reader.readInt();
                for (int i = 0; i < frameCount; i++) {
                    reader.readText(); // 髯ｷ・ｷ隶朱｡披・
                    reader.readText(); // 髯ｷ・ｷ隶朱｡披・(EN)
                    reader.readByte(); // specialFlag
                    int elementCount = reader.readInt();
                    for (int j = 0; j < elementCount; j++) {
                        int elementType = reader.readByte();
                        if (elementType == 0) {
                            reader.readBoneIndex();
                        } else {
                            reader.readMorphIndex();
                        }
                    }
                }
            }

            // ---- 髯ｷ螟ｧ・ｸ謇假ｽｽ・ｽ郢晢ｽｻ----
            if (reader.buf.remaining() > 4) {
                int rigidCount = reader.readInt();
                for (int i = 0; i < rigidCount; i++) {
                    ModelData.RigidBody rb = new ModelData.RigidBody();
                    rb.name = reader.readText();
                    reader.readText();
                    rb.boneIndex = reader.readBoneIndex();
                    rb.group = reader.readByte();
                    rb.collisionGroup = reader.readShort() & 0xFFFF;
                    rb.shapeType = reader.readByte();
                    rb.sizeX = reader.readFloat();
                    rb.sizeY = reader.readFloat();
                    rb.sizeZ = reader.readFloat();
                    rb.posX = reader.readFloat();
                    rb.posY = reader.readFloat();
                    rb.posZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    rb.rotX = reader.readFloat();
                    rb.rotY = -reader.readFloat(); // Y髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    rb.rotZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    rb.mass = reader.readFloat();
                    rb.linearDamping = reader.readFloat();
                    rb.angularDamping = reader.readFloat();
                    rb.restitution = reader.readFloat();
                    rb.friction = reader.readFloat();
                    rb.physicsMode = reader.readByte();
                    model.rigidBodies.add(rb);
                }
            }

            // ---- Joint ----
            if (reader.buf.remaining() > 4) {
                int jointCount = reader.readInt();
                for (int i = 0; i < jointCount; i++) {
                    ModelData.Joint jt = new ModelData.Joint();
                    jt.name = reader.readText();
                    reader.readText();
                    jt.type = reader.readByte();
                    jt.rigidBodyIndexA = reader.readRigidIndex();
                    jt.rigidBodyIndexB = reader.readRigidIndex();
                    jt.posX = reader.readFloat();
                    jt.posY = reader.readFloat();
                    jt.posZ = -reader.readFloat();
                    jt.rotX = reader.readFloat();
                    jt.rotY = -reader.readFloat();
                    jt.rotZ = -reader.readFloat();
                    jt.posLowerX = reader.readFloat();
                    jt.posLowerY = reader.readFloat();
                    jt.posLowerZ = reader.readFloat();
                    jt.posUpperX = reader.readFloat();
                    jt.posUpperY = reader.readFloat();
                    jt.posUpperZ = reader.readFloat();
                    jt.rotLowerX = reader.readFloat();
                    jt.rotLowerY = reader.readFloat();
                    jt.rotLowerZ = reader.readFloat();
                    jt.rotUpperX = reader.readFloat();
                    jt.rotUpperY = reader.readFloat();
                    jt.rotUpperZ = reader.readFloat();
                    jt.springPosX = reader.readFloat();
                    jt.springPosY = reader.readFloat();
                    jt.springPosZ = reader.readFloat();
                    jt.springRotX = reader.readFloat();
                    jt.springRotY = reader.readFloat();
                    jt.springRotZ = reader.readFloat();
                    model.joints.add(jt);
                }
            }

            model.hasSkeleton = !model.bones.isEmpty();
            model.isValid = true;

            CustomModelMod.LOGGER.info("PMX驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ・取刮・ｹ・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・ｾ驍ｵ・ｺ陷会ｽｱ隨ｳ繝ｻ {} [{}] (鬯ｯ繝ｻ・臥ｸｺ繝ｻ {}, 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ: {}, 驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譏ｴ繝ｻ {}, 髯ｷ螟ｧ・ｸ謇假ｽｽ・ｽ郢晢ｽｻ {}, Joint: {})",
                    file.getName(), model.modelName, vertexCount, model.bones.size(), model.morphs.size(),
                    model.rigidBodies.size(), model.joints.size());

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("PMX驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ・取刮・ｸ・ｺ繝ｻ・ｮ鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・ｫ髯樊ｻゑｽｽ・ｱ髫ｰ・ｨ郢晢ｽｻ {}", file.getName(), e);
            model.isValid = false;
        }

        return model;
    }

    // ===================================================================
    // 驛｢譎渉・･郢晢ｽ｣驛｢謨鳴驛｢譎｢・ｽ・ｼ鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ
    // ===================================================================

    private static void readHeader(PmxReader reader) throws IOException {
        // 驛｢譎・ｽｧ・ｭ邵ｺ螟ゑｽｹ譏ｴ繝ｻ邵ｺ繝ｻ"PMX " (4驛｢譎√・邵ｺ繝ｻ・ｹ譏ｴ繝ｻ
        byte[] magic = reader.readBytes(4);
        if (magic[0] != 'P' || magic[1] != 'M' || magic[2] != 'X' || magic[3] != ' ') {
            throw new IOException("髴取ｻゑｽｽ・｡髯ｷ莨夲ｽｽ・ｹ驍ｵ・ｺ繝ｻ・ｪPMX驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ (驛｢譎・ｽｧ・ｭ邵ｺ螟ゑｽｹ譏ｴ繝ｻ邵ｺ鬘悟初陜｣・ｺ繝ｻ・ｸ・つ鬮｢・ｾ繝ｻ・ｴ)");
        }

        // 驛｢譎√・郢晢ｽｻ驛｢・ｧ繝ｻ・ｸ驛｢譎｢・ｽ・ｧ驛｢譎｢・ｽ・ｳ
        float version = reader.readFloat();
        if (version < 2.0f || version > 2.1f) {
            CustomModelMod.LOGGER.warn("PMX 驛｢譎√・郢晢ｽｻ驛｢・ｧ繝ｻ・ｸ驛｢譎｢・ｽ・ｧ驛｢譎｢・ｽ・ｳ {} (2.0/2.1髣比ｼ夲ｽｽ・･髯樊ｻ薙§郢晢ｽｻ髫ｴ蟷｢・ｽ・ｪ髫ｶﾂ隲帙・・ｽ・ｨ繝ｻ・ｼ)", version);
        }

        // 驛｢・ｧ繝ｻ・ｰ驛｢譎｢・ｽ・ｭ驛｢譎｢・ｽ・ｼ驛｢譎√・・取辨蝮弱・・ｭ髯橸ｽｳ郢晢ｽｻ(8驛｢譎√・邵ｺ繝ｻ・ｹ譏ｴ繝ｻ
        int globalCount = reader.readByte();
        byte[] globals = reader.readBytes(globalCount);

        reader.textEncoding = globals[0];   // 0=UTF-16LE, 1=UTF-8
        reader.additionalUVCount = globals[1];
        reader.vertexIndexSize = globals[2];  // 1, 2, or 4
        reader.textureIndexSize = globals[3];
        reader.materialIndexSize = globals[4];
        reader.boneIndexSize = globals[5];
        reader.morphIndexSize = globals[6];
        reader.rigidIndexSize = globals[7];
    }

    // ===================================================================
    // 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｦ驛｢・ｧ繝ｻ・ｧ驛｢・ｧ繝ｻ・､驛｢譎槭Γ繝ｻ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ
    // ===================================================================

    private static int readBoneWeight(PmxReader reader, int vertexIdx,
                                        int[] boneIndices, float[] boneWeights,
                                        int vertexCount, float[] sdefC, float[] sdefR0, float[] sdefR1) throws IOException {
        int weightType = reader.readByte();
        int bi = vertexIdx * 4;

        switch (weightType) {
            case 0: // BDEF1 驕ｯ・ｶ郢晢ｽｻ驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ1驍ｵ・ｺ繝ｻ・､, 驛｢・ｧ繝ｻ・ｦ驛｢・ｧ繝ｻ・ｧ驛｢・ｧ繝ｻ・､驛｢譏ｴ繝ｻ.0
                boneIndices[bi] = reader.readBoneIndex();
                boneWeights[bi] = 1.0f;
                boneIndices[bi + 1] = 0; boneWeights[bi + 1] = 0;
                boneIndices[bi + 2] = 0; boneWeights[bi + 2] = 0;
                boneIndices[bi + 3] = 0; boneWeights[bi + 3] = 0;
                break;

            case 1: // BDEF2 驕ｯ・ｶ郢晢ｽｻ驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ2驍ｵ・ｺ繝ｻ・､
                boneIndices[bi] = reader.readBoneIndex();
                boneIndices[bi + 1] = reader.readBoneIndex();
                boneWeights[bi] = reader.readFloat();
                boneWeights[bi + 1] = 1.0f - boneWeights[bi];
                boneIndices[bi + 2] = 0; boneWeights[bi + 2] = 0;
                boneIndices[bi + 3] = 0; boneWeights[bi + 3] = 0;
                break;

            case 2: // BDEF4 驕ｯ・ｶ郢晢ｽｻ驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ4驍ｵ・ｺ繝ｻ・､
                boneIndices[bi]     = reader.readBoneIndex();
                boneIndices[bi + 1] = reader.readBoneIndex();
                boneIndices[bi + 2] = reader.readBoneIndex();
                boneIndices[bi + 3] = reader.readBoneIndex();
                boneWeights[bi]     = reader.readFloat();
                boneWeights[bi + 1] = reader.readFloat();
                boneWeights[bi + 2] = reader.readFloat();
                boneWeights[bi + 3] = reader.readFloat();
                break;

            case 3: // SDEF 驕ｯ・ｶ郢晢ｽｻ鬨ｾ繝ｻ繝ｻ隰ｫ繝ｻ譽碑ｿ壼遜・ｽ・ｽ繝ｻ・｢
                boneIndices[bi] = reader.readBoneIndex();
                boneIndices[bi + 1] = reader.readBoneIndex();
                boneWeights[bi] = reader.readFloat();
                boneWeights[bi + 1] = 1.0f - boneWeights[bi];
                // SDEF鬨ｾ蛹・ｽｽ・ｨ驛｢譏懶ｽｻ・｣・主ｸｷ・ｹ譎｢・ｽ・｡驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｿ (C, R0, R1)
                float cx = reader.readFloat(), cy = reader.readFloat(), cz = -reader.readFloat();
                float r0x = reader.readFloat(), r0y = reader.readFloat(), r0z = -reader.readFloat();
                float r1x = reader.readFloat(), r1y = reader.readFloat(), r1z = -reader.readFloat();
                // 驛｢譏ｴ繝ｻ郢晢ｽｻ驛｢・ｧ繝ｻ・ｿ鬯ｩ貊難ｽｦ鄙ｫ繝ｻ驍ｵ・ｺ隶呵ｶ｣・ｽ・｢繝ｻ・ｺ髣厄ｽｫ隴弱・・ｽ・ｸ陋ｹ・ｻ遶擾ｽｩ驍ｵ・ｺ繝ｻ・ｮ髯懶ｽ｣繝ｻ・ｴ髯ｷ・ｷ陋ｹ・ｻ郢晢ｽｻ驍ｵ・ｺ繝ｻ・ｿ髫ｴ・ｬ繝ｻ・ｼ鬩堺ｸ翫・(髯具ｽｻ隴惹ｸ橸ｽｱ骰具ｽｸ・ｺ繝ｻ・ｯ鬯ｩ貊難ｽｦ鄙ｫ繝ｻ驍ｵ・ｺ隴ｴ・ｧ隰費ｽｴ鬩墓慣・ｽ・ｺ髣厄ｽｫ郢晢ｽｻ
                if (sdefC != null) {
                    int si = vertexIdx * 3;
                    sdefC[si]=cx; sdefC[si+1]=cy; sdefC[si+2]=cz;
                    sdefR0[si]=r0x; sdefR0[si+1]=r0y; sdefR0[si+2]=r0z;
                    sdefR1[si]=r1x; sdefR1[si+1]=r1y; sdefR1[si+2]=r1z;
                }
                boneIndices[bi + 2] = 0; boneWeights[bi + 2] = 0;
                boneIndices[bi + 3] = 0; boneWeights[bi + 3] = 0;
                break;

            case 4: // QDEF 驕ｯ・ｶ郢晢ｽｻ驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｩ驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｿ驛｢譏懶ｽｹ譏ｴ窶ｲ驛｢譎｢・ｽ・ｳ髯樊ｺｽ逕･繝ｻ・ｽ繝ｻ・｢ (BDEF4驍ｵ・ｺ繝ｻ・ｨ驍ｵ・ｺ陷会ｽｱ遯ｶ・ｻ鬮ｫ・ｱ繝ｻ・ｭ驛｢・ｧ・つ)
                boneIndices[bi]     = reader.readBoneIndex();
                boneIndices[bi + 1] = reader.readBoneIndex();
                boneIndices[bi + 2] = reader.readBoneIndex();
                boneIndices[bi + 3] = reader.readBoneIndex();
                boneWeights[bi]     = reader.readFloat();
                boneWeights[bi + 1] = reader.readFloat();
                boneWeights[bi + 2] = reader.readFloat();
                boneWeights[bi + 3] = reader.readFloat();
                break;

            default:
                throw new IOException("髣包ｽｳ髢ｧ・ｴ郢晢ｽｻ驍ｵ・ｺ繝ｻ・ｪ驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｦ驛｢・ｧ繝ｻ・ｧ驛｢・ｧ繝ｻ・､驛｢譎冗樟邵ｺ・｡驛｢・ｧ繝ｻ・､驛｢譏ｴ繝ｻ " + weightType);
        }
        return weightType;
    }

    // ===================================================================
    // 驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譎・ｽｼ譁石咎Δ譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｿ驛｢・ｧ繝ｻ・ｹ驛｢・ｧ繝ｻ・ｭ驛｢譏ｴ繝ｻ郢晢ｽｻ
    // ===================================================================

    private static void readMorphData(PmxReader reader, ModelData.Morph morph, int type, int count) throws IOException {
        for (int i = 0; i < count; i++) {
            switch (type) {
                case 0: {
                    ModelData.GroupMorphOffset g = new ModelData.GroupMorphOffset();
                    g.morphIndex = reader.readMorphIndex();
                    g.ratio = reader.readFloat();
                    morph.groupMorphOffsets.add(g);
                    break;
                }
                case 2: { // 驛｢譎・鯵郢晢ｽｻ驛｢譎｢・ｽ・ｳ
                    ModelData.BoneMorphOffset bm = new ModelData.BoneMorphOffset();
                    bm.boneIndex = reader.readBoneIndex();
                    bm.posX = reader.readFloat();
                    bm.posY = reader.readFloat();
                    bm.posZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    bm.rotX = reader.readFloat();
                    bm.rotY = -reader.readFloat(); // Y髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    bm.rotZ = -reader.readFloat(); // Z髯ｷ・ｿ陝雜｣・ｽ・ｻ繝ｻ・｢
                    bm.rotW = reader.readFloat();
                    morph.boneMorphOffsets.add(bm);
                    break;
                }
                case 3: case 4: case 5: case 6: case 7: { // UV
                    ModelData.UVMorphOffset uvm = new ModelData.UVMorphOffset();
                    uvm.vertexIndex = reader.readVertexIndex();
                    uvm.u = reader.readFloat();
                    uvm.v = reader.readFloat();
                    uvm.x = reader.readFloat();
                    uvm.y = reader.readFloat();
                    morph.uvMorphOffsets.add(uvm);
                    break;
                }
                case 8: { // 驛｢譎・ｽｧ・ｭ郢晢ｽｦ驛｢譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｫ
                    ModelData.MaterialMorphOffset mm = new ModelData.MaterialMorphOffset();
                    mm.materialIndex = reader.readMaterialIndex();
                    mm.operation = reader.readByte();
                    mm.diffR = reader.readFloat(); mm.diffG = reader.readFloat();
                    mm.diffB = reader.readFloat(); mm.diffA = reader.readFloat();
                    mm.specR = reader.readFloat(); mm.specG = reader.readFloat();
                    mm.specB = reader.readFloat(); mm.specPower = reader.readFloat();
                    mm.ambR = reader.readFloat(); mm.ambG = reader.readFloat(); mm.ambB = reader.readFloat();
                    mm.edgeR = reader.readFloat(); mm.edgeG = reader.readFloat();
                    mm.edgeB = reader.readFloat(); mm.edgeA = reader.readFloat();
                    mm.edgeSize = reader.readFloat();
                    mm.texR = reader.readFloat(); mm.texG = reader.readFloat();
                    mm.texB = reader.readFloat(); mm.texA = reader.readFloat();
                    mm.sphR = reader.readFloat(); mm.sphG = reader.readFloat();
                    mm.sphB = reader.readFloat(); mm.sphA = reader.readFloat();
                    mm.toonR = reader.readFloat(); mm.toonG = reader.readFloat();
                    mm.toonB = reader.readFloat(); mm.toonA = reader.readFloat();
                    morph.materialMorphOffsets.add(mm);
                    break;
                }
                default:
                    CustomModelMod.LOGGER.warn("髣包ｽｳ髢ｧ・ｴ郢晢ｽｻ驍ｵ・ｺ繝ｻ・ｪ驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譎・ｽｼ譁絶蔓驛｢・ｧ繝ｻ・､驛｢譏ｴ繝ｻ {} (驛｢・ｧ繝ｻ・ｹ驛｢・ｧ繝ｻ・ｭ驛｢譏ｴ繝ｻ郢晢ｽｻ髣包ｽｳ陝蠑ｱ繝ｻ驍ｵ・ｺ繝ｻ・ｮ髯ｷ・ｿ繝ｻ・ｯ鬮｢・ｭ繝ｻ・ｽ髫ｲ・､繝ｻ・ｧ驍ｵ・ｺ郢ｧ繝ｻ・ｽ繝ｻ", type);
                    return; // 髯橸ｽｳ霑壼生繝ｻ驍ｵ・ｺ繝ｻ・ｫ髣包ｽｳ繝ｻ・ｭ髫ｴ繝ｻ・ｽ・ｭ
            }
        }
    }

    // ===================================================================
    // PMX驛｢譎√・邵ｺ繝ｻ・ｹ譎会ｽｿ・ｫ・取㏍・ｹ譎｢・ｽ・ｪ驛｢譎｢・ｽ・ｼ驛｢謨鳴驛｢譎｢・ｽ・ｼ
    // ===================================================================

    /**
     * PMX驍ｵ・ｺ繝ｻ・ｮ驛｢譎√・邵ｺ繝ｻ・ｹ譎会ｽｿ・ｫ・取㏍・ｹ譏ｴ繝ｻ郢晢ｽｻ驛｢・ｧ繝ｻ・ｿ驛｢・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驛｢・ｧ・つ驍ｵ・ｺ雋・∞・ｽ竏ｫ・ｸ・ｺ繝ｻ・ｮ驛｢譎渉・･・取刮・ｹ譏懶ｽｻ・｣郢晢ｽｻ驛｢・ｧ繝ｻ・ｯ驛｢譎｢・ｽ・ｩ驛｢・ｧ繝ｻ・ｹ驍ｵ・ｲ郢晢ｽｻ     * PMX髴大､ｲ・ｽ・ｹ髫ｴ蟶幢ｽｳ・ｨ郢晢ｽｻ髯ｷ・ｿ繝ｻ・ｯ髯樊ｺｷ・ｳ・ｨ邵ｺ遉ｼ・ｹ・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ驛｢・ｧ郢晢ｽｻ郢晢ｽｦ驛｢・ｧ繝ｻ・ｭ驛｢・ｧ繝ｻ・ｹ驛｢譎冗樟邵ｺ鬘費ｽｹ譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｳ驛｢譎｢・ｽ・ｼ驛｢譏ｴ繝ｻ邵ｺ繝ｻ・ｹ譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｰ驍ｵ・ｺ繝ｻ・ｫ髯昴・・ｽ・ｾ髯滂ｽ｢隲帷腸ﾂ郢晢ｽｻ     */
    private static class PmxReader {
        private final ByteBuffer buf;

        // 驛｢・ｧ繝ｻ・ｰ驛｢譎｢・ｽ・ｭ驛｢譎｢・ｽ・ｼ驛｢譎√・・取辨蝮弱・・ｭ髯橸ｽｳ郢晢ｽｻ(驛｢譎渉・･郢晢ｽ｣驛｢謨鳴驛｢譎｢・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｧ髮手ｶ｣・ｽ・ｺ驍ｵ・ｺ繝ｻ・ｾ驛｢・ｧ郢晢ｽｻ
        int textEncoding = 0;      // 0=UTF-16LE, 1=UTF-8
        int additionalUVCount = 0;
        int vertexIndexSize = 4;
        int textureIndexSize = 2;
        int materialIndexSize = 2;
        int boneIndexSize = 2;
        int morphIndexSize = 2;
        int rigidIndexSize = 2;

        PmxReader(byte[] data) {
            buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        }

        byte[] readBytes(int count) {
            byte[] data = new byte[count];
            buf.get(data);
            return data;
        }

        int readByte() {
            return buf.get() & 0xFF;
        }

        int readShort() {
            return buf.getShort();
        }

        int readInt() {
            return buf.getInt();
        }

        float readFloat() {
            return buf.getFloat();
        }

        /** PMX驛｢譏ｴ繝ｻ邵ｺ蜀暦ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｴ繝ｻ(鬯ｮ貊ゑｽｽ・ｷ驍ｵ・ｺ髴域鱒繝ｻ驛｢譎｢・ｽ・ｬ驛｢譎・ｽｼ譁絶襖驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ + 驛｢・ｧ繝ｻ・ｨ驛｢譎｢・ｽ・ｳ驛｢・ｧ繝ｻ・ｳ驛｢譎｢・ｽ・ｼ驛｢譎擾ｽｳ・ｨ繝ｻ繝ｻ・ｹ・ｧ陟募ｨｯ陞ｺ髫ｴ竏壹・繝ｻ・ｭ隲､諛翫・) */
        String readText() {
            int byteLen = buf.getInt();
            if (byteLen <= 0) return "";
            byte[] data = new byte[byteLen];
            buf.get(data);
            Charset charset = (textEncoding == 0) ?
                    Charset.forName("UTF-16LE") : StandardCharsets.UTF_8;
            return new String(data, charset).trim();
        }

        /** 髯ｷ・ｿ繝ｻ・ｯ髯樊ｺｷ・ｳ・ｨ邵ｺ遉ｼ・ｹ・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ驍ｵ・ｺ繝ｻ・ｮ鬯ｯ繝ｻ・臥ｸｺ蟶ｷ・ｹ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ */
        int readVertexIndex() {
            switch (vertexIndexSize) {
                case 1: return buf.get() & 0xFF;
                case 2: return buf.getShort() & 0xFFFF;
                case 4: return buf.getInt();
                default: return buf.getInt();
            }
        }

        /** 髯ｷ・ｿ繝ｻ・ｯ髯樊ｺｷ・ｳ・ｨ邵ｺ遉ｼ・ｹ・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ驍ｵ・ｺ繝ｻ・ｮ驛｢譏ｴ繝ｻ邵ｺ驢搾ｽｹ・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｹ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ */
        int readTextureIndex() {
            return readSizedIndex(textureIndexSize);
        }

        int readBoneIndex() {
            return readSizedIndex(boneIndexSize);
        }

        int readMorphIndex() {
            return readSizedIndex(morphIndexSize);
        }

        int readMaterialIndex() {
            return readSizedIndex(materialIndexSize);
        }

        int readRigidIndex() {
            return readSizedIndex(rigidIndexSize);
        }

        /** 髯ｷ・ｿ繝ｻ・ｯ髯樊ｺｷ・ｳ・ｨ邵ｺ遉ｼ・ｹ・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ驍ｵ・ｺ繝ｻ・ｮ驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽ｣驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ (鬮ｫ・ｨ繝ｻ・ｦ髯ｷ・ｿ繝ｻ・ｷ髣皮甥ﾂ・･遯ｶ・ｳ) */
        private int readSizedIndex(int size) {
            switch (size) {
                case 1: return buf.get();
                case 2: return buf.getShort();
                case 4: return buf.getInt();
                default: return buf.getInt();
            }
        }
    }
}
