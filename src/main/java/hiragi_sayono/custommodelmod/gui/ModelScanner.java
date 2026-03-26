package hiragi_sayono.custommodelmod.gui;

import hiragi_sayono.custommodelmod.CustomModelMod;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * モデルスキャナー
 * ================
 * custommodelmod/ フォルダとその子フォルダを走査して
 * 利用可能なモデルファイルを一覧化する。
 *
 * ■ 対応拡張子: .obj, .gltf, .glb, .pmx
 *
 * ■ フォルダ構成例:
 *   custommodelmod/
 *   ├── player_model.obj
 *   ├── miku/
 *   │   ├── miku.pmx
 *   │   ├── tex/body.png
 *   │   └── dance.vmd
 *   ├── knight/
 *   │   ├── knight.obj
 *   │   └── knight_texture.png
 *   └── robot/
 *       └── robot.glb
 *
 * スキャン結果は相対パスで返される (例: "miku/miku.pmx")
 */
public class ModelScanner {

    /** 対応するモデルファイルの拡張子 */
    private static final String[] MODEL_EXTENSIONS = {".obj", ".gltf", ".glb", ".pmx", ".vrm"};

    /** 対応するVMDファイルの拡張子 */
    private static final String[] VMD_EXTENSIONS = {".vmd"};

    /** 対応するテクスチャの拡張子 */
    private static final String[] TEXTURE_EXTENSIONS = {".png", ".jpg", ".jpeg", ".bmp", ".tga"};

    /**
     * 発見されたモデルの情報
     */
    public static class ModelEntry {
        /** モデルディレクトリからの相対パス (例: "miku/miku.pmx") */
        public final String relativePath;

        /** 表示名 (例: "miku/miku.pmx" → "miku") */
        public final String displayName;

        /** ファイル名のみ (例: "miku.pmx") */
        public final String fileName;

        /** モデルが入っているフォルダ名 (ルートなら "") */
        public final String folderName;

        /** ファイルの絶対パス */
        public final File file;

        /** ファイルサイズ (バイト) */
        public final long fileSize;

        /** 形式 ("OBJ", "glTF", "GLB", "PMX") */
        public final String format;

        /** 同じフォルダにあるVMDファイルのリスト */
        public final List<String> vmdFiles = new ArrayList<>();

        /** 同じフォルダにあるテクスチャファイル数 */
        public int textureCount = 0;

        public ModelEntry(String relativePath, File file) {
            this.relativePath = relativePath;
            this.file = file;
            this.fileName = file.getName();
            this.fileSize = file.length();

            // フォルダ名を抽出 (最初の / まで)
            int slashIdx = relativePath.indexOf('/');
            if (slashIdx < 0) slashIdx = relativePath.indexOf('\\');
            this.folderName = slashIdx > 0 ? relativePath.substring(0, slashIdx) : "";

            // 表示名: ファイル名(拡張子なし)、フォルダがあればフォルダ/ファイル名
            int dotIdx = fileName.lastIndexOf('.');
            String baseName = dotIdx > 0 ? fileName.substring(0, dotIdx) : fileName;
            if (!folderName.isEmpty()) {
                // フォルダ深い場合はパスを含めて表示
                String pathWithoutExt = relativePath;
                int extDot = pathWithoutExt.lastIndexOf('.');
                if (extDot > 0) pathWithoutExt = pathWithoutExt.substring(0, extDot);
                this.displayName = pathWithoutExt;
            } else {
                this.displayName = baseName;
            }

            // 形式判定
            String ext = fileName.toLowerCase();
            if (ext.endsWith(".pmx")) this.format = "PMX";
            else if (ext.endsWith(".obj")) this.format = "OBJ";
            else if (ext.endsWith(".glb")) this.format = "GLB";
            else if (ext.endsWith(".gltf")) this.format = "glTF";
            else if (ext.endsWith(".vrm")) this.format = "VRM";
            else this.format = "???";
        }

        /**
         * ファイルサイズを人間に読みやすい形式で返す
         */
        public String getFileSizeDisplay() {
            if (fileSize < 1024) return fileSize + " B";
            if (fileSize < 1024 * 1024) return String.format("%.1f KB", fileSize / 1024.0);
            return String.format("%.1f MB", fileSize / (1024.0 * 1024.0));
        }

        @Override
        public String toString() {
            return displayName + " [" + format + "]";
        }
    }

    /**
     * モデルディレクトリをスキャンして利用可能なモデルをリストアップする。
     * 再帰的に全サブフォルダを走査する。
     *
     * @return 発見されたモデルのリスト
     */
    public static List<ModelEntry> scan() {
        List<ModelEntry> entries = new ArrayList<>();
        File baseDir = CustomModelMod.modelDirectory;

        if (baseDir == null || !baseDir.exists()) {
            return entries;
        }

        scanDirectoryRecursive(baseDir, "", entries);

        // 各モデルのフォルダ内にあるVMD/テクスチャ情報を付加
        for (ModelEntry entry : entries) {
            File modelDir = entry.file.getParentFile();
            scanCompanionFiles(modelDir, entry);
        }

        return entries;
    }

    /**
     * 指定ディレクトリとサブフォルダを再帰的に走査
     */
    private static void scanDirectoryRecursive(File dir, String prefix, List<ModelEntry> entries) {
        File[] files = dir.listFiles();
        if (files == null) return;

        Arrays.sort(files, Comparator.comparing(File::getName));

        for (File file : files) {
            if (file.getName().startsWith(".")) continue;
            if (file.isFile() && isModelFile(file.getName())) {
                entries.add(new ModelEntry(prefix + file.getName(), file));
            } else if (file.isDirectory()) {
                scanDirectoryRecursive(file, prefix + file.getName() + "/", entries);
            }
        }
    }

    /**
     * モデルと同じフォルダにあるVMD/テクスチャを探す
     */
    private static void scanCompanionFiles(File dir, ModelEntry entry) {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (!file.isFile()) continue;
            String name = file.getName().toLowerCase();

            // VMDファイル
            for (String ext : VMD_EXTENSIONS) {
                if (name.endsWith(ext)) {
                    // 相対パス
                    String vmdRelative = entry.folderName.isEmpty()
                            ? file.getName()
                            : entry.folderName + "/" + file.getName();
                    entry.vmdFiles.add(vmdRelative);
                }
            }

            // テクスチャ
            for (String ext : TEXTURE_EXTENSIONS) {
                if (name.endsWith(ext)) {
                    entry.textureCount++;
                }
            }
        }

        // texサブフォルダのテクスチャもカウント
        File texDir = new File(dir, "tex");
        if (texDir.exists() && texDir.isDirectory()) {
            File[] texFiles = texDir.listFiles();
            if (texFiles != null) {
                for (File f : texFiles) {
                    String name = f.getName().toLowerCase();
                    for (String ext : TEXTURE_EXTENSIONS) {
                        if (name.endsWith(ext)) entry.textureCount++;
                    }
                }
            }
        }
    }

    /**
     * モデルファイルかどうか判定
     */
    private static boolean isModelFile(String name) {
        String lower = name.toLowerCase();
        for (String ext : MODEL_EXTENSIONS) {
            if (lower.endsWith(ext)) return true;
        }
        return false;
    }
}
