package hiragi_sayono.custommodelmod.gui;

import hiragi_sayono.custommodelmod.CustomModelMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * キーバインドハンドラ
 * ====================
 * F7キーでモデル選択GUIを開閉する。
 *
 * ■ キー設定:
 *   デフォルト: F7
 *   Minecraftの操作設定画面から変更可能 (カテゴリ: Custom Player Model)
 */
@SideOnly(Side.CLIENT)
public class KeyBindHandler {

    /** GUI開閉キー */
    private static KeyBinding keyOpenGui;

    /**
     * キーバインドを登録する (init で呼ぶ)
     */
    public static void register() {
        keyOpenGui = new KeyBinding(
                "Open Model Selector",           // 表示名
                Keyboard.KEY_F7,                  // デフォルトキー
                "Custom Player Model"             // カテゴリ名
        );
        ClientRegistry.registerKeyBinding(keyOpenGui);
    }

    /**
     * キーバインドのキーコードを返す (GUI内でのキー判定用)
     */
    public static int getKeyCode() {
        return keyOpenGui != null ? keyOpenGui.getKeyCode() : Keyboard.KEY_F7;
    }

    /**
     * キー入力イベント
     */
    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (keyOpenGui != null && keyOpenGui.isPressed()) {
            Minecraft mc = Minecraft.getMinecraft();

            // 既にGUIが開いている場合は閉じる
            if (mc.currentScreen instanceof GuiModelSelect) {
                mc.displayGuiScreen(null);
            } else if (mc.currentScreen == null) {
                // ゲーム中のみ開く
                mc.displayGuiScreen(new GuiModelSelect());
            }
        }
    }
}
