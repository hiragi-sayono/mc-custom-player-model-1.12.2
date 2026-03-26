package hiragi_sayono.custommodelmod.config;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

public class ModConfig {
    public static final int SKINNING_AUTO = 0;
    public static final int SKINNING_CPU = 1;
    public static final int SKINNING_GPU_PALETTE = 2;
    public static final int SKINNING_GPU_TEXTURE = 3;
    public static final int PHYSICS_OFF = 0;
    public static final int PHYSICS_SPRING = 1;
    public static final int PHYSICS_FULL = 2;

    public static volatile String modelFileName = "player_model.obj";
    public static volatile String textureFileName = "player_texture.png";

    public static volatile String vmdFileName = "";
    public static volatile String vmdCameraFileName = "";
    public static volatile float vmdPlaybackSpeed = 30.0f;
    public static volatile boolean vmdLoop = true;

    public static volatile boolean cameraEnabled = false;
    public static volatile float cameraScale = 1.0f;
    public static volatile float cameraOffsetX = 0.0f;
    public static volatile float cameraOffsetY = 0.0f;
    public static volatile float cameraOffsetZ = 0.0f;
    public static volatile float cameraOffsetYaw = 0.0f;

    public static volatile float modelScale = 1.0f;
    public static volatile float scaleX = 1.0f;
    public static volatile float scaleY = 1.0f;
    public static volatile float scaleZ = 1.0f;
    public static volatile float offsetX = 0.0f;
    public static volatile float offsetY = 0.0f;
    public static volatile float offsetZ = 0.0f;
    public static volatile float rotationX = 0.0f;
    public static volatile float rotationY = 0.0f;
    public static volatile float rotationZ = 0.0f;
    public static volatile int objAxisMode = 0;

    public static volatile boolean replaceOwnModel = true;
    public static volatile boolean replaceOtherPlayers = false;
    public static volatile boolean renderArmor = true;
    public static volatile boolean renderItem = true;
    public static volatile int skinningMode = SKINNING_AUTO;

    public static volatile boolean toonEnabled = true;
    public static volatile int toonLevels = 3;
    public static volatile float toonShadowBrightness = 0.4f;
    public static volatile float toonRimPower = 0.3f;
    public static volatile float toonRimColorR = 1.0f;
    public static volatile float toonRimColorG = 1.0f;
    public static volatile float toonRimColorB = 1.0f;
    public static volatile boolean toonSpecular = true;
    public static volatile float toonSpecularPower = 32.0f;
    public static volatile float toonSpecularStrength = 0.5f;

    public static volatile float metallic = 0.0f;
    public static volatile float roughness = 0.5f;
    public static volatile float reflectivity = 0.0f;
    public static volatile float glossiness = 0.5f;
    public static volatile float ambient = 0.1f;
    public static volatile float emission = 0.0f;
    public static volatile float fresnelPower = 3.0f;
    public static volatile float saturation = 1.0f;

    public static volatile boolean outlineEnabled = true;
    public static volatile float outlineWidth = 0.02f;
    public static volatile float outlineColorR = 0.0f;
    public static volatile float outlineColorG = 0.0f;
    public static volatile float outlineColorB = 0.0f;
    public static volatile boolean outlineFromTexture = false;
    public static volatile float outlineTexBrightness = 0.3f;
    public static volatile float outlineAlphaThreshold = 0.1f;
    public static volatile boolean outlineDistanceFade = true;

    public static volatile int shadowMode = 1;
    public static volatile float shadowRadius = 0.4f;
    public static volatile float shadowAlpha = 0.5f;

    public static volatile boolean sdefEnabled = true;

    // 0=OFF, 1=Spring, 2=Full physics.
    public static volatile int physicsMode = PHYSICS_SPRING;
    public static volatile float physicsGravity = -9.8f;
    public static volatile float physicsStiffness = 1.0f;
    public static volatile float physicsDamping = 0.4f;
    public static volatile float physicsWindX = 0.0f;
    public static volatile float physicsWindY = 0.0f;
    public static volatile float physicsWindZ = 0.0f;
    public static volatile float physicsWindStrength = 0.0f;
    public static volatile int physicsFps = 60;
    public static volatile int physicsMaxSteps = 3;
    public static volatile float physicsCollisionRadius = 0.1f;
    public static volatile float physicsHairStiffness = 0.5f;
    public static volatile float physicsSkirtStiffness = 0.3f;

