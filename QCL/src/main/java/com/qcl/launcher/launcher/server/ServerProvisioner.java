package com.qcl.launcher.launcher.server;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** One creation job. A server becomes visible to scanAll only after its entire folder is ready. */
public final class ServerProvisioner {
    public interface Progress extends MultiSourceDownload.ProgressListener {
        void preparing();
    }

    private final AtomicBoolean cancelled = new AtomicBoolean();
    private boolean committed;

    public synchronized boolean cancel() {
        if (committed) return false;
        cancelled.set(true);
        return true;
    }

    private void checkpoint() throws IOException {
        if (cancelled.get() || Thread.currentThread().isInterrupted())
            throw new MultiSourceDownload.CancelledException();
    }

    public ServerConfig create(File root, String title, ServerCore core, String version, boolean online,
                               int memory, Progress progress) throws IOException {
        checkpoint();
        if (core == null || title.trim().isEmpty() || version == null || version.trim().isEmpty())
            throw new IOException("Invalid server settings");
        ServerCoreDownload.Artifact artifact = ServerCoreDownload.resolveLatest(core, version, cancelled);
        checkpoint();
        if (!root.isDirectory() && !root.mkdirs() && !root.isDirectory())
            throw new IOException("Cannot create server directory");
        // No user-controlled string or network filename is used for this directory.
        File folder = new File(root, core.getId() + "-" + UUID.randomUUID());
        if (!folder.mkdir()) throw new IOException("Server directory unavailable");
        try {
            File jar = ServerCoreDownload.download(artifact, folder, progress, cancelled);
            checkpoint();
            progress.preparing();
            ServerConfig config = ServerConfig.create(title, core.getId(), version, folder);
            config.port = core.getDefaultPort();
            config.coreFile = jar.getName();
            config.onlineMode = online;
            config.maxMemoryMb = Math.min(8192, Math.max(512, memory));
            prepare(config);
            checkpoint();
            return commit(config);
        } finally {
            // Only our new, unpublished directory. Never recurse through a user's world or symlinks.
            if (!committed) {
                File[] fresh = folder.listFiles();
                if (fresh != null) for (File child : fresh) child.delete();
                folder.delete();
            }
        }
    }

    static void prepare(ServerConfig config) throws IOException {
        ServerInstallTask installer = new ServerInstallTask(config.getDir().getAbsolutePath(), config.coreFile)
                .setCoreId(config.coreId).setMcVersion(config.mcVersion).setPort(config.port)
                .setOnlineMode(config.onlineMode).setMaxHeapMb(config.maxMemoryMb).prepareOnly();
        if (!installer.run(null) || !new File(config.getDir(), "server.properties").isFile())
            throw new IOException("server.properties / eula.txt");
    }

    synchronized ServerConfig commit(ServerConfig config) throws IOException {
        checkpoint();
        if (!config.save()) throw new IOException(ServerConfig.FILE_NAME);
        ServerConfig saved = ServerConfig.load(config.getDir());
        if (saved == null || !config.coreFile.equals(saved.coreFile) || saved.onlineMode != config.onlineMode
                || saved.port != config.port || !saved.mcVersion.equals(config.mcVersion)
                || saved.maxMemoryMb != config.maxMemoryMb)
            throw new IOException("Read back " + ServerConfig.FILE_NAME);
        committed = true;
        return saved;
    }
}
