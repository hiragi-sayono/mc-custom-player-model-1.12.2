package hiragi_sayono.custommodelmod.config;

import hiragi_sayono.custommodelmod.CustomModelMod;

import java.io.*;
import java.util.Properties;

/**
 * モデルごとの設定管理
 * ====================
 * 各モデルと同じフォルダに .cfg ファイルを保存する。
 *
 * 保存先例:
 *   custommodelmod/miku/miku.pmx     → custommodelmod/miku/miku.pmx.cfg
 *   custommodelmod/player_model.obj  → custommodelmod/player_model.obj.cfg
 *
 * 設定内容:
 *   [transform] スケール、位置、回転
 *   [toon]      トゥーン/アウトライン設定
 *   [mmd]       VMD関連設定
 *   [camera]    カメラモーション設定
 */
public class ModelConfig {

    // ===================================================================
    // トランスフォーム
    // ===================================================================
    public volatile float modelScale = 1.0f;
    public volatile float scaleX = 1.0f, scaleY = 1.0f, scaleZ = 1.0f;
    public volatile float offsetX = 0.0f, offsetY = 0.0f, offsetZ = 0.0f;
    public volatile float rotationX = 0.0f, rotationY = 0.0f, rotationZ = 0.0f;

    // OBJ座標系モード (0=Auto, 1=Y-up, 2=Z-up, 3=Z-up inv, 4=X-up)
    public volatile int objAxisMode = 0;

    public volatile boolean renderArmor = true;
    public volatile boolean renderItem = true;
    public volatile int skinningMode = ModConfig.SKINNING_AUTO;
    public volatile int physicsMode = ModConfig.PHYSICS_SPRING;
    public volatile float physicsGravity = -9.8f;
    public volatile float physicsStiffness = 1.0f;
    public volatile float physicsDamping = 0.4f;
    public volatile float physicsWindX = 0.0f;
    public volatile float physicsWindY = 0.0f;
    public volatile float physicsWindZ = 0.0f;
    public volatile float physicsWindStrength = 0.0f;
    public volatile int physicsFps = 60;
    public volatile int physicsMaxSteps = 3;
    public volatile float physicsCollisionRadius = 0.1f;
    public volatile float physicsHairStiffness = 0.5f;
    public volatile float physicsSkirtStiffness = 0.3f;

    // ===================================================================
    // トゥーン
    // ===================================================================
    public volatile boolean toonEnabled = true;
    public volatile int toonLevels = 3;
    public volatile float shadowBrightness = 0.4f;
    public volatile float rimPower = 0.3f;
    public volatile float rimColorR = 1.0f, rimColorG = 1.0f, rimColorB = 1.0f;
    public volatile boolean specularEnabled = true;
    public volatile float specularPower = 32.0f;
    public volatile float specularStrength = 0.5f;

    // PBR
    public volatile float metallic = 0.0f;
    public volatile float roughness = 0.5f;
    public volatile float reflectivity = 0.0f;
    public volatile float glossiness = 0.5f;
    public volatile float ambient = 0.1f;
    public volatile float emission = 0.0f;
    public volatile float fresnelPower = 3.0f;
    public volatile float saturation = 1.0f;

    // ===================================================================
    // アウトライン
    // ===================================================================
    public volatile boolean outlineEnabled = true;
    public volatile float outlineWidth = 0.02f;
    public volatile float outlineColorR = 0.0f, outlineColorG = 0.0f, outlineColorB = 0.0f;
    /** テクスチャからアウトライン色を取得するか (true=テクスチャ色の暗い版) */
    public volatile boolean outlineFromTexture = false;
    /** テクスチャアウトラインの明るさ係数 (0.0=真っ黒, 0.5=元の半分の明るさ) */
    public volatile float outlineTexBrightness = 0.3f;
    /** アウトラインのアルファしきい値 (透明部分のアウトラインを消す) */
    public volatile float outlineAlphaThreshold = 0.1f;
    /** 距離に応じてアウトラインを細くするか */
    public volatile boolean outlineDistanceFade = true;

