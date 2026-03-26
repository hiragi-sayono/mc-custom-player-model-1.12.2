package hiragi_sayono.custommodelmod.render;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModConfig;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * トゥーンシェーダーマネージャー
 * =============================
 * GLSL 120 (OpenGL 2.1) のシェーダーを管理する。
 *
 * ■ トゥーンシェーディングの仕組み:
 *   通常のライティングは滑らかなグラデーションで陰影を表現するが、
 *   トゥーン(セル)シェーディングでは陰影を数段階に離散化して
 *   アニメ・漫画風のフラットな見た目を実現する。
 *
 * ■ 3つのシェーダープログラム:
 *   1. toonProgram     - メインのトゥーンシェーディング
 *   2. outlineProgram  - 黒アウトライン (背面膨張法)
 *   3. rimProgram      - リムライト (縁取りハイライト)
 *
 * ■ GLSL 120 を使う理由:
 *   Minecraft 1.12.2 は OpenGL 2.1 ベースのため。
 *   #version 120 = GLSL 1.20 = OpenGL 2.1 対応。
 */
public class ToonShaderManager {

    // シェーダープログラムID (0 = 未初期化)
    private static int toonProgram = 0;
    private static int outlineProgram = 0;

    // 初期化済みフラグ
    private static boolean initialized = false;
    private static boolean shaderSupported = true;

    // ===================================================================
    // トゥーンシェーダー (GLSL 120)
    // ===================================================================

    /** 頂点シェーダー: ワールド空間の法線とライト方向を計算してフラグメントに渡す */
    private static final String TOON_VERT = 
        "#version 120\n" +
        "varying vec3 vNormal;\n" +
        "varying vec2 vTexCoord;\n" +
        "varying vec3 vViewPos;\n" +
        "void main() {\n" +
        "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n" +
        "    vNormal = normalize(gl_NormalMatrix * gl_Normal);\n" +
        "    vViewPos = (gl_ModelViewMatrix * gl_Vertex).xyz;\n" +
        "    vTexCoord = gl_MultiTexCoord0.xy;\n" +
        "}\n";

