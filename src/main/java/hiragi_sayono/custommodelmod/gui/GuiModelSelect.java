package hiragi_sayono.custommodelmod.gui;

import hiragi_sayono.custommodelmod.CustomModelMod;
import hiragi_sayono.custommodelmod.config.ModelConfig;
import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.BoneMapping;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.model.mmd.ActionAnimator;
import hiragi_sayono.custommodelmod.model.mmd.VmdLoader;
import hiragi_sayono.custommodelmod.render.CameraMotionHandler;
import hiragi_sayono.custommodelmod.render.CustomPlayerRenderer;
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

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * モデル選択 & モーション設定GUI (タブ式)
 * ========================================
 *
 * ■ タブ構成:
 *   [モデル選択] [モーション設定] [ダンス&カメラ]
 *
 * ■ Tab 1: モデル選択
 *   左: モデルリスト (フォルダ対応, 検索, スクロール)
 *   右: 3Dプレビュー (ドラッグ回転, ズーム)
 *   下: 適用, スケール, トゥーン/アウトライン
 *
 * ■ Tab 2: モーション設定
 *   Minecraftアクション(歩行,攻撃,ジャンプ等) ごとにVMDファイルを割り当て
 *   ボーンマッピング(head→頭 等)の確認・編集
 *
 * ■ Tab 3: ダンス & カメラ
 *   ダンスVMD / カメラVMDの選択・再生制御
 *   再生/停止/フレーム/速度/ループ設定
 *   カメラON/OFF
 */
public class GuiModelSelect extends GuiScreen {

    // ===================================================================
    // タブ管理
    // ===================================================================

    private enum Tab { MODEL, MOTION, DANCE, BONEMAP }
    private Tab currentTab = Tab.MODEL;

    // ボタンID帯域 (タブごとに100番台で分離)
    private static final int BTN_TAB_MODEL = 10;
    private static final int BTN_TAB_MOTION = 11;
    private static final int BTN_TAB_DANCE = 12;
    private static final int BTN_TAB_BONEMAP = 14;
    private static final int BTN_CLOSE = 13;

    // Tab1: モデル選択
    private static final int BTN_APPLY = 101;
    private static final int BTN_TOON = 102;
    private static final int BTN_OUTLINE = 103;
    private static final int BTN_SCALE_DN = 104;
    private static final int BTN_SCALE_UP = 105;
    private static final int BTN_REFRESH = 106;
    private static final int BTN_CONFIG = 107;
    private static final int BTN_REMOVE = 108;

    // Tab2: モーション設定 (200+アクションインデックス)
    private static final int BTN_ACTION_BASE = 200;      // 200~207: VMD次へ
    private static final int BTN_ACTION_PREV_BASE = 230;  // 230~237: VMD前へ
    private static final int BTN_ACTION_CLR_BASE = 210;   // 210~217: クリアボタン
    private static final int BTN_AUTOMAP = 220;
    private static final int BTN_SAVE_MAPPING = 221;

    // Tab3: ダンス&カメラ
    private static final int BTN_DANCE_SELECT = 301;
    private static final int BTN_DANCE_PLAY = 302;
    private static final int BTN_DANCE_STOP = 303;
    private static final int BTN_DANCE_LOOP = 304;
    private static final int BTN_DANCE_SPD_DN = 305;
    private static final int BTN_DANCE_SPD_UP = 306;
    private static final int BTN_CAM_SELECT = 310;
    private static final int BTN_CAM_TOGGLE = 311;
    private static final int BTN_DANCE_MODE = 312;
    private static final int BTN_DANCE_PREV = 313;
    private static final int BTN_DANCE_NEXT = 314;
    private static final int BTN_CAM_PREV = 315;
    private static final int BTN_CAM_NEXT = 316;
    private static final int BTN_FRAME_BACK = 317;
    private static final int BTN_FRAME_FWD = 318;

    // Tab4: ボーンマッピング
    private static final int BTN_BONE_PART_BASE = 400;      // 400~405: パーツ選択 <
    private static final int BTN_BONE_PART_NEXT_BASE = 410;  // 410~415: パーツ選択 >
    private static final int BTN_BONE_AUTOMAP = 420;
    private static final int BTN_BONE_SAVE = 421;
    private static final int BTN_BONE_RESET = 422;

    // ===================================================================
    // Tab1: モデル選択
    // ===================================================================

    private List<ModelScanner.ModelEntry> modelEntries = new ArrayList<>();
    private List<ModelScanner.ModelEntry> filteredEntries = new ArrayList<>();
    private int selectedModelIndex = -1;
    private int listScrollOffset = 0;
    private int listVisibleRows = 10;
    private GuiTextField searchField;

    // プレビュー
    private ModelData previewModel = null;
    private float previewRotY = 30, previewRotX = -15, previewZoom = 1;
    private boolean dragging = false;
    private int dragSX, dragSY;
    private float dragSRY, dragSRX;

    // レイアウト
    private int listL, listT, listR, listB;
    private int pvL, pvT, pvR, pvB;
    private int rowH = 18;
    private int tabY, contentY;

    // ===================================================================
    // Tab2: モーション設定
    // ===================================================================

    /** アクション名の日本語表示 */
    private static final String[] ACTION_LABELS = {
        "待機 (idle)", "歩行 (walk)", "ダッシュ (run)", "スニーク (sneak)",
        "攻撃 (attack)", "ジャンプ (jump)", "水泳 (swim)", "ダンス (dance)"
    };

    /** 各アクションに選択中のVMDファイルインデックス */
    private int[] actionVmdIndices;

    /** モデルフォルダ内の全VMDファイルリスト */
    private List<String> availableVmds = new ArrayList<>();

    // ===================================================================
    // Tab3: ダンス&カメラ
    // ===================================================================

    private int danceSel = 0;
    private int camSel = 0;
    private int danceScrollOffset = 0;

    // ===================================================================
    // Tab4: ボーンマッピング
    // ===================================================================

    /** パーツ表示名 */
    private static final String[] PART_LABELS = {
        "\u30bb\u30f3\u30bf\u30fc", "\u30b0\u30eb\u30fc\u30d6", "\u4e0b\u534a\u8eab",
        "\u982d", "\u9996", "\u4e0a\u534a\u8eab", "\u80f8",
        "\u53f3\u80a9", "\u53f3\u8155", "\u53f3\u3072\u3058", "\u53f3\u624b\u9996",
        "\u5de6\u80a9", "\u5de6\u8155", "\u5de6\u3072\u3058", "\u5de6\u624b\u9996",
        "\u53f3\u8db3", "\u53f3\u3072\u3056", "\u53f3\u8db3\u9996", "\u53f3\u3064\u307e\u5148",
        "\u5de6\u8db3", "\u5de6\u3072\u3056", "\u5de6\u8db3\u9996", "\u5de6\u3064\u307e\u5148",
    };