    // ===================================================================
    // 影
    // ===================================================================
    /** 影モード: 0=OFF, 1=円形影, 2=モデル影 */
    public volatile int shadowMode = 1;
    /** 円形影の半径 */
    public volatile float shadowRadius = 0.4f;
    /** 影の濃さ */
    public volatile float shadowAlpha = 0.5f;

    // ===================================================================
    // MMD
    // ===================================================================
    public volatile String vmdFileName = "";
    public volatile String vmdCameraFileName = "";
    public volatile float vmdPlaybackSpeed = 30.0f;
    public volatile boolean vmdLoop = true;

    // ===================================================================
    // カメラ
    // ===================================================================
    public volatile boolean cameraEnabled = false;
    public volatile float cameraScale = 1.0f;
    public volatile float cameraOffsetX = 0.0f, cameraOffsetY = 0.0f, cameraOffsetZ = 0.0f;
    public volatile float cameraOffsetYaw = 0.0f;

    // ===================================================================
    // メタ情報
    // ===================================================================
    /** この設定が対応するモデルの相対パス */
    public volatile String modelPath = "";

    /** 非表示メッシュ名リスト (カンマ区切りで保存) */
    public java.util.Set<String> hiddenMeshes = new java.util.LinkedHashSet<>();

    /** 設定ファイルのパス */
    private File configFile;

    /** 設定ファイルが正常に読み込まれたか (パス検証含む) */
    private boolean configLoaded = false;

    // ===================================================================
    // 読み込み / 保存
    // ===================================================================

    /**
     * モデルパスから設定を読み込む。ファイルがなければデフォルト値。
     */
    public static ModelConfig loadForModel(String modelRelativePath) {
        ModelConfig cfg = new ModelConfig();
        cfg.modelPath = modelRelativePath;

        File modelFile = new File(CustomModelMod.modelDirectory, modelRelativePath);
        cfg.configFile = new File(modelFile.getAbsolutePath() + ".cfg");

        if (cfg.configFile.exists()) {
            cfg.loadFromFile();
            CustomModelMod.LOGGER.debug("Model config loaded: {}", cfg.configFile.getName());
        }

        return cfg;
    }