    /**
     * フラグメントシェーダー: 陰影を段階的に離散化してトゥーン調にする
     *
     * uniform変数:
     *   toonLevels - 陰影の段階数 (2=くっきり, 4=やや滑らか)
     *   shadowBrightness - 影の明るさ (0.0=真っ黒, 0.5=薄い影)
     *   rimPower - リムライトの強さ (0.0=なし, 1.0=強い)
     *   rimColor - リムライトの色
     *   specularEnabled - スペキュラハイライトのON/OFF
     *   specularPower - スペキュラの鋭さ
     */
    private static final String TOON_FRAG = 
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
        // Block light source (passed from Java)
        "uniform vec3  blockLightDir;\n" +
        "uniform vec3  blockLightColor;\n" +
        "uniform float blockLightIntensity;\n" +
        "\n" +
        // Toon shading function for a single light
        "float toonShade(vec3 N, vec3 L, float levels, float rough) {\n" +
        "    float NdotL = dot(N, L);\n" +
        "    float brightness = NdotL * 0.5 + 0.5;\n" +
        "    float smth = mix(1.0, levels, 1.0 - rough);\n" +
        "    return floor(brightness * smth) / smth;\n" +
        "}\n" +
        "\n" +
        // Specular function for a single light
        "float calcSpec(vec3 N, vec3 L, vec3 V, float power, float gloss) {\n" +
        "    vec3 halfDir = normalize(L + V);\n" +
        "    float specAngle = max(dot(N, halfDir), 0.0);\n" +
        "    float glossExp = power * (1.0 + gloss * 3.0);\n" +
        "    float s = pow(specAngle, glossExp);\n" +
        "    return s;\n" +
        "}\n" +
        "\n" +
        "void main() {\n" +
        "    vec4 texColor = texture2D(textureSampler, vTexCoord);\n" +
        "    vec3 N = normalize(vNormal);\n" +
        "    vec3 viewDir = normalize(-vViewPos);\n" +
        "    float levels = float(toonLevels);\n" +
        "\n" +
        // Light 0: Sun/sky (Minecraft gl_LightSource[0])
        "    vec3 L0 = normalize(gl_LightSource[0].position.xyz);\n" +
        "    float toon0 = toonShade(N, L0, levels, roughness);\n" +
        "    toon0 = max(toon0, shadowBrightness);\n" +
        "\n" +
        // Light 1: Fill/opposite (Minecraft gl_LightSource[1])
        "    vec3 L1 = normalize(gl_LightSource[1].position.xyz);\n" +
        "    float toon1 = toonShade(N, L1, levels, roughness) * 0.4;\n" +
        "\n" +
        // Block light contribution
        "    float blockToon = 0.0;\n" +
        "    vec3 blockContrib = vec3(0.0);\n" +
        "    if (blockLightIntensity > 0.01) {\n" +
        "        blockToon = toonShade(N, blockLightDir, levels, roughness);\n" +
        "        blockContrib = blockLightColor * blockToon * blockLightIntensity;\n" +
        "    }\n" +
        "\n" +
        // Combined toon brightness
        "    float toonBright = max(toon0, toon1);\n" +
        "\n" +
        // Rim light
        "    float rim = 1.0 - max(dot(viewDir, N), 0.0);\n" +
        "    rim = smoothstep(0.6, 1.0, rim) * rimPower;\n" +
        "\n" +
        // Specular from all lights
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
        // Fresnel
        "    float fresnel = pow(1.0 - max(dot(viewDir, N), 0.0), fresnelPower);\n" +
        "    float refl = fresnel * reflectivity;\n" +
        "\n" +
        // Metallic
        "    vec3 baseColor = texColor.rgb;\n" +
        "    vec3 metallicColor = mix(baseColor, baseColor * 0.5 + vec3(0.5), metallic);\n" +
        "\n" +
        // Combine: sun/fill light + block light + ambient
        "    vec3 finalColor = metallicColor * (toonBright + ambient);\n" +
        "    finalColor += metallicColor * blockContrib;\n" +
        "    finalColor += rimColor * rim;\n" +
        "    finalColor += vec3(1.0) * spec;\n" +
        "    finalColor += vec3(refl);\n" +
        "    finalColor += baseColor * emission;\n" +
        "\n" +
        // Saturation
        "    float gray = dot(finalColor, vec3(0.299, 0.587, 0.114));\n" +
        "    finalColor = mix(vec3(gray), finalColor, saturation);\n" +
        "    gl_FragColor = vec4(finalColor, texColor.a);\n" +
        "}\n";

    // ===================================================================
    // アウトラインシェーダー (背面膨張法)
    // ===================================================================

    /**
     * アウトライン頂点シェーダー:
     * 法線方向に頂点を膨張させて、背面ポリゴンのみを描画することで
     * 輪郭線を生成する (背面膨張法 / Inverted Hull Method)
     */
    private static final String OUTLINE_VERT = 
        "#version 120\n" +
        "uniform float outlineWidth;\n" +
        "uniform bool distanceFade;\n" +
        "varying vec2 vTexCoord;\n" +
        "varying float vDist;\n" +
        "void main() {\n" +
        "    vec3 normal = normalize(gl_NormalMatrix * gl_Normal);\n" +
        "    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;\n" +
        "    vDist = length(viewPos.xyz);\n" +
        "    float w = outlineWidth;\n" +
        "    if (distanceFade) w *= clamp(vDist * 0.1, 0.3, 2.0);\n" +
        "    viewPos.xyz += normal * w;\n" +
        "    gl_Position = gl_ProjectionMatrix * viewPos;\n" +
        "    vTexCoord = gl_MultiTexCoord0.xy;\n" +
        "}\n";

    private static final String OUTLINE_FRAG = 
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

    // ===================================================================
    // シェーダーの初期化・コンパイル
    // ===================================================================

