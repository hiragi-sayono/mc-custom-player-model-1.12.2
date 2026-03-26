package hiragi_sayono.custommodelmod.gui;

import hiragi_sayono.custommodelmod.config.ModelConfig;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.render.CustomPlayerRenderer;
import hiragi_sayono.custommodelmod.render.GpuMeshRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * Model Config GUI - Category sub-page design
 * =============================================
 * Left sidebar: category buttons
 * Right area: sliders for selected category
 * Bottom: preview + save/reset
 */
public class GuiModelConfig extends GuiScreen {

    private final GuiScreen parentScreen;
    private ModelConfig cfg;

    // 繧ｫ繝・ざ繝ｪ
    private enum Page { TRANSFORM, TOON, PBR, OUTLINE, SHADOW, VMD, PHYSICS, MESHES }
    private Page currentPage = Page.TRANSFORM;

    private int scrollOffset = 0, maxScroll = 0;
    private int draggingSlider = -1;
    private GuiTextField editField = null;
    private int editingIndex = -1;

    // Layout
    private static final int SIDEBAR_W = 70;
    private static final int ROW_H = 22;
    private static final int BTN_PM_W = 14;
    private static final int VALUE_W = 48;
    private int contentL, contentR, contentT, contentB;
    private int sliderL, sliderR;

    // 繝懊ち繝ｳID
    private static final int BTN_BACK = 1;
    private static final int BTN_SAVE = 2;
    private static final int BTN_RESET = 3;
    private static final int BTN_PAGE_BASE = 10; // 10~16
    // 繝医げ繝ｫ: 50~
    private static final int BTN_TOGGLE_BASE = 50;
    // +/-: 1000+i*2, 1000+i*2+1
    private static final int BTN_PM_BASE = 1000;
    // 繝｡繝・す繝･: 2000+i
    private static final int BTN_MESH_BASE = 2000;
    private static final int BTN_MESH_ALL_ON = 3000;
    private static final int BTN_MESH_ALL_OFF = 3001;

    // 繧ｫ繝・ざ繝ｪ蛻･險ｭ螳夐・岼 {key, label, min, max, step}
    private static final String[][] TRANSFORM_ITEMS = {
        {"modelScale", "Scale",    "0.001", "10",  "0.001"},
        {"scaleX",     "Scale X",  "0.1",   "10",  "0.01"},
        {"scaleY",     "Scale Y",  "0.1",   "10",  "0.01"},
        {"scaleZ",     "Scale Z",  "0.1",   "10",  "0.01"},
        {"offsetX",    "Offset X", "-5",    "5",   "0.01"},
        {"offsetY",    "Offset Y", "-5",    "5",   "0.01"},
        {"offsetZ",    "Offset Z", "-5",    "5",   "0.01"},
        {"rotationX",  "Rot X",    "-180",  "180", "1"},
        {"rotationY",  "Rot Y",    "-180",  "180", "1"},
        {"rotationZ",  "Rot Z",    "-180",  "180", "1"},
    };
    private static final String[][] TOON_ITEMS = {
        {"toonLevels",       "Levels",      "2",   "10",  "1"},
        {"shadowBrightness", "Shadow",      "0",   "1",   "0.05"},
        {"rimPower",         "Rim Power",   "0",   "2",   "0.05"},
        {"rimColorR",        "Rim R",       "0",   "1",   "0.05"},
        {"rimColorG",        "Rim G",       "0",   "1",   "0.05"},
        {"rimColorB",        "Rim B",       "0",   "1",   "0.05"},
        {"specularPower",    "Spec Sharp",  "1",   "256", "1"},
        {"specularStrength", "Spec Str",    "0",   "2",   "0.05"},
    };
    private static final String[][] PBR_ITEMS = {
        {"metallic",     "Metallic",     "0",   "1",  "0.05"},
        {"roughness",    "Roughness",    "0",   "1",  "0.05"},
        {"reflectivity", "Reflectivity", "0",   "1",  "0.05"},
        {"glossiness",   "Glossiness",   "0",   "1",  "0.05"},
        {"ambient",      "Ambient",      "0",   "1",  "0.05"},
        {"emission",     "Emission",     "0",   "1",  "0.05"},
        {"fresnelPower", "Fresnel",      "0.5", "10", "0.5"},
        {"saturation",   "Saturation",   "0",   "2",  "0.05"},
    };
    private static final String[][] OUTLINE_ITEMS = {
        {"outlineWidth",         "Width",       "0.001", "0.2", "0.002"},
        {"outlineColorR",        "Color R",     "0",     "1",   "0.05"},
        {"outlineColorG",        "Color G",     "0",     "1",   "0.05"},
        {"outlineColorB",        "Color B",     "0",     "1",   "0.05"},
        {"outlineTexBrightness", "Tex Bright",  "0",     "1",   "0.05"},
        {"outlineAlphaThreshold","Alpha Cut",   "0",     "1",   "0.05"},
    };
    private static final String[][] SHADOW_ITEMS = {
        {"shadowRadius", "Radius", "0.1", "2", "0.05"},
        {"shadowAlpha",  "Alpha",  "0",   "1", "0.05"},
    };
    private static final String[][] VMD_ITEMS = {
        {"vmdPlaybackSpeed", "Speed",     "1",    "120", "5"},
        {"cameraScale",      "Cam Scale", "0.01", "10",  "0.1"},
        {"cameraOffsetX",    "Cam X",     "-10",  "10",  "0.1"},
        {"cameraOffsetY",    "Cam Y",     "-10",  "10",  "0.1"},
        {"cameraOffsetZ",    "Cam Z",     "-10",  "10",  "0.1"},
        {"cameraOffsetYaw",  "Cam Yaw",   "-180", "180", "5"},
    };
    private static final String[][] PHYSICS_ITEMS = {
        {"physicsGravity",         "Gravity",     "-50", "50",  "0.1"},
        {"physicsStiffness",       "Stiffness",   "0",   "10",  "0.05"},
        {"physicsDamping",         "Damping",     "0",   "1",   "0.01"},
        {"physicsWindStrength",    "Wind Str",    "0",   "10",  "0.05"},
        {"physicsWindX",           "Wind X",      "-10", "10",  "0.1"},
        {"physicsWindY",           "Wind Y",      "-10", "10",  "0.1"},
        {"physicsWindZ",           "Wind Z",      "-10", "10",  "0.1"},
        {"physicsFps",             "Physics FPS", "30",  "120", "1"},
        {"physicsMaxSteps",        "Max Steps",   "1",   "10",  "1"},
        {"physicsCollisionRadius", "Coll Radius", "0",   "1",   "0.01"},
        {"physicsHairStiffness",   "Hair Stiff",  "0",   "10",  "0.05"},
        {"physicsSkirtStiffness",  "Skirt Stiff", "0",   "10",  "0.05"},
    };