    /**
     * 現在のグローバル設定(ModConfig)からModelConfigを生成
     */
    public static ModelConfig fromGlobalConfig(String modelRelativePath) {
        ModelConfig cfg = new ModelConfig();
        cfg.modelPath = modelRelativePath;

        File modelFile = new File(CustomModelMod.modelDirectory, modelRelativePath);
        cfg.configFile = new File(modelFile.getAbsolutePath() + ".cfg");

        // グローバル値をコピー
        cfg.modelScale = ModConfig.modelScale;
        cfg.scaleX = ModConfig.scaleX; cfg.scaleY = ModConfig.scaleY; cfg.scaleZ = ModConfig.scaleZ;
        cfg.offsetX = ModConfig.offsetX; cfg.offsetY = ModConfig.offsetY; cfg.offsetZ = ModConfig.offsetZ;
        cfg.rotationX = ModConfig.rotationX; cfg.rotationY = ModConfig.rotationY; cfg.rotationZ = ModConfig.rotationZ;
        cfg.objAxisMode = ModConfig.objAxisMode;
        cfg.renderArmor = ModConfig.renderArmor; cfg.renderItem = ModConfig.renderItem;
        cfg.skinningMode = ModConfig.skinningMode;
        cfg.physicsMode = ModConfig.physicsMode;
        cfg.physicsGravity = ModConfig.physicsGravity;
        cfg.physicsStiffness = ModConfig.physicsStiffness;
        cfg.physicsDamping = ModConfig.physicsDamping;
        cfg.physicsWindX = ModConfig.physicsWindX; cfg.physicsWindY = ModConfig.physicsWindY; cfg.physicsWindZ = ModConfig.physicsWindZ;
        cfg.physicsWindStrength = ModConfig.physicsWindStrength;
        cfg.physicsFps = ModConfig.physicsFps;
        cfg.physicsMaxSteps = ModConfig.physicsMaxSteps;
        cfg.physicsCollisionRadius = ModConfig.physicsCollisionRadius;
        cfg.physicsHairStiffness = ModConfig.physicsHairStiffness;
        cfg.physicsSkirtStiffness = ModConfig.physicsSkirtStiffness;
        cfg.toonEnabled = ModConfig.toonEnabled; cfg.toonLevels = ModConfig.toonLevels;
        cfg.shadowBrightness = ModConfig.toonShadowBrightness;
        cfg.rimPower = ModConfig.toonRimPower;
        cfg.rimColorR = ModConfig.toonRimColorR; cfg.rimColorG = ModConfig.toonRimColorG; cfg.rimColorB = ModConfig.toonRimColorB;
        cfg.specularEnabled = ModConfig.toonSpecular;
        cfg.specularPower = ModConfig.toonSpecularPower; cfg.specularStrength = ModConfig.toonSpecularStrength;
        cfg.metallic = ModConfig.metallic; cfg.roughness = ModConfig.roughness;
        cfg.reflectivity = ModConfig.reflectivity; cfg.glossiness = ModConfig.glossiness;
        cfg.ambient = ModConfig.ambient; cfg.emission = ModConfig.emission;
        cfg.fresnelPower = ModConfig.fresnelPower; cfg.saturation = ModConfig.saturation;
        cfg.outlineEnabled = ModConfig.outlineEnabled; cfg.outlineWidth = ModConfig.outlineWidth;
        cfg.outlineColorR = ModConfig.outlineColorR; cfg.outlineColorG = ModConfig.outlineColorG; cfg.outlineColorB = ModConfig.outlineColorB;
        cfg.outlineFromTexture = ModConfig.outlineFromTexture; cfg.outlineTexBrightness = ModConfig.outlineTexBrightness;
        cfg.outlineAlphaThreshold = ModConfig.outlineAlphaThreshold; cfg.outlineDistanceFade = ModConfig.outlineDistanceFade;
        cfg.shadowMode = ModConfig.shadowMode; cfg.shadowRadius = ModConfig.shadowRadius; cfg.shadowAlpha = ModConfig.shadowAlpha;
        cfg.vmdFileName = ModConfig.vmdFileName; cfg.vmdCameraFileName = ModConfig.vmdCameraFileName;
        cfg.vmdPlaybackSpeed = ModConfig.vmdPlaybackSpeed; cfg.vmdLoop = ModConfig.vmdLoop;
        cfg.cameraEnabled = ModConfig.cameraEnabled; cfg.cameraScale = ModConfig.cameraScale;
        cfg.cameraOffsetX = ModConfig.cameraOffsetX; cfg.cameraOffsetY = ModConfig.cameraOffsetY; cfg.cameraOffsetZ = ModConfig.cameraOffsetZ;
        cfg.cameraOffsetYaw = ModConfig.cameraOffsetYaw;

        return cfg;
    }

