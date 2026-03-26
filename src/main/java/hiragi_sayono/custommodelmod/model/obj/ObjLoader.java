package hiragi_sayono.custommodelmod.model.obj;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * OBJファイルローダー
 * ===================
 * Wavefront OBJ 形式の3Dモデルを読み込み、ModelData に変換する。
 *
 * 対応:
 *   - v  (頂点座標)
 *   - vt (テクスチャ座標)
 *   - vn (法線)
 *   - f  (面 - 三角形・四角形、v/vt/vn 形式)
 *   - g  (グループ = メッシュ分割)
 *
 * 非対応 (必要に応じて拡張可能):
 *   - mtllib / usemtl (マテリアルは単一テクスチャで代用)
 *   - スムージンググループ
 *   - 曲面
 */
public class ObjLoader {

    /**
     * OBJファイルを読み込んで ModelData を返す
     *
     * @param file 読み込む .obj ファイル
     * @return パースされたモデルデータ
     */
    public static ModelData load(File file) {
        ModelData modelData = new ModelData();
        modelData.sourcePath = file.getAbsolutePath();

        List<float[]> allPositions = new ArrayList<>();
        List<float[]> allTexCoords = new ArrayList<>();
        List<float[]> allNormals = new ArrayList<>();

        String currentGroupName = "default";
        List<int[][]> currentFaces = new ArrayList<>();

        // MTL
        java.util.Map<String, String> mtlTextures = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> materialToTexIdx = new java.util.LinkedHashMap<>();
        int currentMatIdx = -1;

        // Blender座標系検出 / 手動設定
        boolean blenderDetected = false;
        float maxY = 0, maxZ = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (lineNum == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    // Blender header detection
                    if (line.contains("Blender") || line.contains("blender")) {
                        blenderDetected = true;
                    }
                    continue;
                }

                // 最初のキーワードを取得（行全体のsplitを避ける）
                int sp = line.indexOf(' ');
                if (sp < 0) sp = line.indexOf('\t');
                if (sp < 0) continue;
                String keyword = line.substring(0, sp);
                String rest = line.substring(sp + 1).trim();

                try {
                    switch (keyword) {
                        case "mtllib": {
                            File mtlFile = new File(file.getParentFile(), rest);
                            if (mtlFile.exists()) {
                                mtlTextures = parseMtlFile(mtlFile);
                                int texIdx = 0;
                                for (java.util.Map.Entry<String, String> e : mtlTextures.entrySet()) {
                                    materialToTexIdx.put(e.getKey(), texIdx++);
                                }
                                CustomModelMod.LOGGER.info("MTL loaded: {} ({} materials)", rest, mtlTextures.size());
                            }
                            break;
                        }
                        case "usemtl": {
                            if (!currentFaces.isEmpty()) {
                                ModelData.Mesh mesh = buildMesh(currentGroupName, currentFaces,
                                        allPositions, allTexCoords, allNormals, 1);
                                mesh.materialIndex = currentMatIdx;
                                modelData.meshes.add(mesh);
                                currentFaces = new ArrayList<>();
                            }
                            Integer idx = materialToTexIdx.get(rest);
                            currentMatIdx = idx != null ? idx : -1;
                            currentGroupName = rest;
                            break;
                        }
                        case "v": {
                            String[] p = rest.split("\\s+");
                            if (p.length >= 3) {
                                float x = Float.parseFloat(p[0]);
                                float y = Float.parseFloat(p[1]);
                                float z = Float.parseFloat(p[2]);
                                allPositions.add(new float[]{x, y, z});
                                // Z-up検出用に最大値を追跡
                                if (Math.abs(y) > maxY) maxY = Math.abs(y);
                                if (Math.abs(z) > maxZ) maxZ = Math.abs(z);
                            }
                            break;
                        }
                        case "vt": {
                            String[] p = rest.split("\\s+");
                            if (p.length >= 2) {
                                allTexCoords.add(new float[]{
                                    Float.parseFloat(p[0]),
                                    Float.parseFloat(p[1])
                                });
                            }
                            break;
                        }
                        case "vn": {
                            String[] p = rest.split("\\s+");
                            if (p.length >= 3) {
                                allNormals.add(new float[]{
                                    Float.parseFloat(p[0]),
                                    Float.parseFloat(p[1]),
                                    Float.parseFloat(p[2])
                                });
                            }
                            break;
                        }
                        case "g":
                        case "o": {
                            if (!currentFaces.isEmpty()) {
                                ModelData.Mesh mesh = buildMesh(currentGroupName, currentFaces,
                                        allPositions, allTexCoords, allNormals, 1);
                                mesh.materialIndex = currentMatIdx;
                                modelData.meshes.add(mesh);
                                currentFaces = new ArrayList<>();
                            }
                            currentGroupName = rest.isEmpty() ? "unnamed" : rest;
                            break;
                        }
                        case "f": {
                            String[] p = rest.split("\\s+");
                            int[][] fv = new int[p.length][];
                            for (int i = 0; i < p.length; i++) {
                                fv[i] = parseFaceVertex(p[i], allPositions.size(), allTexCoords.size(), allNormals.size());
                            }
                            // ファントライアングル分割 (3頂点以上)
                            for (int i = 1; i < fv.length - 1; i++) {
                                currentFaces.add(new int[][]{fv[0], fv[i], fv[i + 1]});
                            }
                            break;
                        }
                        case "s":  // smooth group (無視)
                        case "l":  // line element (無視)
                        case "mg": // merging group (無視)
                            break;
                        default:
                            break;
                    }
                } catch (NumberFormatException e) {
                    CustomModelMod.LOGGER.debug("OBJ skip line {}: {}", lineNum, line);
                }
            }