    // 繧ｫ繝・ざ繝ｪ蛻･繝医げ繝ｫ {configField, label}
    private static final String[][] TRANSFORM_TOGGLES = {
        {"objAxisMode","Axis"},
        {"renderArmor","Armor"},
        {"renderItem","Item"},
        {"skinningMode","Skin"}
    };
    private static final String[][] TOON_TOGGLES = {{"toonEnabled","Toon"},{"specularEnabled","Specular"}};
    private static final String[][] OUTLINE_TOGGLES = {{"outlineEnabled","Outline"},{"outlineFromTexture","Tex OL"},{"outlineDistanceFade","Dist Fade"}};
    private static final String[][] SHADOW_TOGGLES = {{"shadowMode","Shadow"}};
    private static final String[][] VMD_TOGGLES = {{"vmdLoop","Loop"},{"cameraEnabled","Camera"}};
    private static final String[][] PHYSICS_TOGGLES = {{"physicsMode","Physics"}};

    public GuiModelConfig(GuiScreen parent, ModelConfig config) {
        this.parentScreen = parent;
        this.cfg = config;
    }

    @Override
    public void initGui() {
        contentL = SIDEBAR_W + 4;
        contentR = width - 4;
        contentT = 20;
        contentB = height - 30;
        sliderL = contentL + 80 + BTN_PM_W + 2;
        sliderR = contentR - BTN_PM_W - VALUE_W - 6;
        rebuildButtons();
    }

    private void rebuildButtons() {
        buttonList.clear();
        int bh = 14;

        // 繧ｵ繧､繝峨ヰ繝ｼ 繧ｫ繝・ざ繝ｪ繝懊ち繝ｳ
        String[] pageNames = {"Transform","Toon","PBR","Outline","Shadow","VMD/Cam","Physics","Meshes"};
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            boolean sel = pages[i] == currentPage;
            buttonList.add(new GuiButton(BTN_PAGE_BASE + i, 2, 20 + i * 18, SIDEBAR_W - 4, 16,
                    (sel ? "\u00a7e\u00a7l" : "\u00a77") + pageNames[i]));
        }