    /**
     * この設定をグローバル(ModConfig)に適用する
     */
    public void applyToGlobal() {
        ModConfig.modelScale = modelScale;
        ModConfig.scaleX = scaleX; ModConfig.scaleY = scaleY; ModConfig.scaleZ = scaleZ;
        ModConfig.offsetX = offsetX; ModConfig.offsetY = offsetY; ModConfig.offsetZ = offsetZ;
        ModConfig.rotationX = rotationX; ModConfig.rotationY = rotationY; ModConfig.rotationZ = rotationZ;
        ModConfig.objAxisMode = objAxisMode;
        ModConfig.renderArmor = renderArmor; ModConfig.renderItem = renderItem;
        ModConfig.skinningMode = skinningMode;
        ModConfig.physicsMode = physicsMode;
        ModConfig.physicsGravity = physicsGravity;
        ModConfig.physicsStiffness = physicsStiffness;
        ModConfig.physicsDamping = physicsDamping;
        ModConfig.physicsWindX = physicsWindX; ModConfig.physicsWindY = physicsWindY; ModConfig.physicsWindZ = physicsWindZ;
        ModConfig.physicsWindStrength = physicsWindStrength;
        ModConfig.physicsFps = physicsFps;
        ModConfig.physicsMaxSteps = physicsMaxSteps;
        ModConfig.physicsCollisionRadius = physicsCollisionRadius;
        ModConfig.physicsHairStiffness = physicsHairStiffness;
        ModConfig.physicsSkirtStiffness = physicsSkirtStiffness;
        ModConfig.toonEnabled = toonEnabled; ModConfig.toonLevels = toonLevels;
        ModConfig.toonShadowBrightness = shadowBrightness;
        ModConfig.toonRimPower = rimPower;
        ModConfig.toonRimColorR = rimColorR; ModConfig.toonRimColorG = rimColorG; ModConfig.toonRimColorB = rimColorB;
        ModConfig.toonSpecular = specularEnabled;
        ModConfig.toonSpecularPower = specularPower; ModConfig.toonSpecularStrength = specularStrength;
        ModConfig.metallic = metallic; ModConfig.roughness = roughness;
        ModConfig.reflectivity = reflectivity; ModConfig.glossiness = glossiness;
        ModConfig.ambient = ambient; ModConfig.emission = emission;
        ModConfig.fresnelPower = fresnelPower; ModConfig.saturation = saturation;
        ModConfig.outlineEnabled = outlineEnabled; ModConfig.outlineWidth = outlineWidth;
        ModConfig.outlineColorR = outlineColorR; ModConfig.outlineColorG = outlineColorG; ModConfig.outlineColorB = outlineColorB;
        ModConfig.outlineFromTexture = outlineFromTexture; ModConfig.outlineTexBrightness = outlineTexBrightness;
        ModConfig.outlineAlphaThreshold = outlineAlphaThreshold; ModConfig.outlineDistanceFade = outlineDistanceFade;
        ModConfig.shadowMode = shadowMode; ModConfig.shadowRadius = shadowRadius; ModConfig.shadowAlpha = shadowAlpha;
        ModConfig.vmdFileName = vmdFileName; ModConfig.vmdCameraFileName = vmdCameraFileName;
        ModConfig.vmdPlaybackSpeed = vmdPlaybackSpeed; ModConfig.vmdLoop = vmdLoop;
        ModConfig.cameraEnabled = cameraEnabled; ModConfig.cameraScale = cameraScale;
        ModConfig.cameraOffsetX = cameraOffsetX; ModConfig.cameraOffsetY = cameraOffsetY; ModConfig.cameraOffsetZ = cameraOffsetZ;
        ModConfig.cameraOffsetYaw = cameraOffsetYaw;
    }