    /**
     * シェーダーを初期化する (初回のみ)
     */
    public static void init() {
        if (initialized) return;
        initialized = true;

        try {
            // OpenGLのシェーダーサポートを確認
            String version = GL11.glGetString(GL11.GL_VERSION);
            CustomModelMod.LOGGER.info("OpenGL バージョン: {}", version);

            // トゥーンシェーダーをコンパイル
            toonProgram = createProgram(TOON_VERT, TOON_FRAG, "Toon");

            // アウトラインシェーダーをコンパイル
            outlineProgram = createProgram(OUTLINE_VERT, OUTLINE_FRAG, "Outline");

            if (toonProgram != 0) {
                CustomModelMod.LOGGER.info("トゥーンシェーダーの初期化に成功しました");
            }

        } catch (Exception e) {
            CustomModelMod.LOGGER.error("シェーダーの初期化に失敗。トゥーン無効で動作します。", e);
            shaderSupported = false;
        }
    }

    /**
     * シェーダープログラムを作成する
     */
    private static int createProgram(String vertSource, String fragSource, String name) {
        int vert = compileShader(GL20.GL_VERTEX_SHADER, vertSource, name + " Vertex");
        int frag = compileShader(GL20.GL_FRAGMENT_SHADER, fragSource, name + " Fragment");

        if (vert == 0 || frag == 0) return 0;

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vert);
        GL20.glAttachShader(program, frag);
        GL20.glLinkProgram(program);