    /** 現在のモデルのボーン名リスト (選択用) */
    private List<String> modelBoneNames = new ArrayList<>();

    /** 各パーツに選択中のボーンインデックス (-1=未設定) */
    private int[] partBoneIndices;

    // ===================================================================
    // 初期化
    // ===================================================================

    @Override
    public void initGui() {
        int margin = 8;
        tabY = 4;
        contentY = 26;

        // 共通レイアウト
        int listW = Math.min(180, width / 3);
        listL = margin;
        listT = contentY + 22;
        listR = listL + listW;
        listB = height - 58;

        pvL = listR + 4;
        pvT = contentY + 22;
        pvR = width - margin;
        pvB = height - 58;

        listVisibleRows = (listB - listT) / rowH;

        // 検索バー
        searchField = new GuiTextField(0, fontRenderer, listL, contentY + 2, pvR - listL, 16);
        searchField.setMaxStringLength(100);

        // VMDリスト構築
        scanVmdFiles();

        // アクションVMDインデックス初期化
        actionVmdIndices = new int[BoneMapping.MC_ACTIONS.length];
        for (int i = 0; i < BoneMapping.MC_ACTIONS.length; i++) {
            String current = BoneMapping.getActionVmd(BoneMapping.MC_ACTIONS[i]);
            actionVmdIndices[i] = findVmdIndex(current);
        }

        // モデルスキャン
        refreshModelList();
        selectCurrentModel();

        // ボーンリスト初期化
        refreshBoneList();

        rebuildButtons();
    }

    private void rebuildButtons() {
        buttonList.clear();

        int tabW = 68;
        // タブボタン
        buttonList.add(new GuiButton(BTN_TAB_MODEL, 8, tabY, tabW, 18,
                (currentTab == Tab.MODEL ? "\u00a7n" : "") + "\u30e2\u30c7\u30eb")); // モデル
        buttonList.add(new GuiButton(BTN_TAB_MOTION, 8 + (tabW+2), tabY, tabW, 18,
                (currentTab == Tab.MOTION ? "\u00a7n" : "") + "\u30e2\u30fc\u30b7\u30e7\u30f3")); // モーション
        buttonList.add(new GuiButton(BTN_TAB_DANCE, 8 + (tabW+2)*2, tabY, tabW, 18,
                (currentTab == Tab.DANCE ? "\u00a7n" : "") + "\u30c0\u30f3\u30b9")); // ダンス
        buttonList.add(new GuiButton(BTN_TAB_BONEMAP, 8 + (tabW+2)*3, tabY, tabW, 18,
                (currentTab == Tab.BONEMAP ? "\u00a7n" : "") + "\u30dc\u30fc\u30f3")); // ボーン
        buttonList.add(new GuiButton(BTN_CLOSE, width - 58, tabY, 50, 18, "\u00a7c\u00d7 \u9589\u3058\u308b")); // ×閉じる

        switch (currentTab) {
            case MODEL:   buildModelButtons(); break;
            case MOTION:  buildMotionButtons(); break;
            case DANCE:   buildDanceButtons(); break;
            case BONEMAP: buildBoneMapButtons(); break;
        }
    }

    // ---- Tab1 ボタン ----
    private void buildModelButtons() {
        int y = height - 50;
        int x = 8;
        buttonList.add(new GuiButton(BTN_APPLY, x, y, 55, 20, "\u00a7a\u9069\u7528")); x += 58;
        buttonList.add(new GuiButton(BTN_CONFIG, x, y, 55, 20, "\u00a7e\u2699\u8a2d\u5b9a")); x += 58;
        buttonList.add(new GuiButton(BTN_REMOVE, x, y, 55, 20, "\u00a7c\u89e3\u9664")); x += 58; // 解除
        buttonList.add(new GuiButton(BTN_REFRESH, x, y, 55, 20, "\u66f4\u65b0"));
    }

    // ---- Tab2 ボタン ----
    private void buildMotionButtons() {
        int x = 8, startY = contentY + 8;
        for (int i = 0; i < BoneMapping.MC_ACTIONS.length; i++) {
            int y = startY + i * 24;
            buttonList.add(new GuiButton(BTN_ACTION_BASE + i, width / 2 + 40, y, 20, 20, ">"));
            buttonList.add(new GuiButton(BTN_ACTION_PREV_BASE + i, width / 2 + 15, y, 20, 20, "<"));
            buttonList.add(new GuiButton(BTN_ACTION_CLR_BASE + i, width - 38, y, 30, 20, "\u00a7cCLR"));
        }
    }

    // ---- Tab3 ボタン ----
    private void buildDanceButtons() {
        int cx = width * 3 / 4;
        int yCtrl = contentY + 100;

        // 再生コントロール
        buttonList.add(new GuiButton(BTN_DANCE_PLAY, cx - 80, yCtrl, 50, 20, "\u25b6 Play"));
        buttonList.add(new GuiButton(BTN_DANCE_STOP, cx - 25, yCtrl, 50, 20, "\u25a0 Stop"));
        buttonList.add(new GuiButton(BTN_DANCE_LOOP, cx + 30, yCtrl, 50, 20,
                "Loop:" + (ModConfig.vmdLoop ? "\u00a7aON" : "\u00a7cOFF")));

        // 速度
        int ySpd = yCtrl + 25;
        buttonList.add(new GuiButton(BTN_DANCE_SPD_DN, cx - 60, ySpd, 20, 20, "-"));
        buttonList.add(new GuiButton(BTN_DANCE_SPD_UP, cx + 40, ySpd, 20, 20, "+"));

        // フレーム
        int yFrm = ySpd + 25;
        buttonList.add(new GuiButton(BTN_FRAME_BACK, cx - 60, yFrm, 30, 20, "<<"));
        buttonList.add(new GuiButton(BTN_FRAME_FWD, cx + 30, yFrm, 30, 20, ">>"));

        // カメラ＆ダンスモード
        int yMode = yFrm + 30;
        buttonList.add(new GuiButton(BTN_CAM_TOGGLE, cx - 80, yMode, 75, 20,
                "\u30ab\u30e1\u30e9:" + (ModConfig.cameraEnabled ? "\u00a7aON" : "\u00a7cOFF")));
        buttonList.add(new GuiButton(BTN_DANCE_MODE, cx + 5, yMode, 75, 20,
                "\u30c0\u30f3\u30b9:" + (ActionAnimator.isForceDance() ? "\u00a7aON" : "\u00a7cOFF")));
    }