    /**
     * 設定をファイルに保存する
     */
    public void save() {
        if (configFile == null) return;
        Properties p = new Properties();

        // モデル識別子を保存 (読み込み時の検証用)
        p.setProperty("_modelPath", modelPath);

        p.setProperty("modelScale", String.valueOf(modelScale));
        p.setProperty("scaleX", String.valueOf(scaleX));
        p.setProperty("scaleY", String.valueOf(scaleY));
        p.setProperty("scaleZ", String.valueOf(scaleZ));
        p.setProperty("offsetX", String.valueOf(offsetX));
        p.setProperty("offsetY", String.valueOf(offsetY));
        p.setProperty("offsetZ", String.valueOf(offsetZ));
        p.setProperty("rotationX", String.valueOf(rotationX));
        p.setProperty("rotationY", String.valueOf(rotationY));
        p.setProperty("rotationZ", String.valueOf(rotationZ));
        p.setProperty("objAxisMode", String.valueOf(objAxisMode));
        p.setProperty("renderArmor", String.valueOf(renderArmor));
        p.setProperty("renderItem", String.valueOf(renderItem));
        p.setProperty("skinningMode", String.valueOf(skinningMode));
        p.setProperty("physicsMode", String.valueOf(physicsMode));
        p.setProperty("physicsGravity", String.valueOf(physicsGravity));
        p.setProperty("physicsStiffness", String.valueOf(physicsStiffness));
        p.setProperty("physicsDamping", String.valueOf(physicsDamping));
        p.setProperty("physicsWindX", String.valueOf(physicsWindX));
        p.setProperty("physicsWindY", String.valueOf(physicsWindY));
        p.setProperty("physicsWindZ", String.valueOf(physicsWindZ));
        p.setProperty("physicsWindStrength", String.valueOf(physicsWindStrength));
        p.setProperty("physicsFps", String.valueOf(physicsFps));
        p.setProperty("physicsMaxSteps", String.valueOf(physicsMaxSteps));
        p.setProperty("physicsCollisionRadius", String.valueOf(physicsCollisionRadius));
        p.setProperty("physicsHairStiffness", String.valueOf(physicsHairStiffness));
        p.setProperty("physicsSkirtStiffness", String.valueOf(physicsSkirtStiffness));

        p.setProperty("toonEnabled", String.valueOf(toonEnabled));
        p.setProperty("toonLevels", String.valueOf(toonLevels));
        p.setProperty("shadowBrightness", String.valueOf(shadowBrightness));
        p.setProperty("rimPower", String.valueOf(rimPower));
        p.setProperty("rimColorR", String.valueOf(rimColorR));
        p.setProperty("rimColorG", String.valueOf(rimColorG));
        p.setProperty("rimColorB", String.valueOf(rimColorB));
        p.setProperty("specularEnabled", String.valueOf(specularEnabled));
        p.setProperty("specularPower", String.valueOf(specularPower));
        p.setProperty("specularStrength", String.valueOf(specularStrength));
        p.setProperty("metallic", String.valueOf(metallic));
        p.setProperty("roughness", String.valueOf(roughness));
        p.setProperty("reflectivity", String.valueOf(reflectivity));
        p.setProperty("glossiness", String.valueOf(glossiness));
        p.setProperty("ambient", String.valueOf(ambient));
        p.setProperty("emission", String.valueOf(emission));
        p.setProperty("fresnelPower", String.valueOf(fresnelPower));
        p.setProperty("saturation", String.valueOf(saturation));

        p.setProperty("outlineEnabled", String.valueOf(outlineEnabled));
        p.setProperty("outlineWidth", String.valueOf(outlineWidth));
        p.setProperty("outlineColorR", String.valueOf(outlineColorR));
        p.setProperty("outlineColorG", String.valueOf(outlineColorG));
        p.setProperty("outlineColorB", String.valueOf(outlineColorB));
        p.setProperty("outlineFromTexture", String.valueOf(outlineFromTexture));
        p.setProperty("outlineTexBrightness", String.valueOf(outlineTexBrightness));
        p.setProperty("outlineAlphaThreshold", String.valueOf(outlineAlphaThreshold));
        p.setProperty("outlineDistanceFade", String.valueOf(outlineDistanceFade));
        p.setProperty("shadowMode", String.valueOf(shadowMode));
        p.setProperty("shadowRadius", String.valueOf(shadowRadius));
        p.setProperty("shadowAlpha", String.valueOf(shadowAlpha));

        p.setProperty("vmdFileName", vmdFileName);
        p.setProperty("vmdCameraFileName", vmdCameraFileName);
        p.setProperty("vmdPlaybackSpeed", String.valueOf(vmdPlaybackSpeed));
        p.setProperty("vmdLoop", String.valueOf(vmdLoop));

        p.setProperty("cameraEnabled", String.valueOf(cameraEnabled));
        p.setProperty("cameraScale", String.valueOf(cameraScale));
        p.setProperty("cameraOffsetX", String.valueOf(cameraOffsetX));
        p.setProperty("cameraOffsetY", String.valueOf(cameraOffsetY));
        p.setProperty("cameraOffsetZ", String.valueOf(cameraOffsetZ));
        p.setProperty("cameraOffsetYaw", String.valueOf(cameraOffsetYaw));

        // 非表示メッシュ
        if (!hiddenMeshes.isEmpty()) {
            p.setProperty("hiddenMeshes", String.join(",", hiddenMeshes));
        }

        try (FileOutputStream fos = new FileOutputStream(configFile)) {
            p.store(fos, "Custom Player Model - Per-model config for: " + modelPath);
            CustomModelMod.LOGGER.info("Model config saved: {}", configFile.getName());
        } catch (Exception e) {
            CustomModelMod.LOGGER.error("Model config save failed: {}", configFile.getName(), e);
        }
    }