            // 最後のグループ
            // 座標系モード決定
            int axisMode = ModConfig.objAxisMode;
            if (axisMode == 0) {
                // Auto: Blenderヘッダー + ヒューリスティック
                if (blenderDetected && maxZ > maxY * 1.5f) {
                    axisMode = 2; // Z-up
                    CustomModelMod.LOGGER.info("OBJ: Auto-detected Z-up (Blender, maxY={}, maxZ={})", maxY, maxZ);
                } else {
                    axisMode = 1; // Y-up (デフォルト)
                }
            }
            String[] modeNames = {"Auto", "Y-up", "Z-up", "Z-up inv", "X-up"};
            CustomModelMod.LOGGER.info("OBJ axis mode: {} ({})", axisMode, axisMode < modeNames.length ? modeNames[axisMode] : "?");

            if (!currentFaces.isEmpty()) {
                ModelData.Mesh mesh = buildMesh(currentGroupName, currentFaces,
                        allPositions, allTexCoords, allNormals, axisMode);
                mesh.materialIndex = currentMatIdx;
                modelData.meshes.add(mesh);
            }
            // 既に追加済みのメッシュにも座標変換を適用
            if (axisMode != 1) {
                for (ModelData.Mesh mesh : modelData.meshes) {
                    applyAxisConversion(mesh, axisMode);
                }
            }

            modelData.isValid = true;

            // MTLテクスチャ
            if (!mtlTextures.isEmpty()) {
                for (java.util.Map.Entry<String, String> entry : mtlTextures.entrySet()) {
                    String texPath = entry.getValue();
                    if (!modelData.texturePaths.contains(texPath)) {
                        modelData.texturePaths.add(texPath);
                        modelData.embeddedTextures.add(null);
                    }
                }
                for (ModelData.Mesh mesh : modelData.meshes) {
                    if (mesh.materialIndex < 0) mesh.materialIndex = 0;
                }
            }

