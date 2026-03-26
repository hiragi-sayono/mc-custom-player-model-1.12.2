package hiragi_sayono.custommodelmod.event;

import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.model.BoneMapping;
import hiragi_sayono.custommodelmod.model.ModelData;
import hiragi_sayono.custommodelmod.model.ModelManager;
import hiragi_sayono.custommodelmod.model.mmd.ActionAnimator;
import hiragi_sayono.custommodelmod.render.CameraMotionHandler;
import hiragi_sayono.custommodelmod.render.CustomPlayerRenderer;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.ClientCommandHandler;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * ゲーム内コマンド
 * ================
 *
 * /cpm reload                   - モデル・テクスチャ・設定を再読み込み
 * /cpm info                     - 現在の設定を表示
 * /cpm set <項目> <値>          - トランスフォーム値をリアルタイム変更
 * /cpm scale <値>               - 全体スケールのショートカット
 * /cpm help                     - ヘルプ
 *
 * ※ "cpm" は "custommodelmod" のエイリアス (短縮コマンド)
 *    どちらでも使えます。
 */
public class ReloadCommand extends CommandBase {

    /** setで変更可能なプロパティ名一覧 */
    private static final List<String> SETTABLE_PROPS = Arrays.asList(
            "modelScale", "scaleX", "scaleY", "scaleZ",
            "offsetX", "offsetY", "offsetZ",
            "rotationX", "rotationY", "rotationZ"
    );