    private void loadFromFile() {
        Properties p = new Properties();
        try (FileInputStream fis = new FileInputStream(configFile)) {
            p.load(fis);
        } catch (Exception e) {
            CustomModelMod.LOGGER.warn("Model config load failed: {}", configFile.getName());
            return;
        }

        // モデルパスの検証: cfgに保存されたパスと要求されたパスが一致するか
        String savedPath = p.getProperty("_modelPath", "");
        if (!savedPath.isEmpty() && !savedPath.equals(modelPath)) {
            // ファイル名部分だけでも一致するか確認 (フォルダ移動の場合)
            String savedName = savedPath.contains("/") ? savedPath.substring(savedPath.lastIndexOf('/') + 1) : savedPath;
            String requestedName = modelPath.contains("/") ? modelPath.substring(modelPath.lastIndexOf('/') + 1) : modelPath;
            if (!savedName.equals(requestedName)) {
                CustomModelMod.LOGGER.warn("Config mismatch! cfg for '{}' but loading '{}'", savedPath, modelPath);
                return; // 別モデルのcfgなので読み込まない
            }
            CustomModelMod.LOGGER.info("Config path migrated: '{}' -> '{}'", savedPath, modelPath);
        }

        configLoaded = true;
        modelScale = getFloat(p, "modelScale", modelScale);
        scaleX = getFloat(p, "scaleX", scaleX);
        scaleY = getFloat(p, "scaleY", scaleY);
        scaleZ = getFloat(p, "scaleZ", scaleZ);
        offsetX = getFloat(p, "offsetX", offsetX);
        offsetY = getFloat(p, "offsetY", offsetY);
        offsetZ = getFloat(p, "offsetZ", offsetZ);
        rotationX = getFloat(p, "rotationX", rotationX);
        rotationY = getFloat(p, "rotationY", rotationY);
        rotationZ = getFloat(p, "rotationZ", rotationZ);
        objAxisMode = getInt(p, "objAxisMode", objAxisMode);
        renderArmor = getBool(p, "renderArmor", renderArmor);
        renderItem = getBool(p, "renderItem", renderItem);
        skinningMode = getInt(p, "skinningMode", skinningMode);
        physicsMode = getInt(p, "physicsMode", physicsMode);
        physicsGravity = getFloat(p, "physicsGravity", physicsGravity);
        physicsStiffness = getFloat(p, "physicsStiffness", physicsStiffness);
        physicsDamping = getFloat(p, "physicsDamping", physicsDamping);
        physicsWindX = getFloat(p, "physicsWindX", physicsWindX);
        physicsWindY = getFloat(p, "physicsWindY", physicsWindY);
        physicsWindZ = getFloat(p, "physicsWindZ", physicsWindZ);
        physicsWindStrength = getFloat(p, "physicsWindStrength", physicsWindStrength);
        physicsFps = getInt(p, "physicsFps", physicsFps);
        physicsMaxSteps = getInt(p, "physicsMaxSteps", physicsMaxSteps);
        physicsCollisionRadius = getFloat(p, "physicsCollisionRadius", physicsCollisionRadius);
        physicsHairStiffness = getFloat(p, "physicsHairStiffness", physicsHairStiffness);
        physicsSkirtStiffness = getFloat(p, "physicsSkirtStiffness", physicsSkirtStiffness);

        toonEnabled = getBool(p, "toonEnabled", toonEnabled);
        toonLevels = getInt(p, "toonLevels", toonLevels);
        shadowBrightness = getFloat(p, "shadowBrightness", shadowBrightness);
        rimPower = getFloat(p, "rimPower", rimPower);
        rimColorR = getFloat(p, "rimColorR", rimColorR);
        rimColorG = getFloat(p, "rimColorG", rimColorG);
        rimColorB = getFloat(p, "rimColorB", rimColorB);
        specularEnabled = getBool(p, "specularEnabled", specularEnabled);
        specularPower = getFloat(p, "specularPower", specularPower);
        specularStrength = getFloat(p, "specularStrength", specularStrength);
        metallic = getFloat(p, "metallic", metallic);
        roughness = getFloat(p, "roughness", roughness);
        reflectivity = getFloat(p, "reflectivity", reflectivity);
        glossiness = getFloat(p, "glossiness", glossiness);
        ambient = getFloat(p, "ambient", ambient);
        emission = getFloat(p, "emission", emission);
        fresnelPower = getFloat(p, "fresnelPower", fresnelPower);
        saturation = getFloat(p, "saturation", saturation);

        outlineEnabled = getBool(p, "outlineEnabled", outlineEnabled);
        outlineWidth = getFloat(p, "outlineWidth", outlineWidth);
        outlineColorR = getFloat(p, "outlineColorR", outlineColorR);
        outlineColorG = getFloat(p, "outlineColorG", outlineColorG);
        outlineColorB = getFloat(p, "outlineColorB", outlineColorB);
        outlineFromTexture = getBool(p, "outlineFromTexture", outlineFromTexture);
        outlineTexBrightness = getFloat(p, "outlineTexBrightness", outlineTexBrightness);
        outlineAlphaThreshold = getFloat(p, "outlineAlphaThreshold", outlineAlphaThreshold);
        outlineDistanceFade = getBool(p, "outlineDistanceFade", outlineDistanceFade);
        shadowMode = getInt(p, "shadowMode", shadowMode);
        shadowRadius = getFloat(p, "shadowRadius", shadowRadius);
        shadowAlpha = getFloat(p, "shadowAlpha", shadowAlpha);

        vmdFileName = p.getProperty("vmdFileName", vmdFileName);
        vmdCameraFileName = p.getProperty("vmdCameraFileName", vmdCameraFileName);
        vmdPlaybackSpeed = getFloat(p, "vmdPlaybackSpeed", vmdPlaybackSpeed);
        vmdLoop = getBool(p, "vmdLoop", vmdLoop);

        cameraEnabled = getBool(p, "cameraEnabled", cameraEnabled);
        cameraScale = getFloat(p, "cameraScale", cameraScale);
        cameraOffsetX = getFloat(p, "cameraOffsetX", cameraOffsetX);
        cameraOffsetY = getFloat(p, "cameraOffsetY", cameraOffsetY);
        cameraOffsetZ = getFloat(p, "cameraOffsetZ", cameraOffsetZ);
        cameraOffsetYaw = getFloat(p, "cameraOffsetYaw", cameraOffsetYaw);

        // 非表示メッシュ
        String hidden = p.getProperty("hiddenMeshes", "");
        hiddenMeshes.clear();
        if (!hidden.isEmpty()) {
            for (String name : hidden.split(",")) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty()) hiddenMeshes.add(trimmed);
            }
        }
    }

    /**
     * 非表示メッシュ設定を ModelData に適用する
     */
    public void applyVisibilityToModel(hiragi_sayono.custommodelmod.model.ModelData model) {
        if (model == null) return;
        for (hiragi_sayono.custommodelmod.model.ModelData.Mesh mesh : model.meshes) {
            mesh.visible = !hiddenMeshes.contains(mesh.name);
        }
    }

    /**
     * 設定ファイルが存在するか
     */
    public boolean hasConfigFile() {
        return configFile != null && configFile.exists() && configLoaded;
    }

    /**
     * 設定をデフォルトにリセット
     */
    public void resetToDefaults() {
        ModelConfig def = new ModelConfig();
        this.modelScale = def.modelScale; this.scaleX = def.scaleX; this.scaleY = def.scaleY; this.scaleZ = def.scaleZ;
        this.offsetX = def.offsetX; this.offsetY = def.offsetY; this.offsetZ = def.offsetZ;
        this.rotationX = def.rotationX; this.rotationY = def.rotationY; this.rotationZ = def.rotationZ;
        this.renderArmor = def.renderArmor; this.renderItem = def.renderItem;
        this.skinningMode = def.skinningMode;
        this.physicsMode = def.physicsMode;
        this.physicsGravity = def.physicsGravity;
        this.physicsStiffness = def.physicsStiffness;
        this.physicsDamping = def.physicsDamping;
        this.physicsWindX = def.physicsWindX; this.physicsWindY = def.physicsWindY; this.physicsWindZ = def.physicsWindZ;
        this.physicsWindStrength = def.physicsWindStrength;
        this.physicsFps = def.physicsFps;
        this.physicsMaxSteps = def.physicsMaxSteps;
        this.physicsCollisionRadius = def.physicsCollisionRadius;
        this.physicsHairStiffness = def.physicsHairStiffness;
        this.physicsSkirtStiffness = def.physicsSkirtStiffness;
        this.toonEnabled = def.toonEnabled; this.toonLevels = def.toonLevels;
        this.shadowBrightness = def.shadowBrightness; this.rimPower = def.rimPower;
        this.rimColorR = def.rimColorR; this.rimColorG = def.rimColorG; this.rimColorB = def.rimColorB;
        this.specularEnabled = def.specularEnabled; this.specularPower = def.specularPower; this.specularStrength = def.specularStrength;
        this.outlineEnabled = def.outlineEnabled; this.outlineWidth = def.outlineWidth;
        this.outlineColorR = def.outlineColorR; this.outlineColorG = def.outlineColorG; this.outlineColorB = def.outlineColorB;
        this.vmdFileName = def.vmdFileName; this.vmdCameraFileName = def.vmdCameraFileName;
        this.vmdPlaybackSpeed = def.vmdPlaybackSpeed; this.vmdLoop = def.vmdLoop;
        this.cameraEnabled = def.cameraEnabled; this.cameraScale = def.cameraScale;
        this.cameraOffsetX = def.cameraOffsetX; this.cameraOffsetY = def.cameraOffsetY; this.cameraOffsetZ = def.cameraOffsetZ;
        this.cameraOffsetYaw = def.cameraOffsetYaw;
    }

    // ---- ヘルパー ----
    private static float getFloat(Properties p, String key, float def) {
        try { return Float.parseFloat(p.getProperty(key, String.valueOf(def))); }
        catch (Exception e) { return def; }
    }
    private static int getInt(Properties p, String key, int def) {
        try { return Integer.parseInt(p.getProperty(key, String.valueOf(def))); }
        catch (Exception e) { return def; }
    }
    private static boolean getBool(Properties p, String key, boolean def) {
        return Boolean.parseBoolean(p.getProperty(key, String.valueOf(def)));
    }
}