            CustomModelMod.LOGGER.info("OBJ model loaded: {} (vertices: {}, triangles: {})",
                    file.getName(), modelData.getTotalVertexCount(), modelData.getTotalTriangleCount());

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("OBJモデルの読み込みに失敗: {}", file.getName(), e);
            modelData.isValid = false;
        }

        return modelData;
    }

    /**
     * 面の頂点インデックスをパースする
     * 形式: "v", "v/vt", "v/vt/vn", "v//vn"
     * 負のインデックス対応 (-1 = 最後の頂点, -2 = 最後から2番目)
     *
     * @return [posIndex, texIndex, normalIndex] (0-indexed, 未指定は -1)
     */
    private static int[] parseFaceVertex(String s, int posCount, int texCount, int normCount) {
        String[] parts = s.split("/", -1);
        int pos = -1, tex = -1, norm = -1;

        if (parts.length >= 1 && !parts[0].isEmpty()) {
            int v = Integer.parseInt(parts[0]);
            pos = v > 0 ? v - 1 : posCount + v; // 負のインデックス対応
        }
        if (parts.length >= 2 && !parts[1].isEmpty()) {
            int v = Integer.parseInt(parts[1]);
            tex = v > 0 ? v - 1 : texCount + v;
        }
        if (parts.length >= 3 && !parts[2].isEmpty()) {
            int v = Integer.parseInt(parts[2]);
            norm = v > 0 ? v - 1 : normCount + v;
        }
        return new int[]{pos, tex, norm};
    }

    /**
     * 面データから Mesh を構築する
     * OBJの面はインデックス共有が複雑なので、頂点を展開(flatten)して格納する
     */
    private static ModelData.Mesh buildMesh(
            String name,
            List<int[][]> triangles,
            List<float[]> positions,
            List<float[]> texCoords,
            List<float[]> normals,
            int axisMode
    ) {
        ModelData.Mesh mesh = new ModelData.Mesh(name);

        int vertexCount = triangles.size() * 3;
        mesh.positions = new float[vertexCount * 3];
        mesh.texCoords = new float[vertexCount * 2];
        mesh.normals = new float[vertexCount * 3];
        mesh.indices = new int[vertexCount];
        mesh.vertexCount = vertexCount;
        mesh.triangleCount = triangles.size();

        int vi = 0;
        for (int[][] tri : triangles) {
            for (int[] vertex : tri) {
                int posIdx = vertex[0];
                int texIdx = vertex[1];
                int normIdx = vertex[2];

                if (posIdx >= 0 && posIdx < positions.size()) {
                    float[] p = positions.get(posIdx);
                    float[] c = convertAxis(p[0], p[1], p[2], axisMode);
                    mesh.positions[vi*3] = c[0]; mesh.positions[vi*3+1] = c[1]; mesh.positions[vi*3+2] = c[2];
                }

                if (texIdx >= 0 && texIdx < texCoords.size()) {
                    float[] t = texCoords.get(texIdx);
                    mesh.texCoords[vi * 2]     = t[0];
                    mesh.texCoords[vi * 2 + 1] = 1.0f - t[1];
                }

                if (normIdx >= 0 && normIdx < normals.size()) {
                    float[] n = normals.get(normIdx);
                    float[] c = convertAxis(n[0], n[1], n[2], axisMode);
                    mesh.normals[vi*3] = c[0]; mesh.normals[vi*3+1] = c[1]; mesh.normals[vi*3+2] = c[2];
                }

                mesh.indices[vi] = vi;
                vi++;
            }
        }

        return mesh;
    }

    /**
     * 座標変換 (入力座標系 → Y-up, -Z forward)
     * @param axisMode 1=Y-up(そのまま), 2=Z-up, 3=Z-up inverted, 4=X-up
     */
    private static float[] convertAxis(float x, float y, float z, int axisMode) {
        switch (axisMode) {
            case 2: // Z-up (Blender default): (x,y,z) → (x, z, -y)
                return new float[]{x, z, -y};
            case 3: // Z-up inverted (Cinema 4D等): (x,y,z) → (-x, z, y)
                return new float[]{-x, z, y};
            case 4: // X-up (稀): (x,y,z) → (-y, x, z)
                return new float[]{-y, x, z};
            default: // 1: Y-up (そのまま)
                return new float[]{x, y, z};
        }
    }

    /**
     * 既に構築済みのメッシュに座標変換を適用
     */
    private static void applyAxisConversion(ModelData.Mesh mesh, int axisMode) {
        if (mesh.positions == null) return;
        for (int i = 0; i < mesh.vertexCount; i++) {
            float[] c = convertAxis(mesh.positions[i*3], mesh.positions[i*3+1], mesh.positions[i*3+2], axisMode);
            mesh.positions[i*3] = c[0]; mesh.positions[i*3+1] = c[1]; mesh.positions[i*3+2] = c[2];
        }
        if (mesh.normals != null) {
            for (int i = 0; i < mesh.vertexCount; i++) {
                float[] c = convertAxis(mesh.normals[i*3], mesh.normals[i*3+1], mesh.normals[i*3+2], axisMode);
                mesh.normals[i*3] = c[0]; mesh.normals[i*3+1] = c[1]; mesh.normals[i*3+2] = c[2];
            }
        }
    }

    /**
     * MTLファイルからテクスチャパスを読み取る。
     * Blenderエクスポート特有のパターンにも対応。
     */
    private static java.util.Map<String, String> parseMtlFile(File mtlFile) {
        java.util.Map<String, String> textures = new java.util.LinkedHashMap<>();
        String currentMaterial = "default";

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(mtlFile), "UTF-8"))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (lineNum == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                int firstSpace = -1;
                for (int i = 0; i < line.length(); i++) {
                    if (line.charAt(i) == ' ' || line.charAt(i) == '\t') { firstSpace = i; break; }
                }
                String keyword = firstSpace > 0 ? line.substring(0, firstSpace) : line;
                String rest = firstSpace > 0 ? line.substring(firstSpace).trim() : "";

                if (keyword.equals("newmtl")) {
                    currentMaterial = rest;
                } else if (keyword.equals("map_Kd") || keyword.equals("map_Ka") ||
                           keyword.equals("map_Ke") || keyword.equals("map_d") ||
                           keyword.equals("map_Bump") || keyword.equals("bump")) {
                    String texPath = extractTexturePath(rest);
                    texPath = normalizeTexPath(texPath, mtlFile.getParentFile());
                    if (!texPath.isEmpty() && !textures.containsKey(currentMaterial)) {
                        textures.put(currentMaterial, texPath);
                        CustomModelMod.LOGGER.info("MTL {}: '{}' -> '{}'", keyword, currentMaterial, texPath);
                    }
                }
            }
        } catch (Exception e) {
            CustomModelMod.LOGGER.warn("MTL parse error: {}", mtlFile.getName(), e);
        }

        // map_Kd が無い場合、同じフォルダの画像ファイルを自動検出
        if (textures.isEmpty()) {
            File dir = mtlFile.getParentFile();
            if (dir != null && dir.exists()) {
                File[] imageFiles = dir.listFiles(f ->
                        f.isFile() && isImageFile(f.getName()));
                if (imageFiles != null && imageFiles.length > 0) {
                    textures.put("auto", imageFiles[0].getName());
                    CustomModelMod.LOGGER.info("MTL auto-detected texture: {}", imageFiles[0].getName());
                }
            }
        }

        return textures;
    }

    /**
     * Blender等のテクスチャパスを正規化する
     * 対応パターン:
     *   - 絶対パス: C:\Users\ren\textures\body.png → body.png (ファイル名のみ)
     *   - Blender相対: //textures/body.png → textures/body.png
     *   - 相対パス: ../textures/body.png → そのまま (ローダー側で解決)
     *   - 普通のファイル名: body.png → そのまま
     */
    private static String normalizeTexPath(String texPath, File modelDir) {
        if (texPath == null || texPath.isEmpty()) return "";
        texPath = texPath.replace('\\', '/');

        // Blender相対パス: // で始まる場合は .blend ファイルからの相対
        if (texPath.startsWith("//")) {
            texPath = texPath.substring(2);
        }

        // 絶対パスの場合 (C:/ or /home/ 等)
        if (texPath.length() > 2 && (texPath.charAt(1) == ':' || texPath.startsWith("/"))) {
            // 絶対パスのファイルが存在すればそれを使う
            File absFile = new File(texPath.replace('/', File.separatorChar));
            if (absFile.exists()) {
                // モデルフォルダにコピーせずファイル名だけ返す
                // ローダー側で複数箇所を探すので、ファイル名で見つかる
                return absFile.getName();
            }
            // 存在しない絶対パス → ファイル名だけ抽出
            int lastSlash = texPath.lastIndexOf('/');
            return lastSlash >= 0 ? texPath.substring(lastSlash + 1) : texPath;
        }

        return texPath;
    }

    private static boolean isImageFile(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
            || lower.endsWith(".bmp") || lower.endsWith(".tga");
    }

    /**
     * map_Kd の引数文字列からテクスチャファイルパスを抽出する。
     * オプション引数 (-s, -o, -bm 等) をスキップして最後のファイルパスを返す。
     * 例: "-s 1 1 1 -o 0 0 0 texture.png" → "texture.png"
     */
    private static String extractTexturePath(String args) {
        if (args.isEmpty()) return "";
        
        // オプション引数が無い単純なケース
        if (!args.startsWith("-")) return args;

        // オプションをスキップ: -key value [value...] を繰り返し飛ばす
        String[] tokens = args.split("\\s+");
        int i = 0;
        while (i < tokens.length) {
            if (tokens[i].startsWith("-")) {
                i++; // -key をスキップ
                // 値をスキップ (数値なら飛ばす)
                while (i < tokens.length && !tokens[i].startsWith("-") && isNumeric(tokens[i])) {
                    i++;
                }
            } else {
                // ファイルパス部分 (残り全部を結合、スペース入りパス対応)
                StringBuilder sb = new StringBuilder();
                for (int j = i; j < tokens.length; j++) {
                    if (j > i) sb.append(' ');
                    sb.append(tokens[j]);
                }
                return sb.toString();
            }
        }
        
        // 全部オプションだった場合、最後のトークンをパスとして返す
        return tokens[tokens.length - 1];
    }

    private static boolean isNumeric(String s) {
        try { Double.parseDouble(s); return true; }
        catch (NumberFormatException e) { return false; }
    }
}