        // 荳企Κ: Back + Save + Reset
        buttonList.add(new GuiButton(BTN_BACK, 2, 2, 40, 16, "\u2190Back"));
        buttonList.add(new GuiButton(BTN_SAVE, width - 130, 2, 40, 16, "\u00a7aSave"));
        buttonList.add(new GuiButton(BTN_RESET, width - 86, 2, 40, 16, "\u00a7cReset"));

        // 繧ｫ繝・ざ繝ｪ蛻･縺ｮ繝医げ繝ｫ縺ｨ繧ｹ繝ｩ繧､繝繝ｼ+/-
        if (currentPage == Page.MESHES) {
            ModelData model = ModelManager.getModel();
            if (model != null) {
                buttonList.add(new GuiButton(BTN_MESH_ALL_ON, contentL, contentT, 50, bh, "\u00a7aAll ON"));
                buttonList.add(new GuiButton(BTN_MESH_ALL_OFF, contentL + 54, contentT, 50, bh, "\u00a7cAll OFF"));
                for (int i = 0; i < model.meshes.size(); i++) {
                    boolean vis = model.meshes.get(i).visible;
                    buttonList.add(new GuiButton(BTN_MESH_BASE + i, contentL, 0, 32, ROW_H - 2,
                            vis ? "\u00a7aON" : "\u00a7cOFF"));
                }
            }
        } else {
            // 繝医げ繝ｫ繝懊ち繝ｳ
            String[][] toggles = getToggles();
            if (toggles != null) {
                for (int i = 0; i < toggles.length; i++) {
                    String label;
                    if (toggles[i][0].equals("objAxisMode")) {
                        int mode = cfg.objAxisMode;
                        String modeName = mode < AXIS_MODE_NAMES.length ? AXIS_MODE_NAMES[mode] : "?";
                        label = "Axis:\u00a7e" + modeName;
                    } else if (toggles[i][0].equals("skinningMode")) {
                        int mode = cfg.skinningMode;
                        String modeName = mode >= 0 && mode < SKINNING_MODE_NAMES.length ? SKINNING_MODE_NAMES[mode] : "?";
                        label = "Skin:\u00a7e" + modeName;
                    } else if (toggles[i][0].equals("physicsMode")) {
                        int mode = cfg.physicsMode;
                        String modeName = mode >= 0 && mode < PHYSICS_MODE_NAMES.length ? PHYSICS_MODE_NAMES[mode] : "?";
                        label = "Physics:\u00a7e" + modeName;
                    } else if (toggles[i][0].equals("shadowMode")) {
                        String[] shadowNames = {"OFF", "Circle", "Model"};
                        label = toggles[i][1] + ":\u00a7e" + shadowNames[cfg.shadowMode % 3];
                    } else {
                        boolean val = getToggleValue(toggles[i][0]);
                        label = toggles[i][1] + ":" + (val ? "\u00a7aON" : "\u00a7cOFF");
                    }
                    buttonList.add(new GuiButton(BTN_TOGGLE_BASE + i, contentL + i * 68, contentT, 64, bh, label));
                }
            }
            // +/- 繝懊ち繝ｳ
            String[][] items = getItems();
            if (items != null) {
                for (int i = 0; i < items.length; i++) {
                    buttonList.add(new GuiButton(BTN_PM_BASE + i*2,   contentL + 80, 0, BTN_PM_W, ROW_H-2, "-"));
                    buttonList.add(new GuiButton(BTN_PM_BASE + i*2+1, sliderR + 2,   0, BTN_PM_W, ROW_H-2, "+"));
                }
            }
        }
    }

    // ===================================================================
    // 謠冗判
    // ===================================================================

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();

        // 繧ｿ繧､繝医Ν
        String title = cfg.modelPath;
        if (title.length() > 30) title = "..." + title.substring(title.length() - 27);
        drawCenteredString(fontRenderer, "\u00a7l" + title, width / 2, 4, 0xFFFFFF);

        // 繧ｵ繧､繝峨ヰ繝ｼ閭梧勹
        drawRect(0, 18, SIDEBAR_W, height, 0x80111111);
        // 繧ｳ繝ｳ繝・Φ繝・レ譎ｯ
        drawRect(contentL - 2, contentT - 2, contentR + 2, contentB + 2, 0x40000000);

        if (currentPage == Page.MESHES) {
            drawMeshesPage(mx, my);
        } else {
            drawSlidersPage(mx, my);
        }

        // Config saved marker
        if (cfg.hasConfigFile()) {
            drawString(fontRenderer, "\u00a72\u2714", width - 42, 5, 0x44AA44);
        }

        super.drawScreen(mx, my, pt);
    }

    private void drawSlidersPage(int mx, int my) {
        String[][] items = getItems();
        if (items == null) return;

        String[][] toggles = getToggles();
        int toggleH = (toggles != null && toggles.length > 0) ? 18 : 0;
        int startY = contentT + toggleH + 2;
        maxScroll = Math.max(0, items.length * ROW_H - (contentB - startY));

        // +/-繝懊ち繝ｳ菴咲ｽｮ譖ｴ譁ｰ
        for (GuiButton btn : buttonList) {
            if (btn.id >= BTN_PM_BASE && btn.id < BTN_MESH_BASE) {
                int idx = (btn.id - BTN_PM_BASE) / 2;
                boolean isMinus = (btn.id - BTN_PM_BASE) % 2 == 0;
                int y = startY + idx * ROW_H - scrollOffset;
                btn.y = y + 1;
                if (isMinus) btn.x = contentL + 80;
                else btn.x = sliderR + 2;
                btn.visible = (y >= startY - ROW_H && y < contentB);
            }
        }

        for (int i = 0; i < items.length; i++) {
            int y = startY + i * ROW_H - scrollOffset;
            if (y < startY - ROW_H || y >= contentB) continue;

            String key = items[i][0], label = items[i][1];
            float min = Float.parseFloat(items[i][2]), max = Float.parseFloat(items[i][3]);
            float val = getVal(key);
            float ratio = Math.max(0, Math.min(1, (val - min) / (max - min)));

            // 繝ｩ繝吶Ν
            drawString(fontRenderer, label, contentL + 2, y + 6, 0xCCCCCC);

            // 繧ｹ繝ｩ繧､繝繝ｼ
            drawRect(sliderL, y+3, sliderR, y+ROW_H-3, 0xFF1A1A1A);
            int fillX = sliderL + (int)(ratio * (sliderR - sliderL));
            drawRect(sliderL, y+3, fillX, y+ROW_H-3, getBarColor(key));
            drawRect(fillX-1, y+1, fillX+1, y+ROW_H-1, 0xFFFFFFFF);

            // 蛟､
            int valX = sliderR + BTN_PM_W + 4;
            if (editingIndex == i && editField != null) {
                editField.x = valX; editField.y = y+2; editField.width = VALUE_W-2;
                editField.drawTextBox();
            } else {
                drawString(fontRenderer, fmtVal(key, val), valX, y+6, 0xFFFFFF);
            }
        }
    }

    private void drawMeshesPage(int mx, int my) {
        ModelData model = ModelManager.getModel();
        if (model == null || model.meshes.isEmpty()) {
            drawCenteredString(fontRenderer, "No model loaded", (contentL+contentR)/2, contentT+30, 0x666666);
            return;
        }
        int startY = contentT + 20;
        int meshCount = model.meshes.size();
        maxScroll = Math.max(0, meshCount * ROW_H - (contentB - startY));

        int vis = 0, hid = 0;
        for (int i = 0; i < meshCount; i++) {
            ModelData.Mesh mesh = model.meshes.get(i);
            int y = startY + i * ROW_H - scrollOffset;
            if (mesh.visible) vis++; else hid++;

            // 繝懊ち繝ｳ菴咲ｽｮ譖ｴ譁ｰ
            for (GuiButton btn : buttonList) {
                if (btn.id == BTN_MESH_BASE + i) {
                    btn.y = y + 1; btn.visible = (y >= startY - ROW_H && y < contentB);
                    btn.displayString = mesh.visible ? "\u00a7aON" : "\u00a7cOFF";
                }
            }
            if (y < startY - ROW_H || y >= contentB) continue;
            if (i % 2 == 0) drawRect(contentL, y, contentR, y + ROW_H, 0x10FFFFFF);

            int nameColor = mesh.visible ? 0xFFFFFF : 0x666666;
            String name = mesh.name != null && !mesh.name.isEmpty() ? mesh.name : "(mesh_" + i + ")";
            int maxW = contentR - contentL - 140;
            if (fontRenderer.getStringWidth(name) > maxW) {
                while (fontRenderer.getStringWidth(name) > maxW && name.length() > 3) name = name.substring(0, name.length()-1);
                name += "..";
            }
            drawString(fontRenderer, name, contentL + 38, y + 6, nameColor);
            drawString(fontRenderer, String.valueOf(mesh.vertexCount), contentR - 80, y + 6, 0x888888);
            drawString(fontRenderer, String.valueOf(mesh.triangleCount), contentR - 40, y + 6, 0x888888);
        }
        drawString(fontRenderer, "\u00a7aVis:" + vis + " \u00a7cHid:" + hid, contentL, contentB + 2, 0xAAAAAA);
    }

    // ===================================================================
    // 蜈･蜉・    // ===================================================================

    @Override
    protected void actionPerformed(GuiButton btn) {
        // 繝壹・繧ｸ蛻・崛
        if (btn.id >= BTN_PAGE_BASE && btn.id < BTN_PAGE_BASE + Page.values().length) {
            currentPage = Page.values()[btn.id - BTN_PAGE_BASE];
            scrollOffset = 0; commitEdit(); rebuildButtons(); return;
        }
        switch (btn.id) {
            case BTN_BACK: mc.displayGuiScreen(parentScreen); return;
            case BTN_SAVE: cfg.applyToGlobal(); cfg.applyVisibilityToModel(ModelManager.getModel()); cfg.save(); return;
            case BTN_RESET: cfg.resetToDefaults(); cfg.hiddenMeshes.clear(); cfg.applyToGlobal();
                cfg.applyVisibilityToModel(ModelManager.getModel()); commitEdit(); rebuildButtons(); return;
        }
        // 繝医げ繝ｫ
        if (btn.id >= BTN_TOGGLE_BASE && btn.id < BTN_TOGGLE_BASE + 10) {
            String[][] toggles = getToggles();
            if (toggles != null) {
                int ti = btn.id - BTN_TOGGLE_BASE;
                if (ti < toggles.length) {
                    toggleValue(toggles[ti][0]);
                    cfg.applyToGlobal();
                    // Reload model when axis mode changes.
                    if (toggles[ti][0].equals("objAxisMode")) {
                        ModelManager.reloadModel(true);
                        CustomPlayerRenderer.reloadTexture();
                        GpuMeshRenderer.cleanup();
                    }
                    rebuildButtons(); return;
                }
            }
        }
        // +/-
        if (btn.id >= BTN_PM_BASE && btn.id < BTN_MESH_BASE) {
            String[][] items = getItems();
            if (items != null) {
                int idx = (btn.id - BTN_PM_BASE) / 2;
                boolean plus = (btn.id - BTN_PM_BASE) % 2 == 1;
                if (idx < items.length) {
                    float step = Float.parseFloat(items[idx][4]);
                    float min = Float.parseFloat(items[idx][2]), max = Float.parseFloat(items[idx][3]);
                    float val = getVal(items[idx][0]);
                    val = plus ? val + step : val - step;
                    setVal(items[idx][0], Math.max(min, Math.min(max, val)));
                    cfg.applyToGlobal();
                }
            }
            return;
        }
        // 繝｡繝・す繝･
        if (btn.id >= BTN_MESH_BASE && btn.id < BTN_MESH_ALL_ON) {
            int idx = btn.id - BTN_MESH_BASE;
            ModelData model = ModelManager.getModel();
            if (model != null && idx < model.meshes.size()) {
                ModelData.Mesh mesh = model.meshes.get(idx);
                mesh.visible = !mesh.visible;
                if (mesh.visible) cfg.hiddenMeshes.remove(mesh.name);
                else cfg.hiddenMeshes.add(mesh.name);
                rebuildButtons();
            }
            return;
        }
        if (btn.id == BTN_MESH_ALL_ON || btn.id == BTN_MESH_ALL_OFF) {
            boolean on = btn.id == BTN_MESH_ALL_ON;
            ModelData model = ModelManager.getModel();
            if (model != null) {
                for (ModelData.Mesh m : model.meshes) {
                    m.visible = on;
                    if (on) cfg.hiddenMeshes.remove(m.name); else cfg.hiddenMeshes.add(m.name);
                }
            }
            GpuMeshRenderer.cleanup();
            rebuildButtons();
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);
        if (editField != null) editField.mouseClicked(mx, my, btn);
        if (currentPage != Page.MESHES && btn == 0 && mx >= sliderL && mx <= sliderR && my >= contentT && my < contentB) {
            int idx = getSliderIdx(my);
            if (idx >= 0) { draggingSlider = idx; updateSlider(idx, mx); }
        }
        // Click value box to edit numeric value.
        int valX = sliderR + BTN_PM_W + 4;
        if (currentPage != Page.MESHES && btn == 0 && mx >= valX && mx < valX + VALUE_W && my >= contentT && my < contentB) {
            int idx = getSliderIdx(my);
            if (idx >= 0) startEditing(idx);
        }
    }

    @Override protected void mouseReleased(int mx, int my, int btn) { super.mouseReleased(mx, my, btn); draggingSlider = -1; }
    @Override protected void mouseClickMove(int mx, int my, int btn, long t) { if (draggingSlider >= 0) updateSlider(draggingSlider, mx); }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int s = Mouse.getEventDWheel();
        if (s != 0) { scrollOffset += s > 0 ? -ROW_H*2 : ROW_H*2; scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset)); }
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (editField != null && editField.isFocused()) {
            if (key == 28) { commitEdit(); return; }
            if (key == 1) { editField = null; editingIndex = -1; return; }
            editField.textboxKeyTyped(c, key); return;
        }
        if (key == 1) { mc.displayGuiScreen(parentScreen); return; }
        super.keyTyped(c, key);
    }

    @Override public void updateScreen() { if (editField != null) editField.updateCursorCounter(); }
    @Override public boolean doesGuiPauseGame() { return false; }

    // ===================================================================
    // 繧ｹ繝ｩ繧､繝繝ｼ & 蜈･蜉・    // ===================================================================

    private int getSliderIdx(int my) {
        String[][] items = getItems();
        if (items == null) return -1;
        String[][] toggles = getToggles();
        int startY = contentT + ((toggles != null && toggles.length > 0) ? 20 : 2);
        for (int i = 0; i < items.length; i++) {
            int y = startY + i * ROW_H - scrollOffset;
            if (my >= y && my < y + ROW_H) return i;
        }
        return -1;
    }

    private void updateSlider(int idx, int mx) {
        String[][] items = getItems();
        if (items == null || idx >= items.length) return;
        float min = Float.parseFloat(items[idx][2]), max = Float.parseFloat(items[idx][3]);
        float step = Float.parseFloat(items[idx][4]);
        float ratio = Math.max(0, Math.min(1, (float)(mx - sliderL) / (sliderR - sliderL)));
        float val = Math.round((min + ratio * (max - min)) / step) * step;
        setVal(items[idx][0], Math.max(min, Math.min(max, val)));
        cfg.applyToGlobal();
    }

    private void startEditing(int idx) {
        commitEdit();
        String[][] items = getItems();
        if (items == null || idx >= items.length) return;
        editingIndex = idx;
        editField = new GuiTextField(999, fontRenderer, 0, 0, VALUE_W-2, ROW_H-4);
        editField.setMaxStringLength(12);
        editField.setText(fmtVal(items[idx][0], getVal(items[idx][0])));
        editField.setFocused(true);
    }

    private void commitEdit() {
        if (editField != null && editingIndex >= 0) {
            String[][] items = getItems();
            if (items != null && editingIndex < items.length) {
                try {
                    float val = Float.parseFloat(editField.getText().trim());
                    float min = Float.parseFloat(items[editingIndex][2]), max = Float.parseFloat(items[editingIndex][3]);
                    setVal(items[editingIndex][0], Math.max(min, Math.min(max, val)));
                    cfg.applyToGlobal();
                } catch (NumberFormatException ignored) {}
            }
        }
        editField = null; editingIndex = -1;
    }

    // ===================================================================
    // 繝・・繧ｿ繧｢繧ｯ繧ｻ繧ｹ
    // ===================================================================

    private String[][] getItems() {
        switch (currentPage) {
            case TRANSFORM: return TRANSFORM_ITEMS;
            case TOON: return TOON_ITEMS;
            case PBR: return PBR_ITEMS;
            case OUTLINE: return OUTLINE_ITEMS;
            case SHADOW: return SHADOW_ITEMS;
            case VMD: return VMD_ITEMS;
            case PHYSICS: return PHYSICS_ITEMS;
            default: return null;
        }
    }

    private String[][] getToggles() {
        switch (currentPage) {
            case TRANSFORM: return TRANSFORM_TOGGLES;
            case TOON: return TOON_TOGGLES;
            case OUTLINE: return OUTLINE_TOGGLES;
            case SHADOW: return SHADOW_TOGGLES;
            case VMD: return VMD_TOGGLES;
            case PHYSICS: return PHYSICS_TOGGLES;
            default: return null;
        }
    }

    private static final String[] AXIS_MODE_NAMES = {"Auto", "Y-up", "Z-up", "Z-up inv", "X-up"};
    private static final String[] SKINNING_MODE_NAMES = {"Auto", "CPU", "GPU Pal", "GPU Tex"};
    private static final String[] PHYSICS_MODE_NAMES = {"Off", "Spring", "Full"};

    private boolean getToggleValue(String key) {
        switch (key) {
            case "toonEnabled": return cfg.toonEnabled;
            case "specularEnabled": return cfg.specularEnabled;
            case "outlineEnabled": return cfg.outlineEnabled;
            case "outlineFromTexture": return cfg.outlineFromTexture;
            case "outlineDistanceFade": return cfg.outlineDistanceFade;
            case "shadowMode": return cfg.shadowMode > 0;
            case "vmdLoop": return cfg.vmdLoop;
            case "cameraEnabled": return cfg.cameraEnabled;
            case "renderArmor": return cfg.renderArmor;
            case "renderItem": return cfg.renderItem;
            case "skinningMode": return cfg.skinningMode != ModConfig.SKINNING_CPU;
            case "physicsMode": return cfg.physicsMode != ModConfig.PHYSICS_OFF;
            case "objAxisMode": return cfg.objAxisMode > 0; // 陦ｨ遉ｺ逕ｨ (Auto莉･螟・ON逧・｡ｨ遉ｺ)
            default: return false;
        }
    }

    private void toggleValue(String key) {
        switch (key) {
            case "toonEnabled": cfg.toonEnabled = !cfg.toonEnabled; break;
            case "specularEnabled": cfg.specularEnabled = !cfg.specularEnabled; break;
            case "outlineEnabled": cfg.outlineEnabled = !cfg.outlineEnabled; break;
            case "outlineFromTexture": cfg.outlineFromTexture = !cfg.outlineFromTexture; break;
            case "outlineDistanceFade": cfg.outlineDistanceFade = !cfg.outlineDistanceFade; break;
            case "shadowMode": cfg.shadowMode = (cfg.shadowMode + 1) % 3; break;
            case "vmdLoop": cfg.vmdLoop = !cfg.vmdLoop; break;
            case "cameraEnabled": cfg.cameraEnabled = !cfg.cameraEnabled; break;
            case "renderArmor": cfg.renderArmor = !cfg.renderArmor; break;
            case "renderItem": cfg.renderItem = !cfg.renderItem; break;
            case "skinningMode": cfg.skinningMode = (cfg.skinningMode + 1) % 4; break;
            case "physicsMode": cfg.physicsMode = (cfg.physicsMode + 1) % 3; break;
            case "objAxisMode": cfg.objAxisMode = (cfg.objAxisMode + 1) % 5; break;
        }
    }

    private float getVal(String k) {
        switch(k) {
            case "modelScale": return cfg.modelScale;
            case "scaleX": return cfg.scaleX; case "scaleY": return cfg.scaleY; case "scaleZ": return cfg.scaleZ;
            case "offsetX": return cfg.offsetX; case "offsetY": return cfg.offsetY; case "offsetZ": return cfg.offsetZ;
            case "rotationX": return cfg.rotationX; case "rotationY": return cfg.rotationY; case "rotationZ": return cfg.rotationZ;
            case "toonLevels": return cfg.toonLevels; case "shadowBrightness": return cfg.shadowBrightness;
            case "rimPower": return cfg.rimPower;
            case "rimColorR": return cfg.rimColorR; case "rimColorG": return cfg.rimColorG; case "rimColorB": return cfg.rimColorB;
            case "specularPower": return cfg.specularPower; case "specularStrength": return cfg.specularStrength;
            case "metallic": return cfg.metallic; case "roughness": return cfg.roughness;
            case "reflectivity": return cfg.reflectivity; case "glossiness": return cfg.glossiness;
            case "ambient": return cfg.ambient; case "emission": return cfg.emission;
            case "fresnelPower": return cfg.fresnelPower; case "saturation": return cfg.saturation;
            case "outlineWidth": return cfg.outlineWidth;
            case "outlineColorR": return cfg.outlineColorR; case "outlineColorG": return cfg.outlineColorG; case "outlineColorB": return cfg.outlineColorB;
            case "outlineTexBrightness": return cfg.outlineTexBrightness; case "outlineAlphaThreshold": return cfg.outlineAlphaThreshold;
            case "shadowRadius": return cfg.shadowRadius; case "shadowAlpha": return cfg.shadowAlpha;
            case "vmdPlaybackSpeed": return cfg.vmdPlaybackSpeed; case "cameraScale": return cfg.cameraScale;
            case "cameraOffsetX": return cfg.cameraOffsetX; case "cameraOffsetY": return cfg.cameraOffsetY; case "cameraOffsetZ": return cfg.cameraOffsetZ;
            case "cameraOffsetYaw": return cfg.cameraOffsetYaw;
            case "physicsGravity": return cfg.physicsGravity;
            case "physicsStiffness": return cfg.physicsStiffness;
            case "physicsDamping": return cfg.physicsDamping;
            case "physicsWindX": return cfg.physicsWindX; case "physicsWindY": return cfg.physicsWindY; case "physicsWindZ": return cfg.physicsWindZ;
            case "physicsWindStrength": return cfg.physicsWindStrength;
            case "physicsFps": return cfg.physicsFps;
            case "physicsMaxSteps": return cfg.physicsMaxSteps;
            case "physicsCollisionRadius": return cfg.physicsCollisionRadius;
            case "physicsHairStiffness": return cfg.physicsHairStiffness;
            case "physicsSkirtStiffness": return cfg.physicsSkirtStiffness;
            default: return 0;
        }
    }

    private void setVal(String k, float v) {
        switch(k) {
            case "modelScale": cfg.modelScale=v; break;
            case "scaleX": cfg.scaleX=v; break; case "scaleY": cfg.scaleY=v; break; case "scaleZ": cfg.scaleZ=v; break;
            case "offsetX": cfg.offsetX=v; break; case "offsetY": cfg.offsetY=v; break; case "offsetZ": cfg.offsetZ=v; break;
            case "rotationX": cfg.rotationX=v; break; case "rotationY": cfg.rotationY=v; break; case "rotationZ": cfg.rotationZ=v; break;
            case "toonLevels": cfg.toonLevels=(int)v; break; case "shadowBrightness": cfg.shadowBrightness=v; break;
            case "rimPower": cfg.rimPower=v; break;
            case "rimColorR": cfg.rimColorR=v; break; case "rimColorG": cfg.rimColorG=v; break; case "rimColorB": cfg.rimColorB=v; break;
            case "specularPower": cfg.specularPower=v; break; case "specularStrength": cfg.specularStrength=v; break;
            case "metallic": cfg.metallic=v; break; case "roughness": cfg.roughness=v; break;
            case "reflectivity": cfg.reflectivity=v; break; case "glossiness": cfg.glossiness=v; break;
            case "ambient": cfg.ambient=v; break; case "emission": cfg.emission=v; break;
            case "fresnelPower": cfg.fresnelPower=v; break; case "saturation": cfg.saturation=v; break;
            case "outlineWidth": cfg.outlineWidth=v; break;
            case "outlineColorR": cfg.outlineColorR=v; break; case "outlineColorG": cfg.outlineColorG=v; break; case "outlineColorB": cfg.outlineColorB=v; break;
            case "outlineTexBrightness": cfg.outlineTexBrightness=v; break; case "outlineAlphaThreshold": cfg.outlineAlphaThreshold=v; break;
            case "shadowRadius": cfg.shadowRadius=v; break; case "shadowAlpha": cfg.shadowAlpha=v; break;
            case "vmdPlaybackSpeed": cfg.vmdPlaybackSpeed=v; break; case "cameraScale": cfg.cameraScale=v; break;
            case "cameraOffsetX": cfg.cameraOffsetX=v; break; case "cameraOffsetY": cfg.cameraOffsetY=v; break; case "cameraOffsetZ": cfg.cameraOffsetZ=v; break;
            case "cameraOffsetYaw": cfg.cameraOffsetYaw=v; break;
            case "physicsGravity": cfg.physicsGravity=v; break;
            case "physicsStiffness": cfg.physicsStiffness=v; break;
            case "physicsDamping": cfg.physicsDamping=v; break;
            case "physicsWindX": cfg.physicsWindX=v; break; case "physicsWindY": cfg.physicsWindY=v; break; case "physicsWindZ": cfg.physicsWindZ=v; break;
            case "physicsWindStrength": cfg.physicsWindStrength=v; break;
            case "physicsFps": cfg.physicsFps=(int)v; break;
            case "physicsMaxSteps": cfg.physicsMaxSteps=(int)v; break;
            case "physicsCollisionRadius": cfg.physicsCollisionRadius=v; break;
            case "physicsHairStiffness": cfg.physicsHairStiffness=v; break;
            case "physicsSkirtStiffness": cfg.physicsSkirtStiffness=v; break;
        }
    }

    private int getBarColor(String k) {
        if (k.endsWith("R") && (k.contains("Color")||k.contains("rim"))) return 0xCC993333;
        if (k.endsWith("G") && (k.contains("Color")||k.contains("rim"))) return 0xCC339933;
        if (k.endsWith("B") && (k.contains("Color")||k.contains("rim"))) return 0xCC333399;
        return 0xCC336699;
    }

    private String fmtVal(String k, float v) {
        if (k.equals("toonLevels")) return String.valueOf((int)v);
        if (k.equals("physicsFps") || k.equals("physicsMaxSteps")) return String.valueOf((int)v);
        if (Math.abs(v) >= 100) return String.format("%.0f", v);
        if (Math.abs(v) >= 10) return String.format("%.1f", v);
        return String.format("%.3f", v);
    }
}