    @Override
    public String getName() {
        return "cpm";
    }

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("custommodelmod");
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/cpm <reload|info|set|scale|help>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            showHelp(sender);
            return;
        }

        switch (args[0].toLowerCase()) {
            case "reload":
                doReload(sender);
                break;
            case "info":
                showInfo(sender);
                break;
            case "set":
                doSet(sender, args);
                break;
            case "scale":
                doScaleShortcut(sender, args);
                break;
            case "anim":
                doAnim(sender, args);
                break;
            case "mapping":
                doMapping(sender, args);
                break;
            case "camera":
                doCamera(sender, args);
                break;
            case "dance":
                doDance(sender, args);
                break;
            default:
                sendMsg(sender, TextFormatting.RED, "不明なサブコマンド: " + args[0]);
                sendMsg(sender, TextFormatting.GRAY, "/cpm help でヘルプを表示");
                break;
        }
    }

    // ========================================
    // Tab補完
    // ========================================

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, @Nullable BlockPos pos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args,
                    "reload", "info", "set", "scale", "anim", "mapping", "camera", "dance", "help");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            return getListOfStringsMatchingLastWord(args, SETTABLE_PROPS.toArray(new String[0]));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("anim")) {
            return getListOfStringsMatchingLastWord(args, "play", "pause", "frame", "speed", "info");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mapping")) {
            return getListOfStringsMatchingLastWord(args, "info", "set", "action", "automap", "list", "reload", "pivot");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("mapping") && args[1].equalsIgnoreCase("set")) {
            return getListOfStringsMatchingLastWord(args, BoneMapping.MC_PARTS);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("mapping") && args[1].equalsIgnoreCase("action")) {
            return getListOfStringsMatchingLastWord(args, BoneMapping.MC_ACTIONS);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("mapping") && args[1].equalsIgnoreCase("pivot")) {
            return getListOfStringsMatchingLastWord(args, BoneMapping.MC_PARTS);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("camera")) {
            return getListOfStringsMatchingLastWord(args, "on", "off", "info");
        }
        return Collections.emptyList();
    }

    // ========================================
    // サブコマンド実装
    // ========================================

    private void showHelp(ICommandSender sender) {
        sendMsg(sender, TextFormatting.GOLD, "=== Custom Player Model MOD ===");
        sendMsg(sender, TextFormatting.WHITE, "/cpm reload   - モデル・設定を再読み込み");
        sendMsg(sender, TextFormatting.WHITE, "/cpm info     - 現在の設定を表示");
        sendMsg(sender, TextFormatting.WHITE, "/cpm set      - トランスフォーム値を変更");
        sendMsg(sender, TextFormatting.WHITE, "/cpm scale    - 全体スケールの変更");
        sendMsg(sender, TextFormatting.WHITE, "/cpm anim     - VMDアニメーション制御");
        sendMsg(sender, TextFormatting.WHITE, "/cpm mapping  - ボーン/メッシュマッピング設定");
        sendMsg(sender, TextFormatting.WHITE, "/cpm camera   - カメラモーション ON/OFF");
        sendMsg(sender, TextFormatting.WHITE, "/cpm dance    - ダンスモード ON/OFF");
        sendMsg(sender, TextFormatting.GRAY,  "--- マッピング (OBJ/glTF用) ---");
        sendMsg(sender, TextFormatting.AQUA,  "1. /cpm mapping list  → メッシュ名を確認");
        sendMsg(sender, TextFormatting.AQUA,  "2. /cpm mapping set head <メッシュ名>");
        sendMsg(sender, TextFormatting.AQUA,  "3. /cpm mapping action walk_vmd <VMDファイル>");
        sendMsg(sender, TextFormatting.AQUA,  "4. /cpm mapping pivot right_arm 0.5 1.2 0.0");
    }

    private void doReload(ICommandSender sender) {
        ModConfig.reload();
        BoneMapping.reload();
        ActionAnimator.clearCache();
        ModelManager.reloadModel(true);
        CustomPlayerRenderer.reloadTexture();

        if (ModelManager.hasValidModel()) {
            sendMsg(sender, TextFormatting.GREEN, "モデルを再読み込みしました!");
        } else {
            sendMsg(sender, TextFormatting.RED, "モデルの読み込みに失敗しました。ログを確認してください。");
        }
    }

    private void showInfo(ICommandSender sender) {
        sendMsg(sender, TextFormatting.GOLD, "=== トランスフォーム設定 ===");
        sendMsg(sender, TextFormatting.WHITE, String.format(
                "全体スケール: %.4f", ModConfig.modelScale));
        sendMsg(sender, TextFormatting.WHITE, String.format(
                "軸別スケール: X=%.3f  Y=%.3f  Z=%.3f", ModConfig.scaleX, ModConfig.scaleY, ModConfig.scaleZ));
        sendMsg(sender, TextFormatting.WHITE, String.format(
                "最終スケール: X=%.4f  Y=%.4f  Z=%.4f",
                ModConfig.modelScale * ModConfig.scaleX,
                ModConfig.modelScale * ModConfig.scaleY,
                ModConfig.modelScale * ModConfig.scaleZ));
        sendMsg(sender, TextFormatting.WHITE, String.format(
                "オフセット:   X=%.3f  Y=%.3f  Z=%.3f", ModConfig.offsetX, ModConfig.offsetY, ModConfig.offsetZ));
        sendMsg(sender, TextFormatting.WHITE, String.format(
                "回転:         X=%.1f°  Y=%.1f°  Z=%.1f°", ModConfig.rotationX, ModConfig.rotationY, ModConfig.rotationZ));
        sendMsg(sender, TextFormatting.GRAY,  "---");
        sendMsg(sender, TextFormatting.WHITE, "モデル: " + ModConfig.modelFileName);
        sendMsg(sender, TextFormatting.WHITE, "テクスチャ: " + ModConfig.textureFileName);
        sendMsg(sender, TextFormatting.WHITE, "トゥーン: " + (ModConfig.toonEnabled ? "ON" : "OFF")
                + "  アウトライン: " + (ModConfig.outlineEnabled ? "ON" : "OFF"));

        // MMDアニメーション情報
        if (ModelManager.hasAnimation()) {
            sendMsg(sender, TextFormatting.GRAY, "--- MMDアニメーション ---");
            sendMsg(sender, TextFormatting.WHITE, "VMD: " + ModConfig.vmdFileName);
            int maxFrame = ModelManager.getCurrentMotion() != null ? ModelManager.getCurrentMotion().maxFrame : 0;
            sendMsg(sender, TextFormatting.WHITE, String.format("フレーム: %.1f / %d",
                    ModelManager.getCurrentFrame(), maxFrame));
            sendMsg(sender, TextFormatting.WHITE, String.format("再生速度: %.1f fps", ModConfig.vmdPlaybackSpeed));
            sendMsg(sender, TextFormatting.WHITE, "ループ: " + (ModConfig.vmdLoop ? "ON" : "OFF")
                    + "  状態: " + (ModelManager.isAnimationPlaying() ? "再生中" : "一時停止"));
        } else if (!ModConfig.vmdFileName.isEmpty()) {
            sendMsg(sender, TextFormatting.YELLOW, "VMD: " + ModConfig.vmdFileName + " (未読み込み)");
        }

        sendMsg(sender, TextFormatting.WHITE, "読み込み状態: " +
                (ModelManager.hasValidModel() ? TextFormatting.GREEN + "OK" : TextFormatting.RED + "未読み込み"));
    }

    /**
     * /cpm anim <play|pause|frame|speed|info>
     * VMDアニメーションのリアルタイム制御
     */
    private void doAnim(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMsg(sender, TextFormatting.GRAY, "使い方:");
            sendMsg(sender, TextFormatting.WHITE, "/cpm anim play    - 再生");
            sendMsg(sender, TextFormatting.WHITE, "/cpm anim pause   - 一時停止");
            sendMsg(sender, TextFormatting.WHITE, "/cpm anim frame <N> - 指定フレームにジャンプ");
            sendMsg(sender, TextFormatting.WHITE, "/cpm anim speed <倍率> - 再生速度変更 (30=原速)");
            sendMsg(sender, TextFormatting.WHITE, "/cpm anim info    - アニメーション状態を表示");
            return;
        }

        if (!ModelManager.hasAnimation()) {
            sendMsg(sender, TextFormatting.YELLOW, "アニメーションが読み込まれていません。");
            sendMsg(sender, TextFormatting.GRAY, "PMXモデル + VMDファイルを設定してください。");
            return;
        }

        switch (args[1].toLowerCase()) {
            case "play":
                if (!ModelManager.isAnimationPlaying()) ModelManager.toggleAnimation();
                sendMsg(sender, TextFormatting.GREEN, "▶ アニメーション再生");
                break;

            case "pause":
                if (ModelManager.isAnimationPlaying()) ModelManager.toggleAnimation();
                sendMsg(sender, TextFormatting.YELLOW, "⏸ アニメーション一時停止");
                break;

            case "frame":
                if (args.length < 3) {
                    sendMsg(sender, TextFormatting.WHITE, String.format("現在のフレーム: %.1f", ModelManager.getCurrentFrame()));
                    return;
                }
                try {
                    float frame = Float.parseFloat(args[2]);
                    ModelManager.setCurrentFrame(frame);
                    sendMsg(sender, TextFormatting.GREEN, String.format("フレーム %.1f にジャンプ", frame));
                } catch (NumberFormatException e) {
                    sendMsg(sender, TextFormatting.RED, "無効な数値: " + args[2]);
                }
                break;

            case "speed":
                if (args.length < 3) {
                    sendMsg(sender, TextFormatting.WHITE, String.format("現在の再生速度: %.1f fps", ModConfig.vmdPlaybackSpeed));
                    return;
                }
                try {
                    float speed = Float.parseFloat(args[2]);
                    ModConfig.vmdPlaybackSpeed = Math.max(1.0f, Math.min(120.0f, speed));
                    ModConfig.save(); // cfgファイルに永続化
                    sendMsg(sender, TextFormatting.GREEN, String.format("再生速度を %.1f fps に変更", ModConfig.vmdPlaybackSpeed));
                } catch (NumberFormatException e) {
                    sendMsg(sender, TextFormatting.RED, "無効な数値: " + args[2]);
                }
                break;

            case "info":
                int maxFrame = ModelManager.getCurrentMotion() != null ? ModelManager.getCurrentMotion().maxFrame : 0;
                sendMsg(sender, TextFormatting.GOLD, "=== アニメーション情報 ===");
                sendMsg(sender, TextFormatting.WHITE, "VMD: " + ModConfig.vmdFileName);
                sendMsg(sender, TextFormatting.WHITE, String.format("フレーム: %.1f / %d", ModelManager.getCurrentFrame(), maxFrame));
                sendMsg(sender, TextFormatting.WHITE, String.format("再生速度: %.1f fps (%.2fx)", ModConfig.vmdPlaybackSpeed, ModConfig.vmdPlaybackSpeed / 30.0f));
                sendMsg(sender, TextFormatting.WHITE, "ループ: " + (ModConfig.vmdLoop ? "ON" : "OFF"));
                sendMsg(sender, TextFormatting.WHITE, "状態: " + (ModelManager.isAnimationPlaying() ? "再生中" : "一時停止"));
                break;

            default:
                sendMsg(sender, TextFormatting.RED, "不明なアニメーション操作: " + args[1]);
                break;
        }
    }

    /**
     * /cpm set <property> <value>
     * リアルタイムでトランスフォーム値を変更する (cfgファイルには即時反映しない)
     */
    private void doSet(ICommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMsg(sender, TextFormatting.RED, "使い方: /cpm set <項目> <値>");
            sendMsg(sender, TextFormatting.GRAY, "例: /cpm set modelScale 0.1");
            return;
        }

        String prop = args[1];
        float value;
        try {
            value = Float.parseFloat(args[2]);
        } catch (NumberFormatException e) {
            sendMsg(sender, TextFormatting.RED, "無効な数値: " + args[2]);
            return;
        }

        boolean found = true;
        switch (prop) {
            case "modelScale":   ModConfig.modelScale = value; break;
            case "scaleX":       ModConfig.scaleX = value;     break;
            case "scaleY":       ModConfig.scaleY = value;     break;
            case "scaleZ":       ModConfig.scaleZ = value;     break;
            case "offsetX":      ModConfig.offsetX = value;    break;
            case "offsetY":      ModConfig.offsetY = value;    break;
            case "offsetZ":      ModConfig.offsetZ = value;    break;
            case "rotationX":    ModConfig.rotationX = value;  break;
            case "rotationY":    ModConfig.rotationY = value;  break;
            case "rotationZ":    ModConfig.rotationZ = value;  break;
            default:
                found = false;
                break;
        }

        if (found) {
            ModConfig.save(); // cfgファイルに永続化
            sendMsg(sender, TextFormatting.GREEN, prop + " = " + value);
            // 最終スケールも表示
            if (prop.contains("scale") || prop.contains("Scale")) {
                sendMsg(sender, TextFormatting.GRAY, String.format(
                        "最終スケール: X=%.4f  Y=%.4f  Z=%.4f",
                        ModConfig.modelScale * ModConfig.scaleX,
                        ModConfig.modelScale * ModConfig.scaleY,
                        ModConfig.modelScale * ModConfig.scaleZ));
            }
        } else {
            sendMsg(sender, TextFormatting.RED, "不明な項目: " + prop);
            sendMsg(sender, TextFormatting.GRAY, "設定可能: " + String.join(", ", SETTABLE_PROPS));
        }
    }

    /**
     * /cpm scale <value> — 全体スケールのショートカット
     */
    private void doScaleShortcut(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMsg(sender, TextFormatting.WHITE, String.format("現在の全体スケール: %.4f", ModConfig.modelScale));
            sendMsg(sender, TextFormatting.GRAY, "変更: /cpm scale <値>");
            return;
        }
        try {
            float value = Float.parseFloat(args[1]);
            ModConfig.modelScale = value;
            ModConfig.save(); // cfgファイルに永続化
            sendMsg(sender, TextFormatting.GREEN, String.format("全体スケールを %.4f に変更しました", value));
        } catch (NumberFormatException e) {
            sendMsg(sender, TextFormatting.RED, "無効な数値: " + args[1]);
        }
    }

    // ========================================
    // マッピングコマンド
    // ========================================

    /**
     * /cpm mapping <info|set|action|automap|list|reload|pivot>
     */
    private void doMapping(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMsg(sender, TextFormatting.GRAY, "使い方:");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping info       - 現在のマッピングを表示");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping set <パーツ> <名前> - パーツを設定");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping action <アクション> <VMD> - アクションVMDを設定");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping automap    - PMXボーンから自動マッピング");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping list       - モデルのメッシュ/ボーン名を表示");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping pivot <パーツ> <x> <y> <z> - 回転中心を設定");
            sendMsg(sender, TextFormatting.WHITE, "/cpm mapping reload     - マッピングを再読み込み");
            return;
        }

        switch (args[1].toLowerCase()) {
            case "info":
                sendMsg(sender, TextFormatting.GOLD, "=== パーツマッピング ===");
                for (java.util.Map.Entry<String, String> e : BoneMapping.getAllPartMappings().entrySet()) {
                    String val = e.getValue().isEmpty() ? "(未設定)" : e.getValue();
                    sendMsg(sender, TextFormatting.WHITE, "  " + e.getKey() + " → " + val);
                }
                sendMsg(sender, TextFormatting.GOLD, "=== アクションVMD ===");
                for (java.util.Map.Entry<String, String> e : BoneMapping.getAllActionMappings().entrySet()) {
                    String val = e.getValue().isEmpty() ? "(未設定)" : e.getValue();
                    sendMsg(sender, TextFormatting.WHITE, "  " + e.getKey() + " → " + val);
                }
                sendMsg(sender, TextFormatting.GRAY, "現在のアクション: " + ActionAnimator.getCurrentAction().name());
                break;

            case "set":
                if (args.length < 4) {
                    sendMsg(sender, TextFormatting.RED, "使い方: /cpm mapping set <パーツ> <モデル名>");
                    sendMsg(sender, TextFormatting.GRAY, "パーツ: head, body, right_arm, left_arm, right_leg, left_leg");
                    return;
                }
                BoneMapping.setPartMapping(args[2], args[3]);
                BoneMapping.save();
                sendMsg(sender, TextFormatting.GREEN, args[2] + " → " + args[3] + " に設定しました");
                break;

            case "action":
                if (args.length < 4) {
                    sendMsg(sender, TextFormatting.RED, "使い方: /cpm mapping action <アクション> <VMDファイル>");
                    sendMsg(sender, TextFormatting.GRAY, "アクション: idle_vmd, walk_vmd, run_vmd, sneak_vmd, attack_vmd, jump_vmd, swim_vmd, dance_vmd");
                    return;
                }
                BoneMapping.setActionVmd(args[2], args[3]);
                BoneMapping.save();
                ActionAnimator.clearCache();
                sendMsg(sender, TextFormatting.GREEN, args[2] + " → " + args[3] + " に設定しました");
                break;

            case "automap":
                ModelData model = ModelManager.getModel();
                if (model != null && model.hasSkeleton) {
                    BoneMapping.autoMapFromModel(model);
                    sendMsg(sender, TextFormatting.GREEN, "PMXボーンから自動マッピングしました");
                    sendMsg(sender, TextFormatting.GRAY, "/cpm mapping info で確認してください");
                } else {
                    sendMsg(sender, TextFormatting.YELLOW, "ボーン付きモデルが読み込まれていません");
                }
                break;

            case "list":
                ModelData m = ModelManager.getModel();
                if (m == null || !m.isValid) {
                    sendMsg(sender, TextFormatting.RED, "モデルが読み込まれていません");
                    return;
                }
                if (m.hasSkeleton) {
                    sendMsg(sender, TextFormatting.GOLD, "=== ボーン一覧 ===");
                    List<String> boneNames = BoneMapping.listModelBoneNames(m);
                    for (int i = 0; i < Math.min(boneNames.size(), 30); i++) {
                        sendMsg(sender, TextFormatting.WHITE, "  [" + i + "] " + boneNames.get(i));
                    }
                    if (boneNames.size() > 30) {
                        sendMsg(sender, TextFormatting.GRAY, "  ... 他 " + (boneNames.size() - 30) + " ボーン");
                    }
                } else {
                    sendMsg(sender, TextFormatting.GOLD, "=== メッシュ一覧 ===");
                    List<String> meshNames = BoneMapping.listModelMeshNames(m);
                    for (int i = 0; i < meshNames.size(); i++) {
                        sendMsg(sender, TextFormatting.WHITE, "  [" + i + "] " + meshNames.get(i));
                    }
                    sendMsg(sender, TextFormatting.GRAY, "→ /cpm mapping set <パーツ> <メッシュ名> で対応付け");
                }
                break;

            case "pivot":
                if (args.length < 6) {
                    sendMsg(sender, TextFormatting.RED, "使い方: /cpm mapping pivot <パーツ> <x> <y> <z>");
                    return;
                }
                try {
                    float px = Float.parseFloat(args[3]);
                    float py = Float.parseFloat(args[4]);
                    float pz = Float.parseFloat(args[5]);
                    BoneMapping.setPivot(args[2], px, py, pz);
                    BoneMapping.save();
                    sendMsg(sender, TextFormatting.GREEN, String.format(
                            "%s のピボット: (%.2f, %.2f, %.2f)", args[2], px, py, pz));
                } catch (NumberFormatException e) {
                    sendMsg(sender, TextFormatting.RED, "無効な数値です");
                }
                break;

            case "reload":
                BoneMapping.reload();
                ActionAnimator.clearCache();
                sendMsg(sender, TextFormatting.GREEN, "ボーンマッピングを再読み込みしました");
                break;

            default:
                sendMsg(sender, TextFormatting.RED, "不明な操作: " + args[1]);
                break;
        }
    }

    // ========================================
    // カメラコマンド
    // ========================================

    private void doCamera(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMsg(sender, TextFormatting.GRAY, "/cpm camera on/off/info");
            return;
        }
        switch (args[1].toLowerCase()) {
            case "on":
                CameraMotionHandler.setEnabled(true);
                sendMsg(sender, TextFormatting.GREEN, "カメラモーションを有効にしました");
                break;
            case "off":
                CameraMotionHandler.setEnabled(false);
                sendMsg(sender, TextFormatting.YELLOW, "カメラモーションを無効にしました");
                break;
            case "info":
                sendMsg(sender, TextFormatting.WHITE, "カメラ: " + (ModConfig.cameraEnabled ? "ON" : "OFF"));
                sendMsg(sender, TextFormatting.WHITE, "カメラVMD: " + ModConfig.vmdCameraFileName);
                sendMsg(sender, TextFormatting.WHITE, "カメラスケール: " + ModConfig.cameraScale);
                sendMsg(sender, TextFormatting.WHITE, "カメラモーション読込: " + (ModelManager.hasCameraMotion() ? "OK" : "なし"));
                break;
            default:
                sendMsg(sender, TextFormatting.RED, "不明: " + args[1]);
        }
    }

    // ========================================
    // ダンスコマンド
    // ========================================

    private void doDance(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMsg(sender, TextFormatting.GRAY, "/cpm dance on/off");
            sendMsg(sender, TextFormatting.GRAY, "ダンスモードを強制ON/OFFします");
            return;
        }
        switch (args[1].toLowerCase()) {
            case "on":
                ActionAnimator.setForceDance(true);
                sendMsg(sender, TextFormatting.GREEN, "ダンスモードをONにしました");
                break;
            case "off":
                ActionAnimator.setForceDance(false);
                sendMsg(sender, TextFormatting.GREEN, "ダンスモードをOFFにしました");
                break;
            default:
                sendMsg(sender, TextFormatting.RED, "不明: " + args[1]);
        }
    }

    // ========================================
    // ユーティリティ
    // ========================================

    private void sendMsg(ICommandSender sender, TextFormatting color, String msg) {
        sender.sendMessage(new TextComponentString(color + msg));
    }

    public static void register() {
        ClientCommandHandler.instance.registerCommand(new ReloadCommand());
    }
}