    // ===================================================================
    // 描画
    // ===================================================================

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();

        switch (currentTab) {
            case MODEL:   drawModelTab(mx, my, pt); break;
            case MOTION:  drawMotionTab(mx, my, pt); break;
            case DANCE:   drawDanceTab(mx, my, pt); break;
            case BONEMAP: drawBoneMapTab(mx, my, pt); break;
        }

        super.drawScreen(mx, my, pt);
    }

    // ---- Tab1: モデル選択 ----
    private void drawModelTab(int mx, int my, float pt) {
        // 検索バー
        searchField.drawTextBox();

        // リスト背景
        drawRect(listL - 1, listT - 1, listR + 1, listB + 1, 0xFF333333);
        drawRect(listL, listT, listR, listB, 0xFF1A1A1A);
        drawModelList(mx, my);

        // プレビュー背景
        drawRect(pvL - 1, pvT - 1, pvR + 1, pvB + 1, 0xFF333333);
        drawRect(pvL, pvT, pvR, pvB, 0xFF0D0D0D);
        drawModelPreview(pt);

        // モデル情報
        if (selectedModelIndex >= 0 && selectedModelIndex < filteredEntries.size()) {
            ModelScanner.ModelEntry e = filteredEntries.get(selectedModelIndex);
            fontRenderer.drawStringWithShadow(
                    String.format("\u00a7f%s \u00a77[%s] \u00a78%s tex:%d vmd:%d",
                            e.fileName, e.format, e.getFileSizeDisplay(), e.textureCount, e.vmdFiles.size()),
                    listL, height - 55, 0xAAAAAA);
        }

        // スケール値
        for (GuiButton b : buttonList) {
            if (b.id == BTN_SCALE_DN) {
                drawCenteredString(fontRenderer, String.format("%.3f", ModConfig.modelScale),
                        b.x + 34, height - 44, 0xFFFFFF);
                break;
            }
        }

        fontRenderer.drawStringWithShadow(filteredEntries.size() + " models", listL, listB + 2, 0xFF666666);
    }

    private void drawModelList(int mx, int my) {
        int y = listT + 2;
        for (int i = listScrollOffset; i < filteredEntries.size() && i < listScrollOffset + listVisibleRows; i++) {
            ModelScanner.ModelEntry e = filteredEntries.get(i);
            boolean sel = (i == selectedModelIndex);
            boolean hov = mx >= listL && mx < listR && my >= y && my < y + rowH;

            if (sel) drawRect(listL + 1, y, listR - 1, y + rowH - 1, 0xFF2255AA);
            else if (hov) drawRect(listL + 1, y, listR - 1, y + rowH - 1, 0xFF333355);

            String tag = "\u00a77[" + e.format + "] ";
            String name = e.folderName.isEmpty() ? e.displayName : "\u00a7e\u25b6 " + e.displayName;
            String line = tag + name;
            int maxW = listR - listL - 8;
            while (fontRenderer.getStringWidth(line) > maxW && line.length() > 8) line = line.substring(0, line.length() - 1);
            if (fontRenderer.getStringWidth(tag + name) > maxW) line += "..";

            fontRenderer.drawStringWithShadow(line, listL + 4, y + 4, sel ? 0xFFFFFF : 0xCCCCCC);
            y += rowH;
        }

        // スクロールバー
        if (filteredEntries.size() > listVisibleRows) {
            int sbH = Math.max(15, (int)((float)listVisibleRows / filteredEntries.size() * (listB - listT)));
            int sbY = listT + (int)((float)listScrollOffset / filteredEntries.size() * (listB - listT));
            drawRect(listR - 3, sbY, listR - 1, sbY + sbH, 0xFF666666);
        }
    }

    private void drawModelPreview(float pt) {
        if (previewModel == null || !previewModel.isValid) {
            drawCenteredString(fontRenderer, selectedModelIndex >= 0 ? "Loading..." : "Select a model",
                    (pvL + pvR) / 2, (pvT + pvB) / 2, 0xFF555555);
            return;
        }

        int pvW = pvR - pvL, pvH = pvB - pvT;
        int pvCX = pvL + pvW / 2, pvCY = pvT + pvH / 2;
        ScaledResolution sr = new ScaledResolution(mc);
        int sf = sr.getScaleFactor();

        // クリッピング
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(pvL * sf, (sr.getScaledHeight() - pvB) * sf, pvW * sf, pvH * sf);

        // 現在の2Dマトリクスを保存
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        // 3Dパースペクティブ設定
        float aspect = (float) pvW / pvH;
        org.lwjgl.util.glu.GLU.gluPerspective(45.0f, aspect, 0.1f, 1000.0f);

        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        // ビューポート設定
        GL11.glViewport(pvL * sf, (sr.getScaledHeight() - pvB) * sf, pvW * sf, pvH * sf);

        // カメラ位置
        GlStateManager.translate(0, 0, -3.0f * (1.0f / previewZoom));

        // 回転
        GlStateManager.rotate(previewRotX, 1, 0, 0);
        GlStateManager.rotate(previewRotY, 0, 1, 0);

        // モデルスケール
        float ms = ModConfig.modelScale;
        GlStateManager.scale(ms, ms, ms);

        // ライティング
        GlStateManager.enableLighting();
        GlStateManager.enableLight(0);
        GlStateManager.enableLight(1);
        net.minecraft.client.renderer.RenderHelper.enableStandardItemLighting();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.enableColorMaterial();
        GlStateManager.color(1, 1, 1, 1);

        // テクスチャバインド (埋め込みテクスチャがあれば)
        GlStateManager.enableTexture2D();

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        for (ModelData.Mesh mesh : previewModel.meshes) {
            if (mesh.positions == null || mesh.positions.length == 0) continue;

            // プレビューモデルのテクスチャをバインド
            bindPreviewTexture(mesh);

            boolean ht = mesh.texCoords != null && mesh.texCoords.length > 0;
            boolean hn = mesh.normals != null && mesh.normals.length > 0;
            if (mesh.indices != null && mesh.indices.length > 0) {
                buf.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_NORMAL);
                for (int idx : mesh.indices) {
                    if (idx < 0 || idx >= mesh.vertexCount) continue;
                    buf.pos(mesh.positions[idx*3], mesh.positions[idx*3+1], mesh.positions[idx*3+2])
                       .tex(ht?mesh.texCoords[idx*2]:0, ht?mesh.texCoords[idx*2+1]:0)
                       .normal(hn?mesh.normals[idx*3]:0, hn?mesh.normals[idx*3+1]:1, hn?mesh.normals[idx*3+2]:0)
                       .endVertex();
                }
                tess.draw();
            } else if (mesh.vertexCount > 0) {
                buf.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_NORMAL);
                for (int i = 0; i < mesh.vertexCount; i++) {
                    buf.pos(mesh.positions[i*3], mesh.positions[i*3+1], mesh.positions[i*3+2])
                       .tex(ht?mesh.texCoords[i*2]:0, ht?mesh.texCoords[i*2+1]:0)
                       .normal(hn?mesh.normals[i*3]:0, hn?mesh.normals[i*3+1]:1, hn?mesh.normals[i*3+2]:0)
                       .endVertex();
                }
                tess.draw();
            }
        }

        // GL状態復元
        GlStateManager.disableColorMaterial();
        net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();

        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);

        // ビューポートを元に戻す
        GL11.glViewport(0, 0, mc.displayWidth, mc.displayHeight);

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        // 2D描画用にデプスを再度無効化
        GlStateManager.enableDepth();

        fontRenderer.drawStringWithShadow("\u00a78Drag=Rotate Scroll=Zoom", pvL + 4, pvB - 12, 0xFF444444);
    }

    /**
     * プレビュー用テクスチャバインド
     */
    private void bindPreviewTexture(ModelData.Mesh mesh) {
        if (previewModel == null) return;

        // materialIndex → texturePaths → embeddedTextures
        if (mesh.materialIndex >= 0 && mesh.materialIndex < previewModel.texturePaths.size()) {
            String texPath = previewModel.texturePaths.get(mesh.materialIndex);
            // レンダラーのキャッシュに読み込み済みならそれを使う
            net.minecraft.util.ResourceLocation cached =
                    CustomPlayerRenderer.getMaterialTexture(texPath);
            if (cached != null) {
                net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(cached);
            }
        }
    }

    // ---- Tab2: モーション設定 ----
    private void drawMotionTab(int mx, int my, float pt) {
        int x = 8, startY = contentY + 8;

        drawString(fontRenderer, "\u00a7l\u00a7n\u30a2\u30af\u30b7\u30e7\u30f3\u5225VMD\u30e2\u30fc\u30b7\u30e7\u30f3\u8a2d\u5b9a",
                x, contentY - 4, 0xFFCC88); // アクション別VMDモーション設定

        for (int i = 0; i < BoneMapping.MC_ACTIONS.length; i++) {
            int y = startY + i * 24;
            String label = ACTION_LABELS[i];
            String vmdName = getVmdDisplayName(actionVmdIndices[i]);

            // アクション名
            fontRenderer.drawStringWithShadow(label, x + 4, y + 6, 0xDDDDDD);

            // VMDファイル名
            int nameX = width / 2 - 60;
            int nameW = 95;
            drawRect(nameX, y + 1, nameX + nameW, y + 19, 0xFF222222);

            String disp = vmdName;
            while (fontRenderer.getStringWidth(disp) > nameW - 6 && disp.length() > 3)
                disp = disp.substring(0, disp.length() - 1);
            if (!disp.equals(vmdName)) disp += "..";
            fontRenderer.drawStringWithShadow(disp, nameX + 3, y + 6,
                    actionVmdIndices[i] >= 0 ? 0x88FF88 : 0x666666);
        }

        // ボーンマッピング情報
        int infoY = startY + BoneMapping.MC_ACTIONS.length * 24 + 10;
        drawString(fontRenderer, "\u00a7l\u00a7n\u30dc\u30fc\u30f3\u30de\u30c3\u30d4\u30f3\u30b0", x, infoY, 0xFFCC88);
        infoY += 14;
        for (String part : BoneMapping.MC_PARTS) {
            String mapped = BoneMapping.getModelPartName(part);
            String val = (mapped == null || mapped.isEmpty()) ? "\u00a78(none)" : "\u00a7a" + mapped;
            fontRenderer.drawStringWithShadow("  " + part + " \u2192 " + val, x + 4, infoY, 0xBBBBBB);
            infoY += 12;
        }

        fontRenderer.drawStringWithShadow("\u00a78VMD\u30d5\u30a1\u30a4\u30eb\u6570: " + availableVmds.size(),
                x, height - 32, 0x888888);
    }

    // ---- Tab3: ダンス&カメラ ----
    private void drawDanceTab(int mx, int my, float pt) {
        int listW = width / 2 - 10;
        int listX = 4;
        int listY = contentY + 4;
        int listH = height - 80 - listY;
        int rowH = 14;
        int visRows = listH / rowH;

        // 左半分: VMDリスト
        drawString(fontRenderer, "\u00a7e\u00a7lVMD Files (" + availableVmds.size() + ")", listX, listY - 2, 0xFFCC44);
        drawRect(listX, listY + 10, listX + listW, listY + 10 + listH, 0xFF111111);

        for (int i = 0; i < visRows && i + danceScrollOffset < availableVmds.size(); i++) {
            int idx = i + danceScrollOffset;
            int ry = listY + 10 + i * rowH;
            boolean isDance = (idx == danceSel);
            boolean isCam = (idx == camSel);

            if (isDance && isCam) drawRect(listX, ry, listX + listW, ry + rowH, 0xFF335533);
            else if (isDance) drawRect(listX, ry, listX + listW, ry + rowH, 0xFF333355);
            else if (isCam) drawRect(listX, ry, listX + listW, ry + rowH, 0xFF333344);
            else if (idx % 2 == 0) drawRect(listX, ry, listX + listW, ry + rowH, 0xFF1A1A1A);

            String name = availableVmds.get(idx);
            int maxW = listW - 6;
            while (fontRenderer.getStringWidth(name) > maxW && name.length() > 3) name = name.substring(0, name.length() - 1);
            int color = isDance ? 0x88FF88 : isCam ? 0x88CCFF : 0xBBBBBB;
            fontRenderer.drawStringWithShadow(name, listX + 3, ry + 3, color);
        }

        // 凡例
        int legY = listY + 12 + listH;
        drawString(fontRenderer, "\u00a7a\u25cf Dance  \u00a7b\u25cf Camera  \u00a78Click=Dance RClick=Camera", listX, legY, 0x888888);

        // 右半分: コントロール
        int cx = width * 3 / 4;
        int ry = contentY + 10;

        drawCenteredString(fontRenderer, "\u00a7e\u00a7lDance", cx, ry, 0xFFCC44);
        ry += 14;
        String dName = danceSel >= 0 && danceSel < availableVmds.size() ? availableVmds.get(danceSel) : "(none)";
        if (dName.length() > 20) dName = ".." + dName.substring(dName.length() - 18);
        drawCenteredString(fontRenderer, "\u00a7a" + dName, cx, ry, 0x88FF88);
        ry += 16;

        drawCenteredString(fontRenderer, "\u00a7b\u00a7lCamera", cx, ry, 0x44AAFF);
        ry += 14;
        String cName = camSel >= 0 && camSel < availableVmds.size() ? availableVmds.get(camSel) : "(none)";
        if (cName.length() > 20) cName = ".." + cName.substring(cName.length() - 18);
        drawCenteredString(fontRenderer, "\u00a7b" + cName, cx, ry, 0x88CCFF);
        ry += 24;

        // 速度
        drawCenteredString(fontRenderer, String.format("Speed: %.0f fps", ModConfig.vmdPlaybackSpeed),
                cx, ry, 0xFFFFFF);
        ry += 18;

        // フレーム
        float frame = ModelManager.getCurrentFrame();
        int maxFrame = 0;
        VmdLoader.VmdMotion mot = ModelManager.getCurrentMotion();
        if (mot != null) maxFrame = mot.maxFrame;
        drawCenteredString(fontRenderer, String.format("Frame: %.0f / %d", frame, maxFrame),
                cx, ry, 0xCCCCCC);
        ry += 18;

        // プログレスバー
        if (maxFrame > 0) {
            int barL = cx - 80, barR = cx + 80;
            drawRect(barL, ry, barR, ry + 6, 0xFF333333);
            int fill = barL + (int)((float)(barR - barL) * frame / maxFrame);
            drawRect(barL, ry, Math.min(fill, barR), ry + 6, 0xFF44AA44);
        }
        ry += 14;

        // 再生状態
        boolean playing = ModelManager.isAnimationPlaying();
        String status = playing ? "\u00a7a\u25b6 Playing" : "\u00a7e\u25a0 Stopped";
        drawCenteredString(fontRenderer, status, cx, ry, 0xFFFFFF);

        if (ModelManager.hasCameraMotion()) {
            drawCenteredString(fontRenderer, "\u00a7bCamera: loaded", cx, ry + 14, 0x6688CC);
        }
    }

    // ===================================================================
    // 入力処理
    // ===================================================================

    @Override
    protected void actionPerformed(GuiButton btn) {
        // タブ切り替え
        switch (btn.id) {
            case BTN_TAB_MODEL:  currentTab = Tab.MODEL; rebuildButtons(); return;
            case BTN_TAB_MOTION: currentTab = Tab.MOTION; rebuildButtons(); return;
            case BTN_TAB_DANCE:  currentTab = Tab.DANCE; rebuildButtons(); return;
            case BTN_TAB_BONEMAP: currentTab = Tab.BONEMAP; refreshBoneList(); rebuildButtons(); return;
            case BTN_CLOSE: mc.displayGuiScreen(null); return;
        }

        // Tab1
        if (currentTab == Tab.MODEL) {
            switch (btn.id) {
                case BTN_APPLY: applyModel(); break;
                case BTN_CONFIG: openModelConfig(); break;
                case BTN_REMOVE: removeModel(); break;
                case BTN_REFRESH: refreshModelList(); selectCurrentModel(); break;
            }
        }

        // Tab2: アクションVMD
        if (currentTab == Tab.MOTION) {
            for (int i = 0; i < BoneMapping.MC_ACTIONS.length; i++) {
                if (btn.id == BTN_ACTION_BASE + i) {
                    // 次のVMDに切り替え
                    if (availableVmds.isEmpty()) return;
                    actionVmdIndices[i]++;
                    if (actionVmdIndices[i] >= availableVmds.size()) actionVmdIndices[i] = -1;
                    applyActionVmd(i);
                    return;
                }
                if (btn.id == BTN_ACTION_PREV_BASE + i) {
                    // 前のVMDに切り替え
                    if (availableVmds.isEmpty()) return;
                    actionVmdIndices[i]--;
                    if (actionVmdIndices[i] < -1) actionVmdIndices[i] = availableVmds.size() - 1;
                    applyActionVmd(i);
                    return;
                }
                if (btn.id == BTN_ACTION_CLR_BASE + i) {
                    actionVmdIndices[i] = -1;
                    applyActionVmd(i);
                    return;
                }
            }
        }

        // Tab3: ダンス&カメラ
        if (currentTab == Tab.DANCE) {
            switch (btn.id) {
                case BTN_DANCE_PLAY:
                    applyDanceAndCamera();
                    if (!ModelManager.isAnimationPlaying()) ModelManager.toggleAnimation();
                    ActionAnimator.setForceDance(true);
                    rebuildButtons();
                    break;
                case BTN_DANCE_STOP:
                    if (ModelManager.isAnimationPlaying()) ModelManager.toggleAnimation();
                    ActionAnimator.setForceDance(false);
                    rebuildButtons();
                    break;
                case BTN_DANCE_LOOP:
                    ModConfig.vmdLoop = !ModConfig.vmdLoop;
                    rebuildButtons();
                    break;
                case BTN_DANCE_SPD_DN:
                    ModConfig.vmdPlaybackSpeed = Math.max(1, ModConfig.vmdPlaybackSpeed - 5);
                    break;
                case BTN_DANCE_SPD_UP:
                    ModConfig.vmdPlaybackSpeed = Math.min(120, ModConfig.vmdPlaybackSpeed + 5);
                    break;
                case BTN_FRAME_BACK:
                    ModelManager.setCurrentFrame(Math.max(0, ModelManager.getCurrentFrame() - 30));
                    break;
                case BTN_FRAME_FWD:
                    ModelManager.setCurrentFrame(ModelManager.getCurrentFrame() + 30);
                    break;
                case BTN_CAM_TOGGLE:
                    CameraMotionHandler.setEnabled(!ModConfig.cameraEnabled);
                    rebuildButtons();
                    break;
                case BTN_DANCE_MODE:
                    ActionAnimator.setForceDance(!ActionAnimator.isForceDance());
                    rebuildButtons();
                    break;
            }
        }

        // Tab4: ボーンマッピング
        if (currentTab == Tab.BONEMAP) {
            if (btn.id == BTN_BONE_AUTOMAP) {
                ModelData m = ModelManager.getModel();
                if (m != null && m.hasSkeleton) { BoneMapping.autoMapFromModel(m); refreshBoneList(); }
                rebuildButtons(); return;
            }
            if (btn.id == BTN_BONE_SAVE) {
                applyBoneMapping(); BoneMapping.save();
                CustomModelMod.LOGGER.info("Bone mapping saved");
                return;
            }
            if (btn.id == BTN_BONE_RESET) {
                BoneMapping.resetToDefault(); refreshBoneList();
                rebuildButtons(); return;
            }
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);

        if (currentTab == Tab.MODEL) {
            searchField.mouseClicked(mx, my, btn);

            // リスト
            if (mx >= listL && mx < listR && my >= listT && my < listB) {
                int row = (my - listT) / rowH + listScrollOffset;
                if (row >= 0 && row < filteredEntries.size()) {
                    selectedModelIndex = row;
                    loadPreview(filteredEntries.get(row));
                }
            }

            // プレビュードラッグ
            if (btn == 0 && mx >= pvL && mx < pvR && my >= pvT && my < pvB) {
                dragging = true; dragSX = mx; dragSY = my;
                dragSRY = previewRotY; dragSRX = previewRotX;
            }
        }

        // Tab3: VMDリストクリック
        if (currentTab == Tab.DANCE) {
            int listW = width / 2 - 10;
            int listX = 4;
            int listY = contentY + 14;
            int listH = height - 80 - contentY;
            int rowH2 = 14;
            if (mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
                int idx = (my - listY) / rowH2 + danceScrollOffset;
                if (idx >= 0 && idx < availableVmds.size()) {
                    if (btn == 0) {
                        danceSel = idx; // 左クリック = ダンス選択
                    } else if (btn == 1) {
                        camSel = idx;   // 右クリック = カメラ選択
                    }
                }
            }
        }

        // Tab4: パーツリスト + ボーンリストクリック
        if (currentTab == Tab.BONEMAP) {
            int rowH2 = 14;
            int pListX = 4, pListY = contentY + 22, pListW = width / 2 - 8;
            int pListH = height - 80 - contentY;

            // 左側: パーツリストクリック
            if (mx >= pListX && mx < pListX + pListW && my >= pListY && my < pListY + pListH) {
                int clickRow = (my - pListY) / rowH2 + partListScroll;
                if (clickRow >= 0 && clickRow < BoneMapping.MC_PARTS.length) {
                    editingPartIdx = clickRow;
                    boneListScroll = 0;
                }
            }

            // 右側: ボーンリストクリック
            int bListX = width / 2 + 4, bListY = contentY + 22, bListW = width / 2 - 8;
            int bListH = pListH;
            if (mx >= bListX && mx < bListX + bListW && my >= bListY && my < bListY + bListH) {
                int clickRow = (my - bListY) / rowH2;
                int boneIdx;
                if (boneListScroll == 0) {
                    boneIdx = clickRow == 0 ? -1 : clickRow - 1;
                } else {
                    boneIdx = clickRow + boneListScroll - 1;
                }
                if (boneIdx >= -1 && boneIdx < modelBoneNames.size()
                        && partBoneIndices != null && editingPartIdx < partBoneIndices.length) {
                    partBoneIndices[editingPartIdx] = boneIdx;
                    applyBoneMapping();
                }
            }
        }
    }

    @Override
    protected void mouseReleased(int mx, int my, int st) {
        super.mouseReleased(mx, my, st);
        dragging = false;
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        if (dragging) {
            previewRotY = dragSRY + (mx - dragSX) * 0.5f;
            previewRotX = Math.max(-90, Math.min(90, dragSRX + (my - dragSY) * 0.5f));
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int scroll = Mouse.getEventDWheel();
        if (scroll == 0) return;

        int mx = Mouse.getEventX() * width / mc.displayWidth;
        int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;

        if (currentTab == Tab.MODEL) {
            if (mx >= pvL && mx < pvR && my >= pvT && my < pvB) {
                previewZoom = scroll > 0 ? Math.min(5, previewZoom * 1.15f) : Math.max(0.1f, previewZoom * 0.85f);
            } else if (mx >= listL && mx < listR && my >= listT && my < listB) {
                listScrollOffset = scroll > 0
                        ? Math.max(0, listScrollOffset - 3)
                        : Math.min(Math.max(0, filteredEntries.size() - listVisibleRows), listScrollOffset + 3);
            }
        } else if (currentTab == Tab.DANCE) {
            // ダンスタブ: VMDリストスクロール
            danceScrollOffset += scroll > 0 ? -3 : 3;
            danceScrollOffset = Math.max(0, Math.min(Math.max(0, availableVmds.size() - 8), danceScrollOffset));
        } else if (currentTab == Tab.BONEMAP) {
            int pListH = height - 80 - contentY;
            int rowH2 = 14;
            int halfW = width / 2;
            if (mx < halfW) {
                // 左側: パーツリストスクロール
                int maxPS = Math.max(0, BoneMapping.MC_PARTS.length - pListH / rowH2);
                partListScroll += scroll > 0 ? -2 : 2;
                partListScroll = Math.max(0, Math.min(maxPS, partListScroll));
            } else {
                // 右側: ボーンリストスクロール
                int maxBS = Math.max(0, modelBoneNames.size() + 1 - pListH / rowH2);
                boneListScroll += scroll > 0 ? -3 : 3;
                boneListScroll = Math.max(0, Math.min(maxBS, boneListScroll));
            }
        }
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (currentTab == Tab.MODEL && searchField.isFocused()) {
            searchField.textboxKeyTyped(c, key);
            applyFilter();
            return;
        }
        if (key == 1 || key == KeyBindHandler.getKeyCode()) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    public void updateScreen() {
        if (searchField != null) searchField.updateCursorCounter();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ===================================================================
    // ロジック
    // ===================================================================

    private void refreshModelList() {
        modelEntries = ModelScanner.scan();
        applyFilter();
    }

    private void applyFilter() {
        String q = searchField != null ? searchField.getText().toLowerCase().trim() : "";
        filteredEntries.clear();
        for (ModelScanner.ModelEntry e : modelEntries) {
            if (q.isEmpty() || e.displayName.toLowerCase().contains(q)
                    || e.fileName.toLowerCase().contains(q) || e.format.toLowerCase().contains(q)) {
                filteredEntries.add(e);
            }
        }
        if (selectedModelIndex >= filteredEntries.size())
            selectedModelIndex = filteredEntries.isEmpty() ? -1 : 0;
    }

    private void selectCurrentModel() {
        for (int i = 0; i < filteredEntries.size(); i++) {
            if (filteredEntries.get(i).relativePath.equals(ModConfig.modelFileName)) {
                selectedModelIndex = i;
                loadPreview(filteredEntries.get(i));
                return;
            }
        }
    }

    private void loadPreview(ModelScanner.ModelEntry entry) {
        try {
            String ext = entry.fileName.toLowerCase();
            if (ext.endsWith(".obj"))
                previewModel = hiragi_sayono.custommodelmod.model.obj.ObjLoader.load(entry.file);
            else if (ext.endsWith(".gltf") || ext.endsWith(".glb"))
                previewModel = hiragi_sayono.custommodelmod.model.gltf.GltfLoader.load(entry.file);
            else if (ext.endsWith(".vrm"))
                previewModel = hiragi_sayono.custommodelmod.model.vrm.VrmLoader.load(entry.file);
            else if (ext.endsWith(".pmx"))
                previewModel = hiragi_sayono.custommodelmod.model.mmd.PmxLoader.load(entry.file);
            else previewModel = null;
            previewRotY = 30; previewRotX = -15; previewZoom = 1;
        } catch (Exception e) { previewModel = null; }
    }

    private void applyModel() {
        if (selectedModelIndex < 0 || selectedModelIndex >= filteredEntries.size()) return;
        ModelScanner.ModelEntry e = filteredEntries.get(selectedModelIndex);
        ModConfig.modelFileName = e.relativePath;
        if (!e.vmdFiles.isEmpty()) ModConfig.vmdFileName = e.vmdFiles.get(0);

        // モデル固有の設定があれば読み込んで適用
        ModelConfig perModel = ModelConfig.loadForModel(e.relativePath);
        if (perModel.hasConfigFile()) {
            perModel.applyToGlobal();
            CustomModelMod.LOGGER.info("Per-model config applied: {}", e.relativePath);
        }

        ModelManager.reloadModel();
        CustomPlayerRenderer.reloadTexture();

        // メッシュ表示/非表示を適用
        if (perModel.hasConfigFile()) {
            perModel.applyVisibilityToModel(ModelManager.getModel());
        }
    }

    /**
     * モデルを解除して通常のスティーブに戻す
     */
    private void removeModel() {
        ModelManager.clearModel();
        CustomPlayerRenderer.reloadTexture();
        selectedModelIndex = -1;
        previewModel = null;
    }

    /**
     * 選択中のモデルの設定画面を開く
     */
    private void openModelConfig() {
        if (selectedModelIndex < 0 || selectedModelIndex >= filteredEntries.size()) return;
        ModelScanner.ModelEntry e = filteredEntries.get(selectedModelIndex);

        // 現在のモデルと異なる場合のみ適用 (二重読み込み防止)
        if (!e.relativePath.equals(ModConfig.modelFileName)) {
            applyModel();
        }

        // 既存の設定ファイルがあれば読み込み、なければ現在のグローバル設定から生成
        ModelConfig perModel = ModelConfig.loadForModel(e.relativePath);
        if (!perModel.hasConfigFile()) {
            perModel = ModelConfig.fromGlobalConfig(e.relativePath);
        }

        mc.displayGuiScreen(new GuiModelConfig(this, perModel));
    }

    // VMDスキャン
    private void scanVmdFiles() {
        availableVmds.clear();
        File base = CustomModelMod.modelDirectory;
        if (base == null || !base.exists()) return;
        scanVmdDirRecursive(base, "");
    }

    private void scanVmdDirRecursive(File dir, String prefix) {
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            if (f.getName().startsWith(".")) continue;
            if (f.isFile() && f.getName().toLowerCase().endsWith(".vmd")) {
                availableVmds.add(prefix + f.getName());
            } else if (f.isDirectory()) {
                scanVmdDirRecursive(f, prefix + f.getName() + "/");
            }
        }
    }

    private int findVmdIndex(String path) {
        if (path == null || path.isEmpty()) return -1;
        for (int i = 0; i < availableVmds.size(); i++) {
            if (availableVmds.get(i).equals(path)) return i;
        }
        return -1;
    }

    private String getVmdDisplayName(int idx) {
        if (idx < 0 || idx >= availableVmds.size()) return "(none)";
        String p = availableVmds.get(idx);
        int slash = p.lastIndexOf('/');
        return slash >= 0 ? p.substring(slash + 1) : p;
    }

    private int cycleSel(int current, int dir) {
        int total = availableVmds.size();
        if (total == 0) return -1;
        return (current + dir + total + 1) % (total + 1) - 1;
    }

    private void applyActionVmd(int actionIndex) {
        String action = BoneMapping.MC_ACTIONS[actionIndex];
        int idx = actionVmdIndices[actionIndex];
        String vmd = idx >= 0 && idx < availableVmds.size() ? availableVmds.get(idx) : "";
        BoneMapping.setActionVmd(action, vmd);
        BoneMapping.save();
        ActionAnimator.clearCache();
    }

    private void applyDanceAndCamera() {
        // ダンスVMD
        if (danceSel >= 0 && danceSel < availableVmds.size()) {
            ModConfig.vmdFileName = availableVmds.get(danceSel);
        }
        // カメラVMD
        if (camSel >= 0 && camSel < availableVmds.size()) {
            ModConfig.vmdCameraFileName = availableVmds.get(camSel);
        }
        // リロード
        ModelManager.reloadMotion();
        ModelManager.reloadCameraMotion();
    }

    // ===================================================================
    // Tab4: ボーンマッピング
    // ===================================================================

    /** 現在編集中のパーツインデックス (0~5) */
    private int editingPartIdx = 0;
    /** ボーンリストのスクロールオフセット */
    private int boneListScroll = 0;

    private void refreshBoneList() {
        modelBoneNames = new ArrayList<>();
        ModelData model = ModelManager.getModel();
        if (model != null && model.hasSkeleton) {
            for (ModelData.Bone bone : model.bones) {
                String display = bone.name;
                if (bone.nameEn != null && !bone.nameEn.isEmpty() && !bone.nameEn.equals(bone.name)) {
                    display += " (" + bone.nameEn + ")";
                }
                modelBoneNames.add(display);
            }
        } else if (model != null) {
            for (ModelData.Mesh mesh : model.meshes) {
                if (mesh.name != null && !mesh.name.isEmpty()) modelBoneNames.add(mesh.name);
            }
        }

        partBoneIndices = new int[BoneMapping.MC_PARTS.length];
        for (int i = 0; i < BoneMapping.MC_PARTS.length; i++) {
            String mapped = BoneMapping.getModelPartName(BoneMapping.MC_PARTS[i]);
            partBoneIndices[i] = -1;
            if (mapped != null && !mapped.isEmpty()) {
                for (int j = 0; j < modelBoneNames.size(); j++) {
                    if (modelBoneNames.get(j).startsWith(mapped) || modelBoneNames.get(j).contains(mapped)) {
                        partBoneIndices[i] = j;
                        break;
                    }
                }
            }
        }
        boneListScroll = 0;
    }

    /** パーツリストのスクロールオフセット */
    private int partListScroll = 0;

    private void buildBoneMapButtons() {
        // パーツはdrawBoneMapTab内で描画+クリック判定 (ボタンは使わない)
        int bottomY = height - 28;
        buttonList.add(new GuiButton(BTN_BONE_AUTOMAP, 4, bottomY, 75, 20, "\u81ea\u52d5")); // 自動
        buttonList.add(new GuiButton(BTN_BONE_SAVE, 82, bottomY, 55, 20, "\u4fdd\u5b58")); // 保存
        buttonList.add(new GuiButton(BTN_BONE_RESET, 140, bottomY, 80, 20, "\u30ea\u30bb\u30c3\u30c8")); // リセット
    }

    private void drawBoneMapTab(int mx, int my, float pt) {
        drawString(fontRenderer, "\u00a7l\u00a7n\u30dc\u30fc\u30f3\u30de\u30c3\u30d4\u30f3\u30b0",
                4, contentY + 4, 0xFFCC88);

        ModelData model = ModelManager.getModel();
        int boneCount = model != null ? model.bones.size() : 0;
        drawString(fontRenderer, "\u00a77bones: " + boneCount, width / 2, contentY + 4, 0xFFFFFF);

        int rowH2 = 14;
        // ===== 左側: パーツ一覧 (スクロール可能) =====
        int pListX = 4;
        int pListY = contentY + 22;
        int pListW = width / 2 - 8;
        int pListH = height - 80 - contentY;
        int pVisibleRows = pListH / rowH2;

        drawRect(pListX - 1, pListY - 1, pListX + pListW + 1, pListY + pListH + 1, 0x30FFFFFF);

        for (int vi = 0; vi < pVisibleRows && vi + partListScroll < BoneMapping.MC_PARTS.length; vi++) {
            int idx = vi + partListScroll;
            int y = pListY + vi * rowH2;
            boolean sel = (idx == editingPartIdx);
            boolean hov = mx >= pListX && mx < pListX + pListW && my >= y && my < y + rowH2;
            int bg = sel ? 0x60FFAA00 : (hov ? 0x30FFFFFF : 0);
            if (bg != 0) drawRect(pListX, y, pListX + pListW, y + rowH2, bg);

            String prefix = sel ? "\u00a7e\u25b6 " : "\u00a77  ";
            String partLabel = prefix + PART_LABELS[idx];
            // マッピング済みならボーン名も表示
            String mapped = "";
            if (partBoneIndices != null && idx < partBoneIndices.length
                    && partBoneIndices[idx] >= 0 && partBoneIndices[idx] < modelBoneNames.size()) {
                mapped = " \u00a7a\u2192 " + modelBoneNames.get(partBoneIndices[idx]);
            }
            String line = fontRenderer.trimStringToWidth(partLabel + mapped, pListW - 4);
            drawString(fontRenderer, line, pListX + 2, y + 2, 0xFFFFFF);
        }

        // ===== 右側: ボーンリスト (スクロール可能) =====
        int bListX = width / 2 + 4;
        int bListY = contentY + 22;
        int bListW = width / 2 - 8;
        int bListH = pListH;
        int bVisibleRows = bListH / rowH2;

        drawRect(bListX - 1, bListY - 1, bListX + bListW + 1, bListY + bListH + 1, 0x30FFFFFF);

        // ヘッダー
        String headerPart = editingPartIdx < PART_LABELS.length ? PART_LABELS[editingPartIdx] : "";
        drawString(fontRenderer,
            "\u00a7e" + headerPart + " \u00a77\u306e\u30dc\u30fc\u30f3:",
            bListX + 2, bListY - 14, 0xFFFFFF);

        // (none) 行
        int drawIdx = 0;
        if (boneListScroll == 0) {
            boolean selected = partBoneIndices != null && editingPartIdx < partBoneIndices.length
                    && partBoneIndices[editingPartIdx] == -1;
            int bgc = selected ? 0x60FFAA00 : (mx >= bListX && mx < bListX + bListW
                    && my >= bListY && my < bListY + rowH2 ? 0x30FFFFFF : 0);
            if (bgc != 0) drawRect(bListX, bListY, bListX + bListW, bListY + rowH2, bgc);
            drawString(fontRenderer, selected ? "\u00a7e\u25b6 (none)" : "\u00a78  (none)",
                    bListX + 2, bListY + 2, 0xFFFFFF);
            drawIdx++;
        }

        // ボーンリスト
        int startBone = boneListScroll > 0 ? boneListScroll - 1 : 0;
        for (int i = startBone; i < modelBoneNames.size() && drawIdx < bVisibleRows; i++) {
            int y = bListY + drawIdx * rowH2;
            boolean selected = partBoneIndices != null && editingPartIdx < partBoneIndices.length
                    && partBoneIndices[editingPartIdx] == i;
            boolean hovered = mx >= bListX && mx < bListX + bListW && my >= y && my < y + rowH2;
            int bgc = selected ? 0x60FFAA00 : (hovered ? 0x30FFFFFF : 0);
            if (bgc != 0) drawRect(bListX, y, bListX + bListW, y + rowH2, bgc);

            String pfx = selected ? "\u00a7e\u25b6 " : "\u00a7f  ";
            String name = fontRenderer.trimStringToWidth(pfx + modelBoneNames.get(i), bListW - 4);
            drawString(fontRenderer, name, bListX + 2, y + 2, 0xFFFFFF);
            drawIdx++;
        }

        drawString(fontRenderer, "\u00a77\u30af\u30ea\u30c3\u30af\u3067\u9078\u629e  \u30db\u30a4\u30fc\u30eb\u3067\u30b9\u30af\u30ed\u30fc\u30eb",
                4, height - 42, 0xAAAAAA);
    }

    private void applyBoneMapping() {
        for (int i = 0; i < BoneMapping.MC_PARTS.length; i++) {
            String boneName = "";
            if (partBoneIndices[i] >= 0 && partBoneIndices[i] < modelBoneNames.size()) {
                String display = modelBoneNames.get(partBoneIndices[i]);
                int paren = display.indexOf(" (");
                boneName = paren > 0 ? display.substring(0, paren) : display;
            }
            BoneMapping.setPartMapping(BoneMapping.MC_PARTS[i], boneName);
        }
    }
}
