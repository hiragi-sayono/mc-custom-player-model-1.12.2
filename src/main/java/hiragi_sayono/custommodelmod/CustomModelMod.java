package hiragi_sayono.custommodelmod;

import hiragi_sayono.custommodelmod.config.ModConfig;
import hiragi_sayono.custommodelmod.render.PlayerRenderHandler;
import hiragi_sayono.custommodelmod.event.ReloadCommand;
import hiragi_sayono.custommodelmod.gui.KeyBindHandler;
import hiragi_sayono.custommodelmod.render.CameraMotionHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Custom Player Model MOD
 *
 * ログシステム:
 *   .minecraft/custommodelmod-logs/cpm-latest.log  (現在のログ)
 *   .minecraft/custommodelmod-logs/cpm-YYYYMMDD-HHmmss.log.zip (過去ログ自動圧縮)
 *
 *   非同期キュー + 専用スレッドでファイルI/Oを行い、
 *   MODのメイン処理や描画スレッドをブロックしない。
 */
@Mod(modid = CustomModelMod.MODID, name = CustomModelMod.NAME, version = CustomModelMod.VERSION)
public class CustomModelMod {

    public static final String MODID = "custommodelmod";
    public static final String NAME = "Custom Player Model";
    public static final String VERSION = "1.0.0";

    private static final Logger LOG4J = LogManager.getLogger(MODID);

    /** ファイルログ付きLoggerラッパー (既存コード互換) */
    public static final ModLogger LOGGER = new ModLogger();

    public static class ModLogger {
        public void info(String msg, Object... args)  { LOG4J.info(msg, args);  enqueue("INFO",  fmt(msg, args), extractThrowable(args)); }
        public void warn(String msg, Object... args)   { LOG4J.warn(msg, args);  enqueue("WARN",  fmt(msg, args), extractThrowable(args)); }
        public void error(String msg, Object... args) { LOG4J.error(msg, args); enqueue("ERROR", fmt(msg, args), extractThrowable(args)); }
        public void debug(String msg, Object... args) { LOG4J.debug(msg, args); enqueue("DEBUG", fmt(msg, args), null); }

        private Throwable extractThrowable(Object[] args) {
            if (args != null && args.length > 0 && args[args.length - 1] instanceof Throwable)
                return (Throwable) args[args.length - 1];
            return null;
        }

        private String fmt(String pattern, Object[] args) {
            if (args == null || args.length == 0) return pattern;
            StringBuilder sb = new StringBuilder(pattern.length() + 32);
            int ai = 0, len = pattern.length();
            for (int i = 0; i < len; i++) {
                if (i < len - 1 && pattern.charAt(i) == '{' && pattern.charAt(i + 1) == '}' && ai < args.length) {
                    Object a = args[ai++];
                    sb.append(a instanceof Throwable ? ((Throwable) a).getMessage() : a);
                    i++;
                } else {
                    sb.append(pattern.charAt(i));
                }
            }
            return sb.toString();
        }
    }

    // ===================================================================
    // 非同期ログシステム
    // ===================================================================

    private static final ConcurrentLinkedQueue<LogEntry> logQueue = new ConcurrentLinkedQueue<>();
    private static volatile boolean logRunning = false;
    private static Thread logThread;
    private static volatile PrintWriter fileLog;
    private static File logDirectory;
    private static final int MAX_LOG_FILES = 5;

    private static class LogEntry {
        final long timestamp;
        final String level;
        final String message;
        final Throwable throwable;
        LogEntry(long ts, String lvl, String msg, Throwable t) {
            timestamp = ts; level = lvl; message = msg; throwable = t;
        }
    }

    private static void enqueue(String level, String message, Throwable t) {
        logQueue.offer(new LogEntry(System.currentTimeMillis(), level, message, t));
    }

    /** ファイルのみに書き込む (debug.logには出さない) */
    public static void logFile(String level, String message) {
        enqueue(level, message, null);
    }

    // モデルファイルを置くディレクトリ
    public static File modelDirectory;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ModConfig.init(event.getSuggestedConfigurationFile());

        File mcDir = event.getModConfigurationDirectory().getParentFile();
        modelDirectory = new File(mcDir, MODID);
        if (!modelDirectory.exists()) modelDirectory.mkdirs();

        logDirectory = new File(mcDir, MODID + "-logs");
        if (!logDirectory.exists()) logDirectory.mkdirs();