    private static Configuration config;

    public static void init(File configFile) {
        config = new Configuration(configFile);
        load();
    }

    public static void load() {
        if (config == null) return;

        config.load();

        modelFileName = config.getString("modelFileName", "general", modelFileName, "Model file (.obj/.gltf/.glb/.pmx/.vrm)");
        textureFileName = config.getString("textureFileName", "general", textureFileName, "Texture file name");

        vmdFileName = config.getString("vmdFileName", "mmd", vmdFileName, "VMD motion file");
        vmdCameraFileName = config.getString("vmdCameraFileName", "mmd", vmdCameraFileName, "VMD camera file");
        vmdPlaybackSpeed = config.getFloat("vmdPlaybackSpeed", "mmd", vmdPlaybackSpeed, 1.0f, 120.0f, "VMD playback fps");
        vmdLoop = config.getBoolean("vmdLoop", "mmd", vmdLoop, "Loop VMD");

        cameraEnabled = config.getBoolean("cameraEnabled", "camera", cameraEnabled, "Enable camera motion");
        cameraScale = config.getFloat("cameraScale", "camera", cameraScale, 0.001f, 100.0f, "Camera scale");
        cameraOffsetX = config.getFloat("cameraOffsetX", "camera", cameraOffsetX, -100.0f, 100.0f, "Camera X offset");
        cameraOffsetY = config.getFloat("cameraOffsetY", "camera", cameraOffsetY, -100.0f, 100.0f, "Camera Y offset");
        cameraOffsetZ = config.getFloat("cameraOffsetZ", "camera", cameraOffsetZ, -100.0f, 100.0f, "Camera Z offset");
        cameraOffsetYaw = config.getFloat("cameraOffsetYaw", "camera", cameraOffsetYaw, -360.0f, 360.0f, "Camera yaw offset");

        modelScale = config.getFloat("modelScale", "transform", modelScale, 0.001f, 100.0f, "Global scale");
        scaleX = config.getFloat("scaleX", "transform", scaleX, 0.01f, 100.0f, "X scale");
        scaleY = config.getFloat("scaleY", "transform", scaleY, 0.01f, 100.0f, "Y scale");
        scaleZ = config.getFloat("scaleZ", "transform", scaleZ, 0.01f, 100.0f, "Z scale");
        offsetX = config.getFloat("offsetX", "transform", offsetX, -50.0f, 50.0f, "X offset");
        offsetY = config.getFloat("offsetY", "transform", offsetY, -50.0f, 50.0f, "Y offset");
        offsetZ = config.getFloat("offsetZ", "transform", offsetZ, -50.0f, 50.0f, "Z offset");
        rotationX = config.getFloat("rotationX", "transform", rotationX, -360.0f, 360.0f, "X rotation");
        rotationY = config.getFloat("rotationY", "transform", rotationY, -360.0f, 360.0f, "Y rotation");
        rotationZ = config.getFloat("rotationZ", "transform", rotationZ, -360.0f, 360.0f, "Z rotation");
        objAxisMode = config.getInt("objAxisMode", "transform", objAxisMode, 0, 4, "OBJ axis mode");

        replaceOwnModel = config.getBoolean("replaceOwnModel", "general", replaceOwnModel, "Replace own model");
        replaceOtherPlayers = config.getBoolean("replaceOtherPlayers", "general", replaceOtherPlayers, "Replace other players");
        renderArmor = config.getBoolean("renderArmor", "general", renderArmor, "Render armor");
        renderItem = config.getBoolean("renderItem", "general", renderItem, "Render held item");
        skinningMode = config.getInt("skinningMode", "general", skinningMode, SKINNING_AUTO, SKINNING_GPU_TEXTURE,
                "Skinning mode: 0=auto, 1=cpu, 2=gpu_palette, 3=gpu_texture");

        toonEnabled = config.getBoolean("toonEnabled", "toon", toonEnabled, "Enable toon");
        toonLevels = config.getInt("toonLevels", "toon", toonLevels, 2, 10, "Toon levels");
        toonShadowBrightness = config.getFloat("shadowBrightness", "toon", toonShadowBrightness, 0.0f, 1.0f, "Toon shadow brightness");
        toonRimPower = config.getFloat("rimPower", "toon", toonRimPower, 0.0f, 2.0f, "Rim power");
        toonRimColorR = config.getFloat("rimColorR", "toon", toonRimColorR, 0.0f, 1.0f, "Rim color R");
        toonRimColorG = config.getFloat("rimColorG", "toon", toonRimColorG, 0.0f, 1.0f, "Rim color G");
        toonRimColorB = config.getFloat("rimColorB", "toon", toonRimColorB, 0.0f, 1.0f, "Rim color B");
        toonSpecular = config.getBoolean("specularEnabled", "toon", toonSpecular, "Enable toon specular");
        toonSpecularPower = config.getFloat("specularPower", "toon", toonSpecularPower, 1.0f, 256.0f, "Specular power");
        toonSpecularStrength = config.getFloat("specularStrength", "toon", toonSpecularStrength, 0.0f, 2.0f, "Specular strength");

        metallic = config.getFloat("metallic", "toon", metallic, 0.0f, 1.0f, "Metallic");
        roughness = config.getFloat("roughness", "toon", roughness, 0.0f, 1.0f, "Roughness");
        reflectivity = config.getFloat("reflectivity", "toon", reflectivity, 0.0f, 1.0f, "Reflectivity");
        glossiness = config.getFloat("glossiness", "toon", glossiness, 0.0f, 1.0f, "Glossiness");
        ambient = config.getFloat("ambient", "toon", ambient, 0.0f, 1.0f, "Ambient");
        emission = config.getFloat("emission", "toon", emission, 0.0f, 1.0f, "Emission");
        fresnelPower = config.getFloat("fresnelPower", "toon", fresnelPower, 0.0f, 10.0f, "Fresnel power");
        saturation = config.getFloat("saturation", "toon", saturation, 0.0f, 2.0f, "Saturation");

        outlineEnabled = config.getBoolean("outlineEnabled", "outline", outlineEnabled, "Enable outline");
        outlineWidth = config.getFloat("outlineWidth", "outline", outlineWidth, 0.001f, 0.2f, "Outline width");
        outlineColorR = config.getFloat("outlineColorR", "outline", outlineColorR, 0.0f, 1.0f, "Outline R");
        outlineColorG = config.getFloat("outlineColorG", "outline", outlineColorG, 0.0f, 1.0f, "Outline G");
        outlineColorB = config.getFloat("outlineColorB", "outline", outlineColorB, 0.0f, 1.0f, "Outline B");
        outlineFromTexture = config.getBoolean("outlineFromTexture", "outline", outlineFromTexture, "Outline from texture");
        outlineTexBrightness = config.getFloat("outlineTexBrightness", "outline", outlineTexBrightness, 0.0f, 1.0f, "Outline texture brightness");
        outlineAlphaThreshold = config.getFloat("outlineAlphaThreshold", "outline", outlineAlphaThreshold, 0.0f, 1.0f, "Outline alpha threshold");
        outlineDistanceFade = config.getBoolean("outlineDistanceFade", "outline", outlineDistanceFade, "Outline distance fade");

        shadowMode = config.getInt("shadowMode", "shadow", shadowMode, 0, 2, "Shadow mode");
        shadowRadius = config.getFloat("shadowRadius", "shadow", shadowRadius, 0.0f, 5.0f, "Shadow radius");
        shadowAlpha = config.getFloat("shadowAlpha", "shadow", shadowAlpha, 0.0f, 1.0f, "Shadow alpha");

        sdefEnabled = config.getBoolean("sdefEnabled", "mmd", sdefEnabled, "Enable SDEF");

        physicsMode = config.getInt("physicsMode", "physics", physicsMode, PHYSICS_OFF, PHYSICS_FULL,
                "Physics mode (0=off,1=spring,2=full)");
        physicsGravity = config.getFloat("physicsGravity", "physics", physicsGravity, -50.0f, 50.0f, "Gravity");
        physicsStiffness = config.getFloat("physicsStiffness", "physics", physicsStiffness, 0.0f, 10.0f, "Stiffness");
        physicsDamping = config.getFloat("physicsDamping", "physics", physicsDamping, 0.0f, 1.0f, "Damping");
        physicsWindX = config.getFloat("physicsWindX", "physics", physicsWindX, -10.0f, 10.0f, "Wind X");
        physicsWindY = config.getFloat("physicsWindY", "physics", physicsWindY, -10.0f, 10.0f, "Wind Y");
        physicsWindZ = config.getFloat("physicsWindZ", "physics", physicsWindZ, -10.0f, 10.0f, "Wind Z");
        physicsWindStrength = config.getFloat("physicsWindStrength", "physics", physicsWindStrength, 0.0f, 10.0f, "Wind strength");
        physicsFps = config.getInt("physicsFps", "physics", physicsFps, 30, 120, "Physics FPS");
        physicsMaxSteps = config.getInt("physicsMaxSteps", "physics", physicsMaxSteps, 1, 10, "Physics max steps");
        physicsCollisionRadius = config.getFloat("physicsCollisionRadius", "physics", physicsCollisionRadius, 0.0f, 1.0f, "Collision radius");
        physicsHairStiffness = config.getFloat("physicsHairStiffness", "physics", physicsHairStiffness, 0.0f, 10.0f, "Hair stiffness");
        physicsSkirtStiffness = config.getFloat("physicsSkirtStiffness", "physics", physicsSkirtStiffness, 0.0f, 10.0f, "Skirt stiffness");

        if (config.hasChanged()) {
            config.save();
        }
    }

