package hiragi_sayono.custommodelmod.model.gltf;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.model.ModelData;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * glTF / GLB驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驛｢譎｢・ｽ・ｭ驛｢譎｢・ｽ・ｼ驛｢謨鳴驛｢譎｢・ｽ・ｼ
 * =========================
 * glTF 2.0 髯溷私・ｽ・｢髯溽ｬｬ蠕励・・ｿ繝ｻ・ｽE3D驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ驍ｵ・ｲ繝ｻﾂodelData 驍ｵ・ｺ繝ｻ・ｫ髯樊ｺｽ蛻､鬩ｪ・､驍ｵ・ｺ陷ｷ・ｶ繝ｻ迢暦ｽｸ・ｲ郢晢ｽｻ *
 * 髫ｨ繝ｻ・｣・ｰ 髯昴・・ｽ・ｾ髯滂ｽ｢隲幢ｽｷ繝ｻ・ｽ繝ｻ・｢髯滉ｻ｣繝ｻ
 *   - .gltf (JSON + 髯樊ｺｷ・､諷壹・.bin 驛｢譎√・郢晢ｽ｣驛｢譎・ｽｼ譁撰ｼ・
 *   - .glb  (驛｢譎√・邵ｺ繝ｻ・ｹ譎会ｽｿ・ｫ・取㊥・ｰ蜴・ｽｽ・｢髯溷床・ｸ迺ｰﾂ遶乗凵繝ｻ髣包ｽｳ・つ驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ)
 *
 * 髫ｨ繝ｻ・｣・ｰ 髯昴・・ｽ・ｾ髯滂ｽ｢隲帷ｿｫﾎ咎Δ譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｿ:
 *   - POSITION (鬯ｯ繝ｻ・臥ｸｺ蟷・｣ｰ雜｣・ｽ・ｧ髫ｶ阮吶・
 *   - TEXCOORD_0 (驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｰ雜｣・ｽ・ｧ髫ｶ阮吶・
 *   - NORMAL (髮主｢薙・繝ｻ・ｷ郢晢ｽｻ
 *   - indices (驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｳ驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ繝ｻ・ｯ驛｢・ｧ繝ｻ・ｹ)
 *
 * 髫ｨ繝ｻ・｣・ｰ 鬯ｮ・ｱ隶抵ｽｫ繝ｻ・ｯ繝ｻ・ｾ髯滂ｽ｢郢晢ｽｻ(髯昴・繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ髫ｲ・｡繝ｻ・｡髯滓汚・ｽ・ｵ):
 *   - 驛｢・ｧ繝ｻ・｢驛｢譏懶ｽｹ譁滄豪・ｹ譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｷ驛｢譎｢・ｽ・ｧ驛｢譎｢・ｽ・ｳ (鬯ｯ・ｪ繝ｻ・ｨ髫ｴ・ｬ繝ｻ・ｼ驛｢譎｢・ｽ・ｻ驛｢・ｧ繝ｻ・ｭ驛｢譎｢・ｽ・ｼ驛｢譎・ｽｼ驥・ｨ抵ｽｹ譎｢・ｽ・ｼ驛｢譎｢・｣・ｰ)
 *   - 驛｢譎｢・ｽ・｢驛｢譎｢・ｽ・ｼ驛｢譎・ｽｼ譁絶蔓驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｲ驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ
 *   - 鬮ｫ髦ｪ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・弱・驛｢譎・ｽｧ・ｭ郢晢ｽｦ驛｢譎｢・ｽ・ｪ驛｢・ｧ繝ｻ・｢驛｢譎｢・ｽ・ｫ
 *
 * 髮主桁・ｽ・ｨ髫ｲ・｢郢晢ｽｻ 髣懈瑳蜑後・・ｭ陋滂ｽ･・主ｸｷ・ｹ・ｧ繝ｻ・､驛｢譎・§・主ｸｷ・ｹ譎｢・ｽ・ｪ驍ｵ・ｺ繝ｻ・ｪ驍ｵ・ｺ隴会ｽｦ繝ｻ・ｿ繝ｻ・ｽE鬮ｴ繝ｻ・ｽ・ｽ鬯ｩ・･闕ｳ讖ｸ・ｽ・ｮ雋・ｽｯ繝ｻ・｣郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驍ｵ・ｺ陷ｷ・ｶ・つ郢晢ｽｻ * JSON驛｢譎・ｱ壹・・ｿ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｵ驛｢譎｢・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｯ髫ｴ蟠｢ﾂ髯昴・豐∬恆讓抵ｽｸ・ｺ繝ｻ・ｮ鬮｢・ｾ繝ｻ・ｪ髯ｷ隨ｬ・ｦ螂・ｽｽ・ｮ雋・ｽｯ繝ｻ・｣郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ髣厄ｽｴ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・｣驍ｵ・ｺ繝ｻ・ｦ驍ｵ・ｺ郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驍ｵ・ｺ陷ｷ・ｶ・つ郢晢ｽｻ * 髫ｴ蟷｢・ｽ・ｬ髫ｴ・ｬ繝ｻ・ｼ鬨ｾ・ｧ郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ髯懶ｽ｣繝ｻ・ｴ髯ｷ・ｷ髣鯉ｽｨ繝ｻ・ｿ繝ｻ・ｽE JglTF 驛｢譎｢・ｽ・ｩ驛｢・ｧ繝ｻ・､驛｢譎・§・主ｸｷ・ｹ譎｢・ｽ・ｪ驍ｵ・ｺ繝ｻ・ｮ髣厄ｽｴ繝ｻ・ｿ鬨ｾ蛹・ｽｽ・ｨ驛｢・ｧ陷ｻ驛・・ｳ髯槭ｑ・ｽ・ｨ驍ｵ・ｲ郢晢ｽｻ */
public class GltfLoader {

    /**
     * glTF/GLB驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驛｢・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驛｢・ｧ髦ｮ蜷ｶﾂ繝ｻModelData 驛｢・ｧ陞ｳ螟ｲ・ｽ・ｿ隴∫ｵｶ繝ｻ
     */
    public static ModelData load(File file) {
        ModelData modelData = new ModelData();
        modelData.sourcePath = file.getAbsolutePath();

        try {
            String fileName = file.getName().toLowerCase();

            if (fileName.endsWith(".glb") || fileName.endsWith(".vrm")) {
                loadGlb(file, modelData);
            } else if (fileName.endsWith(".gltf")) {
                loadGltf(file, modelData);
            } else {
                CustomModelMod.LOGGER.error("髫ｴ蟷｢・ｽ・ｪ髯昴・・ｽ・ｾ髯滂ｽ｢隲幢ｽｶ繝ｻ・ｿ繝ｻ・ｽE驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ髯溷私・ｽ・｢髯滉ｻ｣繝ｻ {}", fileName);
                return modelData;
            }

            modelData.isValid = true;
            CustomModelMod.LOGGER.info("glTF驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ陞ｳ螟ｲ・ｽ・ｪ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・ｾ驍ｵ・ｺ陷会ｽｱ隨ｳ繝ｻ {} (鬯ｯ繝ｻ・臥ｸｺ繝ｻ {}, 髣包ｽｳ髣・ｽｽ繝ｻ・ｧ髮区ｩｸ・ｽ・ｽ繝ｻ・｢: {})",
                    file.getName(), modelData.getTotalVertexCount(), modelData.getTotalTriangleCount());

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("glTF驛｢譎｢・ｽ・｢驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驍ｵ・ｺ繝ｻ・ｮ鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ驍ｵ・ｺ繝ｻ・ｫ髯樊ｻゑｽｽ・ｱ髫ｰ・ｨ郢晢ｽｻ {}", file.getName(), e);
            modelData.isValid = false;
        }

        return modelData;
    }

    // =========================================================================
    // GLB驛｢譎√・邵ｺ繝ｻ・ｹ譎会ｽｿ・ｫ・取㊥・ｰ蜴・ｽｽ・｢髯溽ｬｬ蠕励・・ｿ繝ｻ・ｽE鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ
    // =========================================================================

    private static void loadGlb(File file, ModelData modelData) throws IOException {
        byte[] fileBytes = readAllBytes(file);
        ByteBuffer buffer = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN);

        // GLB驛｢譎渉・･郢晢ｽ｣驛｢謨鳴驛｢譎｢・ｽ・ｼ (12驛｢譎√・邵ｺ繝ｻ・ｹ譏ｴ繝ｻ
        int magic = buffer.getInt();        // 0x46546C67 = "glTF"
        int version = buffer.getInt();      // 2
        int totalLength = buffer.getInt();  // 驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ髯ｷ闌ｨ・ｽ・ｨ髣厄ｽｴ髦ｮ蜷ｶ・驛｢・ｧ繝ｻ・､驛｢・ｧ繝ｻ・ｺ

        if (magic != 0x46546C67) {
            throw new IOException("髴取ｻゑｽｽ・｡髯ｷ莨夲ｽｽ・ｹ驍ｵ・ｺ繝ｻ・ｪGLB驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ (驛｢譎・ｽｧ・ｭ邵ｺ螟ゑｽｹ譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譎会ｽｿ・ｫ・趣ｽｦ驛｢譎・・繝ｻ・ｿ繝ｻ・ｽE髣包ｽｳ陜｣・ｺ繝ｻ・ｸ・つ鬮｢・ｾ繝ｻ・ｴ)");
        }
        if (version != 2) {
            throw new IOException("GLB version 2 驍ｵ・ｺ繝ｻ・ｮ驍ｵ・ｺ繝ｻ・ｿ髯昴・・ｽ・ｾ髯滂ｽ｢郢晢ｽｻ(髫ｶﾂ隲幢ｽｶ繝ｻ・ｿ繝ｻ・ｽE: " + version + ")");
        }

        // Chunk 0: JSON
        int jsonChunkLength = buffer.getInt();
        int jsonChunkType = buffer.getInt();  // 0x4E4F534A = "JSON"
        byte[] jsonBytes = new byte[jsonChunkLength];
        buffer.get(jsonBytes);
        String jsonString = new String(jsonBytes, StandardCharsets.UTF_8);

        // Chunk 1: BIN驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｿ (驛｢・ｧ繝ｻ・ｪ驛｢譎丞ｹｲ邵ｺ蜥擾ｽｹ譎｢・ｽ・ｧ驛｢譎｢・ｽ・ｳ)
        byte[] binData = null;
        if (buffer.remaining() >= 8) {
            int binChunkLength = buffer.getInt();
            int binChunkType = buffer.getInt();  // 0x004E4942 = "BIN"
            binData = new byte[binChunkLength];
            buffer.get(binData);
        }

        // JSON驛｢・ｧ陋幢ｽｵ郢晢ｽｱ驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｹ驍ｵ・ｺ陷会ｽｱ遯ｶ・ｻ驛｢譎｢・ｽ・｡驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譎｢・ｽ・･驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｿ驛｢・ｧ陷ｻ蝓滂ｽｭ讌｢諤弱・・ｺ
        parseGltfJson(jsonString, binData, file.getParentFile(), modelData);
    }

    // =========================================================================
    // glTF JSON髯溷私・ｽ・｢髯溽ｬｬ蠕励・・ｿ繝ｻ・ｽE鬮ｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ
    // =========================================================================

    private static void loadGltf(File file, ModelData modelData) throws IOException {
        String jsonString = readFileAsString(file);

        // .bin驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驍ｵ・ｺ繝ｻ・ｯ髯ｷ・ｷ陟募ｾ湖咎Δ・ｧ繝ｻ・｣驛｢譎｢・ｽ・ｬ驛｢・ｧ繝ｻ・ｯ驛｢譎冗樟・取㏍・ｸ・ｺ闕ｵ譎｢・ｽ陋ｾ蝮｡繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驛｢・ｧ・つ
        parseGltfJson(jsonString, null, file.getParentFile(), modelData);
    }

    // =========================================================================
    // glTF JSON 驛｢譎・ｱ壹・・ｿ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｹ (鬩阪・・ｽ・｡髫ｴ蜀猟ｧ繝ｻ・ｮ雋・ｽｯ繝ｻ・｣郢晢ｽｻ
    // =========================================================================

    /**
     * glTF JSON驛｢・ｧ陞ｳ螟ｲ・ｽ・ｧ繝ｻ・｣髫ｴ・ｫ髣企ｯ会ｽｼ・ｰ驍ｵ・ｺ繝ｻ・ｦ驛｢譎｢・ｽ・｡驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譎｢・ｽ・･驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｿ驛｢・ｧ陷ｻ蝓滂ｽｭ讌｢諤弱・・ｺ驍ｵ・ｺ陷ｷ・ｶ繝ｻ繝ｻ     *
     * 髮主桁・ｽ・ｨ髫ｲ・｢郢晢ｽｻ 驍ｵ・ｺ髦ｮ蜻ｻ・ｽ讙趣ｽｸ・ｺ繝ｻ・ｯ髫ｴ蟠｢ﾂ髯昴・豐∬恆讓抵ｽｸ・ｺ繝ｻ・ｮJSON驛｢譎・ｱ壹・・ｿ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｵ驛｢譎｢・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｧ驍ｵ・ｺ陷ｷ・ｶ・つ郢晢ｽｻ     * 鬮ｫ髦ｪ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驍ｵ・ｺ繝ｻ・ｪglTF驛｢譎・ｽｼ譁撰ｼ憺Δ・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驍ｵ・ｺ繝ｻ・ｫ驍ｵ・ｺ繝ｻ・ｯ JglTF 驛｢譎｢・ｽ・ｩ驛｢・ｧ繝ｻ・､驛｢譎・§・主ｸｷ・ｹ譎｢・ｽ・ｪ髴大､願か繝ｻ・ｿ繝ｻ・ｽE GltfLoaderAdvanced 驛｢・ｧ陷代・・ｽ・ｽ繝ｻ・ｿ鬨ｾ蛹・ｽｽ・ｨ驍ｵ・ｺ陷会ｽｱ遯ｶ・ｻ驍ｵ・ｺ闕ｳ蟯ｩ蜻ｳ驍ｵ・ｺ髴郁ｲｻ・ｼ讓抵ｽｸ・ｲ郢晢ｽｻ     */
        private static void parseGltfJson(String json, byte[] embeddedBin, File baseDir, ModelData modelData)
            throws IOException {
        List<byte[]> buffers = extractBuffers(json, embeddedBin, baseDir);
        List<BufferView> bufferViews = extractBufferViews(json);
        List<Accessor> accessors = extractAccessors(json);

        extractMeshes(json, accessors, bufferViews, buffers, modelData);
        extractTextures(json, bufferViews, buffers, baseDir, modelData);
    }

    // ---- 髯ｷﾂ郢晢ｽｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｿ髫ｶ蝣､豢ｸ・つ繝ｻ・ｰ ----

    private static class BufferView {
        int buffer;
        int byteOffset;
        int byteLength;
        int byteStride;
    }

    private static class Accessor {
        int bufferView;
        int byteOffset;
        int componentType;  // 5120=BYTE, 5121=UBYTE, 5122=SHORT, 5123=USHORT, 5125=UINT, 5126=FLOAT
        int count;
        String type;        // "SCALAR", "VEC2", "VEC3", "VEC4", "MAT4"
    }

    // ---- JSON髯区ｻゑｽｽ・､驍ｵ・ｺ繝ｻ・ｮ髫ｰ螟ｲ・ｽ・ｽ髯ｷ繝ｻ・ｽ・ｺ驛｢譎渉・･・取刮・ｹ譎・ｱ壹・・ｿ繝ｻ・ｽE (髮弱・・ｽ・｣鬮ｫ蜍溯㊥繝ｻ・｡繝ｻ・ｨ髴托ｽｴ繝ｻ・ｾ驛｢譎城●繝ｻ・ｿ繝ｻ・ｽE驛｢・ｧ繝ｻ・ｹ驍ｵ・ｺ繝ｻ・ｮ鬩阪・・ｽ・｡髫ｴ蜑ｰ萓ｭ郢晢ｽｱ驛｢譎｢・ｽ・ｼ驛｢・ｧ繝ｻ・ｵ驛｢譎｢・ｽ・ｼ) ----

    private static String extractJsonArray(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return "[]";

        int start = json.indexOf('[', idx);
        if (start < 0) return "[]";

        // 髯昴・・ｽ・ｾ髯滂ｽ｢隲帛ｲｩ繝ｻ驛｢・ｧ郢晢ｽｻ']' 驛｢・ｧ陞ｳ螟ｲ・ｽ・ｦ闕ｵ譏ｶ蜻ｽ驍ｵ・ｺ闔会ｽ｣繝ｻ繝ｻ(驛｢譎樔ｺらｸｺ蟶ｷ・ｹ譏懶ｽｺ・･繝ｻ・ｯ繝ｻ・ｾ髯滂ｽ｢郢晢ｽｻ
        int depth = 0;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '[') depth++;
            else if (c == ']') {
                depth--;
                if (depth == 0) return json.substring(start, i + 1);
            }
        }
        return "[]";
    }

    private static List<String> splitJsonObjects(String arrayStr) {
        List<String> objects = new ArrayList<>();
        // 髯ｷ閧ｲ・｣・ｯ繝ｻ・ｰ繝ｻ・ｭ驛｢譎｢・ｽ・ｻ髫ｴ蟷｢・ｽ・ｫ髯昴・・ｽ・ｾ驍ｵ・ｺ繝ｻ・ｮ '[' ']' 驛｢・ｧ陝ｶ譎乗ｱる匚・ｴ繝ｻ・ｻ
        String inner = arrayStr.substring(1, arrayStr.length() - 1).trim();
        if (inner.isEmpty()) return objects;

        int depth = 0;
        int start = 0;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (c == '{') {
                if (depth == 0) start = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    objects.add(inner.substring(start, i + 1));
                }
            }
        }
        return objects;
    }

    private static List<String> extractStringArray(String json, String key) {
        List<String> values = new ArrayList<>();
        String arrayStr = extractJsonArray(json, key);
        if (arrayStr == null || arrayStr.length() < 2) return values;

        boolean inString = false;
        boolean escaped = false;
        StringBuilder current = new StringBuilder();
        for (int i = 1; i < arrayStr.length() - 1; i++) {
            char c = arrayStr.charAt(i);
            if (escaped) {
                current.append(c);
                escaped = false;
                continue;
            }
            if (c == '\\' && inString) {
                escaped = true;
                continue;
            }
            if (c == '"') {
                if (inString) {
                    values.add(current.toString());
                    current.setLength(0);
                }
                inString = !inString;
                continue;
            }
            if (inString) {
                current.append(c);
            }
        }
        return values;
    }

    private static int getIntValue(String json, String key, int defaultVal) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return defaultVal;

        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return defaultVal;

        StringBuilder num = new StringBuilder();
        for (int i = colonIdx + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '-' || (c >= '0' && c <= '9')) {
                num.append(c);
            } else if (num.length() > 0) {
                break;
            }
        }
        return num.length() > 0 ? Integer.parseInt(num.toString()) : defaultVal;
    }

        private static String getStringValue(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return "";

        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return "";

        int firstQuote = json.indexOf('"', colonIdx + 1);
        if (firstQuote < 0) return "";

        int i = firstQuote + 1;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == '"') { sb.append('"'); i += 2; continue; }
                if (next == '\\') { sb.append('\\'); i += 2; continue; }
                if (next == 'n') { sb.append('\n'); i += 2; continue; }
                if (next == 't') { sb.append('\t'); i += 2; continue; }
                if (next == 'u' && i + 5 < json.length()) {
                    String hex = json.substring(i + 2, i + 6);
                    try {
                        sb.append((char) Integer.parseInt(hex, 16));
                        i += 6;
                        continue;
                    } catch (NumberFormatException ignored) {
                    }
                }
                sb.append(c);
                i++;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    private static boolean getBooleanValue(String json, String key, boolean defaultVal) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return defaultVal;
        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return defaultVal;
        String after = json.substring(colonIdx + 1).trim();
        if (after.startsWith("true")) return true;
        if (after.startsWith("false")) return false;
        return defaultVal;
    }

    private static float getFloatValue(String json, String key, float defaultVal) {
        String searchKey = "\"" + key + "\"";
        int idx = json.indexOf(searchKey);
        if (idx < 0) return defaultVal;
        int colonIdx = json.indexOf(':', idx + searchKey.length());
        if (colonIdx < 0) return defaultVal;
        StringBuilder num = new StringBuilder();
        for (int i = colonIdx + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '-' || c == '.' || (c >= '0' && c <= '9') || c == 'e' || c == 'E' || c == '+') {
                num.append(c);
            } else if (num.length() > 0) {
                break;
            } else if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                break;
            }
        }
        if (num.length() == 0) return defaultVal;
        try {
            return Float.parseFloat(num.toString());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    // ---- 驛｢譎√・郢晢ｽ｣驛｢譎・ｽｼ譁撰ｼ憺ｫｫ・ｱ繝ｻ・ｭ驍ｵ・ｺ繝ｻ・ｿ鬮ｴ雜｣・ｽ・ｼ驍ｵ・ｺ繝ｻ・ｿ ----

        private static List<byte[]> extractBuffers(String json, byte[] embeddedBin, File baseDir)
            throws IOException {
        List<byte[]> buffers = new ArrayList<>();
        String buffersArray = extractJsonArray(json, "buffers");
        List<String> bufferObjects = splitJsonObjects(buffersArray);

        for (String obj : bufferObjects) {
            String uri = getStringValue(obj, "uri");
            if (uri.isEmpty() && embeddedBin != null) {
                buffers.add(embeddedBin);
            } else if (uri.startsWith("data:")) {
                int commaIdx = uri.indexOf(',');
                String base64 = uri.substring(commaIdx + 1);
                buffers.add(java.util.Base64.getDecoder().decode(base64));
            } else {
                File binFile = new File(baseDir, uri);
                buffers.add(readAllBytes(binFile));
            }
        }
        return buffers;
    }

    // ---- BufferView鬮ｫ證ｦ・ｽ・｣髫ｴ・ｫ郢晢ｽｻ----

    private static List<BufferView> extractBufferViews(String json) {
        List<BufferView> views = new ArrayList<>();
        String array = extractJsonArray(json, "bufferViews");
        for (String obj : splitJsonObjects(array)) {
            BufferView bv = new BufferView();
            bv.buffer = getIntValue(obj, "buffer", 0);
            bv.byteOffset = getIntValue(obj, "byteOffset", 0);
            bv.byteLength = getIntValue(obj, "byteLength", 0);
            bv.byteStride = getIntValue(obj, "byteStride", 0);
            views.add(bv);
        }
        return views;
    }

    // ---- Accessor鬮ｫ證ｦ・ｽ・｣髫ｴ・ｫ郢晢ｽｻ----

    private static List<Accessor> extractAccessors(String json) {
        List<Accessor> accessors = new ArrayList<>();
        String array = extractJsonArray(json, "accessors");
        for (String obj : splitJsonObjects(array)) {
            Accessor a = new Accessor();
            a.bufferView = getIntValue(obj, "bufferView", 0);
            a.byteOffset = getIntValue(obj, "byteOffset", 0);
            a.componentType = getIntValue(obj, "componentType", 5126);
            a.count = getIntValue(obj, "count", 0);
            a.type = getStringValue(obj, "type");
            accessors.add(a);
        }
        return accessors;
    }

    private static int getNumComponents(String type) {
        if ("SCALAR".equals(type)) return 1;
        if ("VEC2".equals(type)) return 2;
        if ("VEC3".equals(type)) return 3;
        if ("VEC4".equals(type)) return 4;
        if ("MAT4".equals(type)) return 16;
        return 1;
    }

    private static int getComponentSize(int componentType) {
        switch (componentType) {
            case 5120:
            case 5121:
                return 1;
            case 5122:
            case 5123:
                return 2;
            case 5125:
            case 5126:
                return 4;
            default:
                return 4;
        }
    }

    private static float readComponentAsFloat(ByteBuffer buffer, int offset, int componentType) {
        switch (componentType) {
            case 5120:
                return buffer.get(offset);
            case 5121:
                return buffer.get(offset) & 0xFF;
            case 5122:
                return buffer.getShort(offset);
            case 5123:
                return buffer.getShort(offset) & 0xFFFF;
            case 5125:
                return buffer.getInt(offset);
            case 5126:
            default:
                return buffer.getFloat(offset);
        }
    }

    private static int readComponentAsInt(ByteBuffer buffer, int offset, int componentType) {
        switch (componentType) {
            case 5120:
                return buffer.get(offset);
            case 5121:
                return buffer.get(offset) & 0xFF;
            case 5122:
                return buffer.getShort(offset);
            case 5123:
                return buffer.getShort(offset) & 0xFFFF;
            case 5125:
                return buffer.getInt(offset);
            case 5126:
            default:
                return (int) buffer.getFloat(offset);
        }
    }

    private static float[] readFloatData(Accessor accessor, List<BufferView> bufferViews, List<byte[]> buffers) {
        if (accessor.bufferView < 0 || accessor.bufferView >= bufferViews.size()) {
            return new float[0];
        }

        BufferView view = bufferViews.get(accessor.bufferView);
        if (view.buffer < 0 || view.buffer >= buffers.size()) {
            return new float[0];
        }

        int components = getNumComponents(accessor.type);
        int componentSize = getComponentSize(accessor.componentType);
        int stride = view.byteStride > 0 ? view.byteStride : componentSize * components;
        int start = view.byteOffset + accessor.byteOffset;
        ByteBuffer buffer = ByteBuffer.wrap(buffers.get(view.buffer)).order(ByteOrder.LITTLE_ENDIAN);

        float[] values = new float[accessor.count * components];
        for (int element = 0; element < accessor.count; element++) {
            int elementOffset = start + element * stride;
            for (int component = 0; component < components; component++) {
                int componentOffset = elementOffset + component * componentSize;
                values[element * components + component] = readComponentAsFloat(buffer, componentOffset, accessor.componentType);
            }
        }
        return values;
    }

    private static int[] readJointData(Accessor accessor, List<BufferView> bufferViews, List<byte[]> buffers) {
        if (accessor.bufferView < 0 || accessor.bufferView >= bufferViews.size()) {
            return new int[0];
        }

        BufferView view = bufferViews.get(accessor.bufferView);
        if (view.buffer < 0 || view.buffer >= buffers.size()) {
            return new int[0];
        }

        int components = getNumComponents(accessor.type);
        int componentSize = getComponentSize(accessor.componentType);
        int stride = view.byteStride > 0 ? view.byteStride : componentSize * components;
        int start = view.byteOffset + accessor.byteOffset;
        ByteBuffer buffer = ByteBuffer.wrap(buffers.get(view.buffer)).order(ByteOrder.LITTLE_ENDIAN);

        int[] values = new int[accessor.count * components];
        for (int element = 0; element < accessor.count; element++) {
            int elementOffset = start + element * stride;
            for (int component = 0; component < components; component++) {
                int componentOffset = elementOffset + component * componentSize;
                values[element * components + component] = readComponentAsInt(buffer, componentOffset, accessor.componentType);
            }
        }
        return values;
    }

    private static float[] readWeightData(Accessor accessor, List<BufferView> bufferViews, List<byte[]> buffers) {
        return readFloatData(accessor, bufferViews, buffers);
    }

    private static int[] readIndexData(Accessor accessor, List<BufferView> bufferViews, List<byte[]> buffers) {
        if (accessor.bufferView < 0 || accessor.bufferView >= bufferViews.size()) {
            return new int[0];
        }

        BufferView view = bufferViews.get(accessor.bufferView);
        if (view.buffer < 0 || view.buffer >= buffers.size()) {
            return new int[0];
        }

        int componentSize = getComponentSize(accessor.componentType);
        int stride = view.byteStride > 0 ? view.byteStride : componentSize;
        int start = view.byteOffset + accessor.byteOffset;
        ByteBuffer buffer = ByteBuffer.wrap(buffers.get(view.buffer)).order(ByteOrder.LITTLE_ENDIAN);

        int[] values = new int[accessor.count];
        for (int i = 0; i < accessor.count; i++) {
            values[i] = readComponentAsInt(buffer, start + i * stride, accessor.componentType);
        }
        return values;
    }

    // ---- 驛｢譎｢・ｽ・｡驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢譎｢・ｽ・･髫ｰ螟ｲ・ｽ・ｽ髯ｷ繝ｻ・ｽ・ｺ ----

    private static void extractMeshes(
            String json,
            List<Accessor> accessors,
            List<BufferView> bufferViews,
            List<byte[]> buffers,
            ModelData modelData
    ) {
        String meshesArray = extractJsonArray(json, "meshes");
        List<String> meshObjects = splitJsonObjects(meshesArray);
        int globalVertexOffset = 0;

        for (int mi = 0; mi < meshObjects.size(); mi++) {
            String meshObj = meshObjects.get(mi);
            String meshName = getStringValue(meshObj, "name");
            if (meshName.isEmpty()) meshName = "mesh_" + mi;

            List<String> meshTargetNames = extractStringArray(meshObj, "targetNames");
            Map<Integer, ModelData.Morph> morphsByTarget = new LinkedHashMap<>();

            String primitivesArray = extractJsonArray(meshObj, "primitives");
            List<String> primitives = splitJsonObjects(primitivesArray);

            for (String prim : primitives) {
                ModelData.Mesh mesh = new ModelData.Mesh(meshName);

                int attrStart = prim.indexOf("\"attributes\"");
                if (attrStart < 0) continue;
                int braceStart = prim.indexOf('{', attrStart);
                int braceEnd = braceStart;
                int attrDepth = 0;
                for (int ci = braceStart; ci < prim.length(); ci++) {
                    if (prim.charAt(ci) == '{') attrDepth++;
                    else if (prim.charAt(ci) == '}') { attrDepth--; if (attrDepth == 0) { braceEnd = ci; break; } }
                }
                String attrObj = prim.substring(braceStart, braceEnd + 1);

                int posAccessor = getIntValue(attrObj, "POSITION", -1);
                int texAccessor = getIntValue(attrObj, "TEXCOORD_0", -1);
                int normAccessor = getIntValue(attrObj, "NORMAL", -1);
                int jointsAccessor = getIntValue(attrObj, "JOINTS_0", -1);
                int weightsAccessor = getIntValue(attrObj, "WEIGHTS_0", -1);

                String primOutsideAttr = prim.substring(0, attrStart) + prim.substring(braceEnd + 1);
                int indicesAccessor = getIntValue(primOutsideAttr, "indices", -1);

                if (posAccessor >= 0 && posAccessor < accessors.size()) {
                    mesh.positions = readFloatData(accessors.get(posAccessor), bufferViews, buffers);
                    mesh.vertexCount = accessors.get(posAccessor).count;
                }

                if (texAccessor >= 0 && texAccessor < accessors.size()) {
                    mesh.texCoords = readFloatData(accessors.get(texAccessor), bufferViews, buffers);
                }

                if (normAccessor >= 0 && normAccessor < accessors.size()) {
                    mesh.normals = readFloatData(accessors.get(normAccessor), bufferViews, buffers);
                }

                if (jointsAccessor >= 0 && jointsAccessor < accessors.size()) {
                    mesh.boneIndices = readJointData(accessors.get(jointsAccessor), bufferViews, buffers);
                }

                if (weightsAccessor >= 0 && weightsAccessor < accessors.size()) {
                    mesh.boneWeights = readWeightData(accessors.get(weightsAccessor), bufferViews, buffers);
                }

                if (indicesAccessor >= 0 && indicesAccessor < accessors.size()) {
                    mesh.indices = readIndexData(accessors.get(indicesAccessor), bufferViews, buffers);
                    mesh.triangleCount = mesh.indices.length / 3;
                }

                int matIdx = getIntValue(primOutsideAttr, "material", -1);
                mesh.materialIndex = matIdx;

                extractMorphTargetsForPrimitive(
                        meshObj, prim, mi, globalVertexOffset, mesh.vertexCount,
                        accessors, bufferViews, buffers, meshTargetNames, morphsByTarget);

                CustomModelMod.LOGGER.debug("glTF mesh '{}' primitive: matIdx={}, vertices={}, indices={}",
                        meshName, matIdx, mesh.vertexCount,
                        mesh.indices != null ? mesh.indices.length : 0);

                modelData.meshes.add(mesh);
                globalVertexOffset += mesh.vertexCount;
            }

            for (ModelData.Morph morph : morphsByTarget.values()) {
                if (!morph.offsets.isEmpty()) {
                    modelData.morphs.add(morph);
                }
            }
        }
    }

    private static void extractMorphTargetsForPrimitive(
            String meshObj,
            String primitiveObj,
            int meshIndex,
            int vertexBaseOffset,
            int vertexCount,
            List<Accessor> accessors,
            List<BufferView> bufferViews,
            List<byte[]> buffers,
            List<String> meshTargetNames,
            Map<Integer, ModelData.Morph> morphsByTarget
    ) {
        if (vertexCount <= 0) {
            return;
        }

        String targetsArray = extractJsonArray(primitiveObj, "targets");
        List<String> targets = splitJsonObjects(targetsArray);
        if (targets.isEmpty()) {
            return;
        }

        List<String> primitiveTargetNames = extractStringArray(primitiveObj, "targetNames");
        for (int targetIndex = 0; targetIndex < targets.size(); targetIndex++) {
            String targetObj = targets.get(targetIndex);
            int positionAccessor = getIntValue(targetObj, "POSITION", -1);
            if (positionAccessor < 0 || positionAccessor >= accessors.size()) {
                continue;
            }

            float[] deltas = readFloatData(accessors.get(positionAccessor), bufferViews, buffers);
            if (deltas == null || deltas.length == 0) {
                continue;
            }

            ModelData.Morph morph = morphsByTarget.get(targetIndex);
            if (morph == null) {
                morph = new ModelData.Morph();
                String morphName = resolveMorphTargetName(meshObj, meshTargetNames, primitiveTargetNames, targetIndex);
                morph.name = morphName;
                morph.nameEn = morphName;
                morph.type = 1;
                morph.panel = 4;
                morph.gltfMeshIndex = meshIndex;
                morph.gltfTargetIndex = targetIndex;
                morphsByTarget.put(targetIndex, morph);
            }

            int offsetCount = Math.min(vertexCount, deltas.length / 3);
            for (int vertexIndex = 0; vertexIndex < offsetCount; vertexIndex++) {
                int base = vertexIndex * 3;
                float dx = deltas[base];
                float dy = deltas[base + 1];
                float dz = deltas[base + 2];
                if (Math.abs(dx) <= 1.0e-6f && Math.abs(dy) <= 1.0e-6f && Math.abs(dz) <= 1.0e-6f) {
                    continue;
                }

                ModelData.MorphOffset offset = new ModelData.MorphOffset();
                offset.vertexIndex = vertexBaseOffset + vertexIndex;
                offset.offsetX = dx;
                offset.offsetY = dy;
                offset.offsetZ = dz;
                morph.offsets.add(offset);
            }
        }
    }

    private static String resolveMorphTargetName(
            String meshObj,
            List<String> meshTargetNames,
            List<String> primitiveTargetNames,
            int targetIndex
    ) {
        if (targetIndex >= 0 && targetIndex < meshTargetNames.size()) {
            String name = meshTargetNames.get(targetIndex);
            if (!name.isEmpty()) {
                return name;
            }
        }
        if (targetIndex >= 0 && targetIndex < primitiveTargetNames.size()) {
            String name = primitiveTargetNames.get(targetIndex);
            if (!name.isEmpty()) {
                return name;
            }
        }

        String meshName = getStringValue(meshObj, "name");
        if (meshName.isEmpty()) {
            return "target_" + targetIndex;
        }
        return meshName + "_target_" + targetIndex;
    }

    // ---- 驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取・・ｬ螟ｲ・ｽ・ｽ髯ｷ繝ｻ・ｽ・ｺ ----

    /**
     * glTF 驍ｵ・ｺ繝ｻ・ｮ images / textures / materials 驛｢・ｧ陞ｳ螟ｲ・ｽ・ｧ繝ｻ・｣髫ｴ・ｫ髣企ｯ会ｽｼ・ｰ驍ｵ・ｺ繝ｻ・ｦ
     * 驛｢譏ｴ繝ｻ郢晢ｽｻ繝ｻ・ｽ郢晢ｽｻ繝ｻ・ｽ驛｢・ｧ繝ｻ・ｹ驛｢譏ｶ繝ｻ・取坩ﾂ蛹・ｽｽ・ｻ髯ｷ蜑・ｽｸ螂・ｽｽ螳夲ｽｬ螟ｲ・ｽ・ｽ髯ｷ繝ｻ・ｽ・ｺ驍ｵ・ｺ陷ｷ・ｶ繝ｻ迢暦ｽｸ・ｲ郢晢ｽｻ     *
     * GLB驍ｵ・ｺ繝ｻ・ｮ髯懶ｽ｣繝ｻ・ｴ髯ｷ・ｷ郢晢ｽｻ bufferView 驍ｵ・ｺ闕ｵ譎｢・ｽ陋ｾﾂ蛹・ｽｽ・ｻ髯ｷ蜑・ｽｸ鄙ｫﾎ｣驛｢・ｧ繝ｻ・､驛｢譎冗樟繝ｻ螳壽╂隰費ｽｶ繝ｻ鬘俶弱・・ｺ驍ｵ・ｺ陷会ｽｱ遯ｶ・ｻ embeddedTextures 驍ｵ・ｺ繝ｻ・ｫ髣厄ｽｫ隴取得・ｽ・ｭ郢晢ｽｻ     * glTF驍ｵ・ｺ繝ｻ・ｮ髯懶ｽ｣繝ｻ・ｴ髯ｷ・ｷ郢晢ｽｻ 髯樊ｺｷ・､諷壼､青蛹・ｽｽ・ｻ髯ｷ蜑・ｽｸ鄙ｫﾎｨ驛｢・ｧ繝ｻ・｡驛｢・ｧ繝ｻ・､驛｢譎｢・ｽ・ｫ驍ｵ・ｺ繝ｻ・ｮ驛｢譏懶ｽｻ・｣邵ｺ蟶ｷ・ｹ・ｧ郢晢ｽｻtexturePaths 驍ｵ・ｺ繝ｻ・ｫ髣厄ｽｫ隴取得・ｽ・ｭ郢晢ｽｻ     */
    private static void extractTextures(
            String json,
            List<BufferView> bufferViews,
            List<byte[]> buffers,
            File baseDir,
            ModelData modelData
    ) {
        String imagesArray = extractJsonArray(json, "images");
        List<String> imageObjects = splitJsonObjects(imagesArray);

        String texturesArray = extractJsonArray(json, "textures");
        List<String> textureObjects = splitJsonObjects(texturesArray);

        String materialsArray = extractJsonArray(json, "materials");
        List<String> materialObjects = splitJsonObjects(materialsArray);

        for (int i = 0; i < imageObjects.size(); i++) {
            String imgObj = imageObjects.get(i);
            String uri = getStringValue(imgObj, "uri");
            int bvIndex = getIntValue(imgObj, "bufferView", -1);
            String mimeType = getStringValue(imgObj, "mimeType");

            if (!uri.isEmpty()) {
                if (uri.startsWith("data:")) {
                    try {
                        int commaIdx = uri.indexOf(',');
                        String base64 = uri.substring(commaIdx + 1);
                        byte[] imgBytes = java.util.Base64.getDecoder().decode(base64);
                        modelData.texturePaths.add("embedded_" + i + ".png");
                        modelData.embeddedTextures.add(imgBytes);
                    } catch (Exception e) {
                        CustomModelMod.LOGGER.warn("glTF Base64 texture decode failed: image {}", i);
                    }
                } else {
                    modelData.texturePaths.add(uri);
                    modelData.embeddedTextures.add(null);
                }
            } else if (bvIndex >= 0 && bvIndex < bufferViews.size()) {
                try {
                    BufferView bv = bufferViews.get(bvIndex);
                    byte[] bufData = buffers.get(bv.buffer);
                    byte[] imgBytes = new byte[bv.byteLength];
                    System.arraycopy(bufData, bv.byteOffset, imgBytes, 0, bv.byteLength);

                    String ext = "png";
                    if (mimeType.contains("jpeg") || mimeType.contains("jpg")) ext = "jpg";
                    modelData.texturePaths.add("embedded_" + i + "." + ext);
                    modelData.embeddedTextures.add(imgBytes);

                    CustomModelMod.LOGGER.info("glTF embedded texture extracted: image {} ({} bytes)", i, imgBytes.length);
                } catch (Exception e) {
                    CustomModelMod.LOGGER.warn("glTF embedded texture extract failed: image {}", i, e);
                }
            }
        }

        List<String> accurateTextures = extractTopLevelArray(json, "textures");
        int[] textureToImage = new int[accurateTextures.size()];
        java.util.Arrays.fill(textureToImage, -1);
        for (int ti = 0; ti < accurateTextures.size(); ti++) {
            textureToImage[ti] = getIntValue(accurateTextures.get(ti), "source", -1);
            CustomModelMod.LOGGER.debug("glTF texture[{}] -> image {}", ti, textureToImage[ti]);
        }

        List<String> accurateMats = extractTopLevelArray(json, "materials");
        int[] materialToImageIndex = new int[accurateMats.size()];
        boolean[] materialDoubleSided = new boolean[accurateMats.size()];
        String[] materialAlphaMode = new String[accurateMats.size()];
        float[] materialAlphaCutoff = new float[accurateMats.size()];
        java.util.Arrays.fill(materialToImageIndex, -1);
        java.util.Arrays.fill(materialAlphaMode, "OPAQUE");
        java.util.Arrays.fill(materialAlphaCutoff, 0.5f);

        for (int mi = 0; mi < accurateMats.size(); mi++) {
            String matJson = accurateMats.get(mi);
            if (mi < 2) {
                String preview = matJson.length() > 200 ? matJson.substring(0, 200) + "..." : matJson;
                CustomModelMod.LOGGER.info("glTF material[{}] JSON: {}", mi, preview);
            }
            int texIdx = extractBaseColorTextureIndex(matJson);
            if (texIdx >= 0 && texIdx < textureToImage.length) {
                materialToImageIndex[mi] = textureToImage[texIdx];
            }

            // マテリアル透過・両面描画プロパティ
            materialDoubleSided[mi] = getBooleanValue(matJson, "doubleSided", false);
            String aMode = getStringValue(matJson, "alphaMode");
            if (!aMode.isEmpty()) {
                materialAlphaMode[mi] = aMode;
            }
            float aCutoff = getFloatValue(matJson, "alphaCutoff", -1.0f);
            if (aCutoff >= 0.0f) {
                materialAlphaCutoff[mi] = aCutoff;
            }

            CustomModelMod.LOGGER.debug("glTF material[{}]: baseColorTex={} -> image {}, doubleSided={}, alphaMode={}, alphaCutoff={}",
                    mi, texIdx, materialToImageIndex[mi],
                    materialDoubleSided[mi], materialAlphaMode[mi], materialAlphaCutoff[mi]);
        }

        CustomModelMod.LOGGER.info("glTF material count: accurate={}", accurateMats.size());

        for (ModelData.Mesh mesh : modelData.meshes) {
            int origMatIdx = mesh.materialIndex;
            if (origMatIdx >= 0 && origMatIdx < accurateMats.size()) {
                mesh.materialIndex = materialToImageIndex[origMatIdx];
                mesh.doubleSided = materialDoubleSided[origMatIdx];
                mesh.alphaMode = materialAlphaMode[origMatIdx];
                mesh.alphaCutoff = materialAlphaCutoff[origMatIdx];
            }
            CustomModelMod.LOGGER.debug("glTF mesh '{}': material {} -> image {}, doubleSided={}, alphaMode={}",
                    mesh.name, origMatIdx, mesh.materialIndex, mesh.doubleSided, mesh.alphaMode);
        }

        if (!modelData.texturePaths.isEmpty()) {
            CustomModelMod.LOGGER.info("glTF textures found: {} images", modelData.texturePaths.size());
        }
    }

    private static int extractBaseColorTextureIndex(String matJson) {
        String[] textureKeys = {
                "\"baseColorTexture\"",
                "\"emissiveTexture\"",
                "\"normalTexture\"",
                "\"occlusionTexture\"",
                "\"metallicRoughnessTexture\""
        };

        for (String key : textureKeys) {
            int idx = findTextureIndexForKey(matJson, key);
            if (idx >= 0) return idx;
        }

        return -1;
    }

    private static int findTextureIndexForKey(String json, String key) {
        int pos = json.indexOf(key);
        if (pos < 0) return -1;

        int braceStart = -1;
        for (int i = pos + key.length(); i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == ':' || c == ' ' || c == '\t' || c == '\n' || c == '\r') continue;
            if (c == '{') { braceStart = i; break; }
            break;
        }
        if (braceStart < 0) return -1;

        int depth = 0;
        int braceEnd = braceStart;
        for (int i = braceStart; i < json.length(); i++) {
            if (json.charAt(i) == '{') depth++;
            else if (json.charAt(i) == '}') {
                depth--;
                if (depth == 0) { braceEnd = i; break; }
            }
        }

        String obj = json.substring(braceStart, braceEnd + 1);
        return getIntValue(obj, "index", -1);
    }

    private static List<String> splitJsonObjectsAccurate(String arrayStr) {
        List<String> objects = new ArrayList<>();
        if (arrayStr.length() < 2) return objects;

        int arrayStart = arrayStr.indexOf('[');
        int arrayEnd = arrayStr.lastIndexOf(']');
        if (arrayStart < 0 || arrayEnd < 0) return objects;

        boolean inString = false;
        boolean escape = false;
        int depth = 0;
        int objStart = -1;

        for (int i = arrayStart + 1; i < arrayEnd; i++) {
            char c = arrayStr.charAt(i);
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
            if (inString) continue;

            if (c == '{') {
                if (depth == 0) objStart = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && objStart >= 0) {
                    objects.add(arrayStr.substring(objStart, i + 1));
                    objStart = -1;
                }
            }
        }

        return objects;
    }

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
                            boolean aInStr = false;
                            boolean aEsc = false;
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
                                        return splitJsonObjectsAccurate(json.substring(j, k + 1));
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

    private static byte[] readAllBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            fis.read(data);
            return data;
        }
    }

    private static String readFileAsString(File file) throws IOException {
        byte[] bytes = readAllBytes(file);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}