        initAsyncLog();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new PlayerRenderHandler());
        MinecraftForge.EVENT_BUS.register(new CameraMotionHandler());
        KeyBindHandler.register();
        MinecraftForge.EVENT_BUS.register(new KeyBindHandler());
        ReloadCommand.register();

        LOGGER.info("Custom Player Model MOD initialized (v{})", VERSION);
        LOGGER.info("Model dir: {}", modelDirectory.getAbsolutePath());
        LOGGER.info("Log dir:   {}", logDirectory.getAbsolutePath());
    }

    // ===================================================================
    // 非同期ログ初期化・スレッド
    // ===================================================================

    private static void initAsyncLog() {
        try {
            // 前回のログをzip圧縮
            File latestLog = new File(logDirectory, "cpm-latest.log");
            if (latestLog.exists() && latestLog.length() > 0) {
                compressOldLog(latestLog);
            }

            // 古いzipを削除 (MAX_LOG_FILES個まで保持)
            cleanupOldZips();

            // 新しいログファイルを開く (バッファリング、手動flush)
            fileLog = new PrintWriter(new BufferedWriter(new FileWriter(latestLog, false), 8192));
            fileLog.println("========================================");
            fileLog.println("Custom Player Model MOD v" + VERSION);
            fileLog.println("Started: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            fileLog.println("Java: " + System.getProperty("java.version") + " / OS: " + System.getProperty("os.name"));
            fileLog.println("========================================");
            fileLog.flush();
        } catch (Exception e) {
            LOG4J.error("Failed to init mod log file", e);
        }

        // 非同期書き込みスレッド (デーモン, 低優先度)
        logRunning = true;
        logThread = new Thread(CustomModelMod::logWriteLoop, "CPM-LogWriter");
        logThread.setDaemon(true);
        logThread.setPriority(Thread.MIN_PRIORITY);
        logThread.start();
    }

    /**
     * ログ書き込みループ (専用スレッド)
     * キューからバッチで取り出してまとめて書き込み、50ms間隔でflush。
     */
    private static void logWriteLoop() {
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss.SSS");
        StringBuilder batch = new StringBuilder(1024);

        while (logRunning || !logQueue.isEmpty()) {
            batch.setLength(0);
            int count = 0;

            // キューから最大100エントリをバッチ取得
            LogEntry entry;
            while (count < 100 && (entry = logQueue.poll()) != null) {
                batch.append('[').append(timeFmt.format(new Date(entry.timestamp)))
                     .append("] [").append(entry.level).append("] ")
                     .append(entry.message).append('\n');
                if (entry.throwable != null) {
                    StringWriter sw = new StringWriter();
                    entry.throwable.printStackTrace(new PrintWriter(sw));
                    batch.append(sw.toString());
                }
                count++;
            }

            if (count > 0 && fileLog != null) {
                fileLog.print(batch);
                fileLog.flush();
            }

            // キューが空なら50ms待機 (CPU使用率を抑える)
            if (logQueue.isEmpty() && logRunning) {
                try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }

        // シャットダウン: 残りを全部書き出す
        if (fileLog != null) {
            LogEntry e;
            while ((e = logQueue.poll()) != null) {
                fileLog.printf("[%s] [%s] %s%n", timeFmt.format(new Date(e.timestamp)), e.level, e.message);
                if (e.throwable != null) {
                    e.throwable.printStackTrace(fileLog);
                }
            }
            fileLog.println("========================================");
            fileLog.println("Log closed: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            fileLog.flush();
            fileLog.close();
        }
    }

    // ===================================================================
    // ログローテーション (zip圧縮)
    // ===================================================================

    /**
     * 前回のcpm-latest.logをタイムスタンプ付きzipに圧縮
     */
    private static void compressOldLog(File logFile) {
        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date(logFile.lastModified()));
        File zipFile = new File(logDirectory, "cpm-" + timestamp + ".log.zip");

        try (FileInputStream fis = new FileInputStream(logFile);
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {

            zos.setLevel(9); // 最大圧縮
            zos.putNextEntry(new ZipEntry("cpm-" + timestamp + ".log"));

            byte[] buf = new byte[4096];
            int len;
            while ((len = fis.read(buf)) > 0) {
                zos.write(buf, 0, len);
            }
            zos.closeEntry();
        } catch (Exception e) {
            LOG4J.warn("Failed to compress old log: {}", logFile.getName(), e);
        }

        logFile.delete();
    }

    /**
     * MAX_LOG_FILESを超える古いzipを削除
     */
    private static void cleanupOldZips() {
        File[] zips = logDirectory.listFiles((dir, name) -> name.startsWith("cpm-") && name.endsWith(".log.zip"));
        if (zips == null || zips.length <= MAX_LOG_FILES) return;

        // 古い順にソート
        java.util.Arrays.sort(zips, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));

        int toDelete = zips.length - MAX_LOG_FILES;
        for (int i = 0; i < toDelete; i++) {
            zips[i].delete();
        }
    }

    /** MODシャットダウン時に呼ぶ */
    public static void closeLog() {
        logRunning = false;
        if (logThread != null) {
            logThread.interrupt();
            try { logThread.join(2000); } catch (InterruptedException ignored) {}
        }
    }
}