    public static void reload() {
        load();
    }

    public static void save() {
        if (config == null) return;

        config.get("transform", "modelScale", 1.0f).set(modelScale);
        config.get("transform", "scaleX", 1.0f).set(scaleX);
        config.get("transform", "scaleY", 1.0f).set(scaleY);
        config.get("transform", "scaleZ", 1.0f).set(scaleZ);
        config.get("transform", "offsetX", 0.0f).set(offsetX);
        config.get("transform", "offsetY", 0.0f).set(offsetY);
        config.get("transform", "offsetZ", 0.0f).set(offsetZ);
        config.get("transform", "rotationX", 0.0f).set(rotationX);
        config.get("transform", "rotationY", 0.0f).set(rotationY);
        config.get("transform", "rotationZ", 0.0f).set(rotationZ);

        config.get("general", "modelFileName", "player_model.obj").set(modelFileName);
        config.get("general", "textureFileName", "player_texture.png").set(textureFileName);
        config.get("general", "skinningMode", SKINNING_AUTO).set(skinningMode);

        config.get("mmd", "vmdFileName", "").set(vmdFileName);
        config.get("mmd", "vmdCameraFileName", "").set(vmdCameraFileName);
        config.get("mmd", "vmdPlaybackSpeed", 30.0f).set(vmdPlaybackSpeed);
        config.get("mmd", "vmdLoop", true).set(vmdLoop);

        config.get("physics", "physicsMode", PHYSICS_SPRING).set(physicsMode);
        config.get("physics", "physicsGravity", -9.8f).set(physicsGravity);
        config.get("physics", "physicsStiffness", 1.0f).set(physicsStiffness);
        config.get("physics", "physicsDamping", 0.4f).set(physicsDamping);
        config.get("physics", "physicsWindX", 0.0f).set(physicsWindX);
        config.get("physics", "physicsWindY", 0.0f).set(physicsWindY);
        config.get("physics", "physicsWindZ", 0.0f).set(physicsWindZ);
        config.get("physics", "physicsWindStrength", 0.0f).set(physicsWindStrength);
        config.get("physics", "physicsFps", 60).set(physicsFps);
        config.get("physics", "physicsMaxSteps", 3).set(physicsMaxSteps);
        config.get("physics", "physicsCollisionRadius", 0.1f).set(physicsCollisionRadius);
        config.get("physics", "physicsHairStiffness", 0.5f).set(physicsHairStiffness);
        config.get("physics", "physicsSkirtStiffness", 0.3f).set(physicsSkirtStiffness);

        config.save();
    }
}