        // リンクエラー確認
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program, 1024);
            CustomModelMod.LOGGER.error("{} シェーダーのリンクに失敗: {}", name, log);
            GL20.glDeleteProgram(program);
            return 0;
        }

        // コンパイル済みシェーダーオブジェクトは削除可能
        GL20.glDeleteShader(vert);
        GL20.glDeleteShader(frag);

        return program;
    }

    /**
     * 単一のシェーダーをコンパイルする
     */
    private static int compileShader(int type, String source, String name) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);

        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 1024);
            CustomModelMod.LOGGER.error("{} シェーダーのコンパイルに失敗: {}", name, log);
            GL20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    // ===================================================================
    // シェーダーの使用 (描画時に呼び出す)
    // ===================================================================

    /**
     * トゥーンシェーダーを有効にする
     * 描画前に呼び出し、描画後に disableToon() を呼ぶ
     */
    public static void enableToon() {
        if (!shaderSupported || toonProgram == 0 || !ModConfig.toonEnabled) return;

        GL20.glUseProgram(toonProgram);

        setUniform1i(toonProgram, "textureSampler", 0);
        setUniform1i(toonProgram, "toonLevels", ModConfig.toonLevels);
        setUniform1f(toonProgram, "shadowBrightness", ModConfig.toonShadowBrightness);
        setUniform1f(toonProgram, "rimPower", ModConfig.toonRimPower);
        setUniform3f(toonProgram, "rimColor",
                ModConfig.toonRimColorR, ModConfig.toonRimColorG, ModConfig.toonRimColorB);
        setUniform1i(toonProgram, "specularEnabled", ModConfig.toonSpecular ? 1 : 0);
        setUniform1f(toonProgram, "specularPower", ModConfig.toonSpecularPower);
        setUniform1f(toonProgram, "specularStrength", ModConfig.toonSpecularStrength);
        setUniform1f(toonProgram, "metallic", ModConfig.metallic);
        setUniform1f(toonProgram, "roughness", ModConfig.roughness);
        setUniform1f(toonProgram, "reflectivity", ModConfig.reflectivity);
        setUniform1f(toonProgram, "glossiness", ModConfig.glossiness);
        setUniform1f(toonProgram, "ambient", ModConfig.ambient);
        setUniform1f(toonProgram, "emission", ModConfig.emission);
        setUniform1f(toonProgram, "fresnelPower", ModConfig.fresnelPower);
        setUniform1f(toonProgram, "saturation", ModConfig.saturation);

        // ブロック光源
        setUniform3f(toonProgram, "blockLightDir", blockLightDirX, blockLightDirY, blockLightDirZ);
        setUniform3f(toonProgram, "blockLightColor", blockLightR, blockLightG, blockLightB);
        setUniform1f(toonProgram, "blockLightIntensity", blockLightIntensity);
    }

    // ===================================================================
    // ブロック光源情報 (レンダラーから毎フレーム更新)
    // ===================================================================

    private static float blockLightDirX = 0, blockLightDirY = -1, blockLightDirZ = 0;
    private static float blockLightR = 1, blockLightG = 0.9f, blockLightB = 0.7f;
    private static float blockLightIntensity = 0;

    // スムーズ補間用ターゲット値
    private static float targetDirX = 0, targetDirY = -1, targetDirZ = 0;
    private static float targetIntensity = 0;
    private static float targetR = 1, targetG = 0.9f, targetB = 0.7f;

    private static long lastBlockLightUpdate = 0;
    private static final long BLOCK_LIGHT_UPDATE_INTERVAL = 80; // ms (~12fps)

    /**
     * プレイヤー周囲のブロック光源情報を更新する
     * 複数光源をウェイト付きブレンドし、フレーム間スムーズ補間する
     */
    public static void updateBlockLight(net.minecraft.entity.player.EntityPlayer player) {
        // スムーズ補間 (毎フレーム実行)
        float lerp = 0.15f;
        blockLightDirX += (targetDirX - blockLightDirX) * lerp;
        blockLightDirY += (targetDirY - blockLightDirY) * lerp;
        blockLightDirZ += (targetDirZ - blockLightDirZ) * lerp;
        blockLightIntensity += (targetIntensity - blockLightIntensity) * lerp;
        blockLightR += (targetR - blockLightR) * lerp;
        blockLightG += (targetG - blockLightG) * lerp;
        blockLightB += (targetB - blockLightB) * lerp;

        // 方向ベクトル正規化
        float dLen = (float)Math.sqrt(blockLightDirX*blockLightDirX + blockLightDirY*blockLightDirY + blockLightDirZ*blockLightDirZ);
        if (dLen > 0.001f) { blockLightDirX /= dLen; blockLightDirY /= dLen; blockLightDirZ /= dLen; }

        // 光源検索はインターバル制限
        long now = System.currentTimeMillis();
        if (now - lastBlockLightUpdate < BLOCK_LIGHT_UPDATE_INTERVAL) return;
        lastBlockLightUpdate = now;

        net.minecraft.world.World world = player.world;
        double px = player.posX, py = player.posY + 1.0, pz = player.posZ;
        net.minecraft.util.math.BlockPos basePos = new net.minecraft.util.math.BlockPos(px, py, pz);

        // 複数光源をウェイト付きブレンド
        float totalWeight = 0;
        float blendDirX = 0, blendDirY = 0, blendDirZ = 0;
        float blendR = 0, blendG = 0, blendB = 0;
        int searchRadius = 8;

        for (int dx = -searchRadius; dx <= searchRadius; dx++) {
            for (int dy = -3; dy <= 4; dy++) {
                for (int dz = -searchRadius; dz <= searchRadius; dz++) {
                    net.minecraft.util.math.BlockPos cp = basePos.add(dx, dy, dz);
                    int light = world.getBlockState(cp).getLightValue(world, cp);
                    if (light <= 0) continue;

                    double ldx = px - (cp.getX() + 0.5);
                    double ldy = py - (cp.getY() + 0.5);
                    double ldz = pz - (cp.getZ() + 0.5);
                    double dist = Math.sqrt(ldx*ldx + ldy*ldy + ldz*ldz);
                    if (dist < 0.1) dist = 0.1;

                    // 逆二乗減衰
                    float brightness = light / 15.0f;
                    float attenuation = brightness / (float)(1.0 + dist * dist * 0.15);
                    if (attenuation < 0.005f) continue;

                    float dirX = (float)(ldx / dist);
                    float dirY = (float)(ldy / dist);
                    float dirZ = (float)(ldz / dist);

                    // 光源色
                    float cr = 1, cg = 0.85f, cb = 0.6f;
                    net.minecraft.block.Block block = world.getBlockState(cp).getBlock();
                    String blockName = block.getRegistryName() != null ? block.getRegistryName().toString() : "";
                    if (blockName.contains("redstone")) { cr = 1.0f; cg = 0.3f; cb = 0.2f; }
                    else if (blockName.contains("glowstone") || blockName.contains("sea_lantern")) { cr = 1.0f; cg = 0.95f; cb = 0.9f; }
                    else if (blockName.contains("lava")) { cr = 1.0f; cg = 0.6f; cb = 0.2f; }

                    blendDirX += dirX * attenuation;
                    blendDirY += dirY * attenuation;
                    blendDirZ += dirZ * attenuation;
                    blendR += cr * attenuation;
                    blendG += cg * attenuation;
                    blendB += cb * attenuation;
                    totalWeight += attenuation;
                }
            }
        }

        if (totalWeight > 0.005f) {
            float bLen = (float)Math.sqrt(blendDirX*blendDirX + blendDirY*blendDirY + blendDirZ*blendDirZ);
            if (bLen > 0.001f) { targetDirX = blendDirX/bLen; targetDirY = blendDirY/bLen; targetDirZ = blendDirZ/bLen; }
            targetR = blendR / totalWeight;
            targetG = blendG / totalWeight;
            targetB = blendB / totalWeight;
            targetIntensity = Math.min(1.0f, totalWeight);
        } else {
            targetIntensity = 0;
        }
    }

    /**
     * トゥーンシェーダーを無効にする (固定パイプラインに戻す)
     */
    public static void disableToon() {
        if (!shaderSupported || !ModConfig.toonEnabled) return;
        GL20.glUseProgram(0);
    }

    /**
     * アウトラインを描画する
     * メインモデル描画の前に呼び出す (背面を膨張して描く)
     *
     * 使い方:
     *   beginOutline();
     *   // ... メッシュ描画 (同じ頂点データ) ...
     *   endOutline();
     */
    public static void beginOutline() {
        if (!shaderSupported || outlineProgram == 0 || !ModConfig.outlineEnabled) return;

        GL20.glUseProgram(outlineProgram);

        // uniform設定
        setUniform1f(outlineProgram, "outlineWidth", ModConfig.outlineWidth);
        setUniform3f(outlineProgram, "outlineColor",
                ModConfig.outlineColorR, ModConfig.outlineColorG, ModConfig.outlineColorB);
        setUniform1i(outlineProgram, "useTexture", ModConfig.outlineFromTexture ? 1 : 0);
        setUniform1f(outlineProgram, "texBrightness", ModConfig.outlineTexBrightness);
        setUniform1f(outlineProgram, "alphaThreshold", ModConfig.outlineAlphaThreshold);
        setUniform1i(outlineProgram, "distanceFade", ModConfig.outlineDistanceFade ? 1 : 0);
        setUniform1i(outlineProgram, "textureSampler", 0);

        // 背面のみ描画 (前面をカリング)
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_FRONT);

        // デプスバイアスで少し奥に押す (Zファイティング防止)
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(1.0f, 1.0f);
    }

    /**
     * アウトライン描画を終了する
     */
    public static void endOutline() {
        if (!shaderSupported || !ModConfig.outlineEnabled) return;

        GL20.glUseProgram(0);

        // カリングを通常に戻す
        GL11.glCullFace(GL11.GL_BACK);

        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
    }

    // ===================================================================
    // Uniform設定ヘルパー
    // ===================================================================

    private static void setUniform1i(int program, String name, int value) {
        int loc = GL20.glGetUniformLocation(program, name);
        if (loc >= 0) GL20.glUniform1i(loc, value);
    }

    private static void setUniform1f(int program, String name, float value) {
        int loc = GL20.glGetUniformLocation(program, name);
        if (loc >= 0) GL20.glUniform1f(loc, value);
    }

    private static void setUniform3f(int program, String name, float x, float y, float z) {
        int loc = GL20.glGetUniformLocation(program, name);
        if (loc >= 0) GL20.glUniform3f(loc, x, y, z);
    }

    // ===================================================================
    // 外部シェーダーへのUniform転送 (GpuSkinningRenderer等が使用)
    // ===================================================================

    /**
     * 任意のシェーダープログラムにトゥーンシェーディング用uniformを設定する。
     * GpuSkinningRendererのフラグメントシェーダーがToonShaderManagerと同じ
     * uniform名を使う前提。
     */
    public static void applyToonUniforms(int program) {
        setUniform1i(program, "textureSampler", 0);
        setUniform1i(program, "toonLevels", ModConfig.toonLevels);
        setUniform1f(program, "shadowBrightness", ModConfig.toonShadowBrightness);
        setUniform1f(program, "rimPower", ModConfig.toonRimPower);
        setUniform3f(program, "rimColor",
                ModConfig.toonRimColorR, ModConfig.toonRimColorG, ModConfig.toonRimColorB);
        setUniform1i(program, "specularEnabled", ModConfig.toonSpecular ? 1 : 0);
        setUniform1f(program, "specularPower", ModConfig.toonSpecularPower);
        setUniform1f(program, "specularStrength", ModConfig.toonSpecularStrength);
        setUniform1f(program, "metallic", ModConfig.metallic);
        setUniform1f(program, "roughness", ModConfig.roughness);
        setUniform1f(program, "reflectivity", ModConfig.reflectivity);
        setUniform1f(program, "glossiness", ModConfig.glossiness);
        setUniform1f(program, "ambient", ModConfig.ambient);
        setUniform1f(program, "emission", ModConfig.emission);
        setUniform1f(program, "fresnelPower", ModConfig.fresnelPower);
        setUniform1f(program, "saturation", ModConfig.saturation);
        setUniform3f(program, "blockLightDir", blockLightDirX, blockLightDirY, blockLightDirZ);
        setUniform3f(program, "blockLightColor", blockLightR, blockLightG, blockLightB);
        setUniform1f(program, "blockLightIntensity", blockLightIntensity);
    }

    /**
     * 任意のシェーダープログラムにアウトライン用uniformを設定する。
     */
    public static void applyOutlineUniforms(int program) {
        setUniform1f(program, "outlineWidth", ModConfig.outlineWidth);
        setUniform3f(program, "outlineColor",
                ModConfig.outlineColorR, ModConfig.outlineColorG, ModConfig.outlineColorB);
        setUniform1i(program, "useTexture", ModConfig.outlineFromTexture ? 1 : 0);
        setUniform1f(program, "texBrightness", ModConfig.outlineTexBrightness);
        setUniform1f(program, "alphaThreshold", ModConfig.outlineAlphaThreshold);
        setUniform1i(program, "distanceFade", ModConfig.outlineDistanceFade ? 1 : 0);
        setUniform1i(program, "textureSampler", 0);
    }

    // ===================================================================
    // 状態確認
    // ===================================================================

    public static boolean isShaderSupported() {
        return shaderSupported;
    }

    public static float getBlockLightIntensity() { return blockLightIntensity; }
    public static float[] getBlockLightDir() { return new float[]{blockLightDirX, blockLightDirY, blockLightDirZ}; }

    public static boolean isToonActive() {
        return shaderSupported && toonProgram != 0 && ModConfig.toonEnabled;
    }

    public static boolean isOutlineActive() {
        return shaderSupported && outlineProgram != 0 && ModConfig.outlineEnabled;
    }

    /**
     * シェーダーリソースを解放する
     */
    public static void cleanup() {
        if (toonProgram != 0) {
            GL20.glDeleteProgram(toonProgram);
            toonProgram = 0;
        }
        if (outlineProgram != 0) {
            GL20.glDeleteProgram(outlineProgram);
            outlineProgram = 0;
        }
        initialized = false;
    }
}
