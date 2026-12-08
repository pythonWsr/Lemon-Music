/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

public final class UnifiedConfigStore {

    private static final String FILE_NAME = "window_boat_config.properties";
    private static final Map<String, UnifiedConfigStore> INSTANCES =
            new HashMap<String, UnifiedConfigStore>();
    private static final PersistenceWorker PERSISTENCE_WORKER = new PersistenceWorker();

    private final File file;
    private final File temporaryFile;
    private final File backupFile;
    private final Properties properties = new Properties();

    private UnifiedConfigStore(File target) {
        file = target;
        temporaryFile = new File(target.getPath() + ".tmp");
        backupFile = new File(target.getPath() + ".bak");
        loadFromDisk();
    }

    public static UnifiedConfigStore get(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        Context applicationContext = context.getApplicationContext();
        Context safeContext = applicationContext != null ? applicationContext : context;
        return get(safeContext.getFilesDir());
    }

    public static UnifiedConfigStore get(File filesDirectoryOrTarget) {
        if (filesDirectoryOrTarget == null) {
            throw new IllegalArgumentException("file == null");
        }
        File target;
        if (FILE_NAME.equals(filesDirectoryOrTarget.getName())) {
            target = filesDirectoryOrTarget;
        } else {
            target = new File(filesDirectoryOrTarget, FILE_NAME);
        }

        String key;
        try {
            key = target.getCanonicalPath();
        } catch (IOException ignored) {
            key = target.getAbsolutePath();
        }
        synchronized (INSTANCES) {
            UnifiedConfigStore result = INSTANCES.get(key);
            if (result == null) {
                result = new UnifiedConfigStore(target);
                INSTANCES.put(key, result);
            }
            return result;
        }
    }

    public synchronized boolean contains(String key) {
        return key != null && properties.containsKey(key);
    }

    public synchronized boolean getBoolean(String key, boolean defaultValue) {
        String value = properties.getProperty(key);
        if (value == null) return defaultValue;
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return defaultValue;
    }

    public synchronized float getFloat(String key, float defaultValue) {
        String value = properties.getProperty(key);
        if (value == null) return defaultValue;
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    public synchronized int getInt(String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    public synchronized String getString(String key, String defaultValue) {
        String value = properties.getProperty(key);
        return value == null ? defaultValue : value;
    }

    public Editor edit() {
        return new Editor(this);
    }

    private synchronized void applyChanges(Map<String, String> changes) {
        Properties updated = new Properties();
        updated.putAll(properties);
        for (Map.Entry<String, String> entry : changes.entrySet()) {
            String key = entry.getKey();
            if (key == null) continue;
            String value = entry.getValue();
            if (value == null) {
                updated.remove(key);
            } else {
                updated.setProperty(key, value);
            }
        }

        properties.clear();
        properties.putAll(updated);
        PERSISTENCE_WORKER.enqueue(this, updated);
    }

    private void loadFromDisk() {
        boolean loaded = loadProperties(file, properties);
        if (!loaded && backupFile.exists()) {
            Properties recovered = new Properties();
            if (loadProperties(backupFile, recovered)) {
                properties.clear();
                properties.putAll(recovered);
                copyFile(backupFile, file);
            }
        }
        if (temporaryFile.exists()) {
            temporaryFile.delete();
        }
    }

    private static boolean loadProperties(File source, Properties destination) {
        if (!source.exists() || !source.isFile()) return false;
        FileInputStream input = null;
        try {
            input = new FileInputStream(source);
            destination.load(input);
            return true;
        } catch (IOException ignored) {
            destination.clear();
            return false;
        } catch (IllegalArgumentException ignored) {
            destination.clear();
            return false;
        } catch (SecurityException ignored) {
            destination.clear();
            return false;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private boolean persist(Properties values) {
        File parent = file.getParentFile();
        try {
            if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
                return false;
            }
        } catch (SecurityException ignored) {
            return false;
        }

        if (!writeProperties(temporaryFile, values)) return false;

        boolean hadOriginal = file.exists();
        boolean originalMoved = false;
        try {
            if (backupFile.exists() && !backupFile.delete()) {
                temporaryFile.delete();
                return false;
            }

            if (hadOriginal) {
                originalMoved = file.renameTo(backupFile);
                if (!originalMoved) {
                    if (!copyFile(file, backupFile)) {
                        temporaryFile.delete();
                        return false;
                    }
                    if (!file.delete()) {
                        boolean copied = copyFile(temporaryFile, file);
                        temporaryFile.delete();
                        if (copied) backupFile.delete();
                        return copied;
                    }
                    originalMoved = true;
                }
            }

            boolean installed = temporaryFile.renameTo(file);
            if (!installed) {
                installed = copyFile(temporaryFile, file);
                temporaryFile.delete();
            }
            if (installed) {
                backupFile.delete();
                return true;
            }

            if (originalMoved && backupFile.exists()) {
                if (file.exists()) file.delete();
                if (!backupFile.renameTo(file)) copyFile(backupFile, file);
            }
            return false;
        } catch (SecurityException ignored) {
            if (originalMoved && backupFile.exists() && !file.exists()) {
                try {
                    if (!backupFile.renameTo(file)) copyFile(backupFile, file);
                } catch (SecurityException ignoredAgain) {
                }
            }
            return false;
        } finally {
            if (temporaryFile.exists()) temporaryFile.delete();
        }
    }

    private static boolean writeProperties(File target, Properties values) {
        FileOutputStream output = null;
        try {
            output = new FileOutputStream(target);
            values.store(output, "Barbatos unified configuration");
            output.flush();
            output.getFD().sync();
            return true;
        } catch (IOException ignored) {
            return false;
        } catch (SecurityException ignored) {
            return false;
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static boolean copyFile(File source, File destination) {
        FileInputStream input = null;
        FileOutputStream output = null;
        try {
            input = new FileInputStream(source);
            output = new FileOutputStream(destination);
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            output.flush();
            output.getFD().sync();
            return true;
        } catch (IOException ignored) {
            return false;
        } catch (SecurityException ignored) {
            return false;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static final class PersistenceWorker implements Runnable {
        private static final long NANOS_PER_MILLISECOND = 1000000L;
        private static final long COALESCE_DELAY_NANOS = 50L * NANOS_PER_MILLISECOND;

        private final Map<UnifiedConfigStore, PendingWrite> pending =
                new LinkedHashMap<UnifiedConfigStore, PendingWrite>();
        private final Thread thread;

        PersistenceWorker() {
            thread = new Thread(this, "UnifiedConfigStore-Writer");
            thread.setDaemon(true);
            thread.start();
        }

        synchronized void enqueue(UnifiedConfigStore store, Properties values) {
            Properties snapshot = new Properties();
            snapshot.putAll(values);
            pending.put(store, new PendingWrite(snapshot,
                    System.nanoTime() + COALESCE_DELAY_NANOS));
            notifyAll();
        }

        public void run() {
            while (true) {
                UnifiedConfigStore store = null;
                Properties snapshot = null;
                synchronized (this) {
                    while (store == null) {
                        long now = System.nanoTime();
                        long waitNanos = Long.MAX_VALUE;
                        for (Map.Entry<UnifiedConfigStore, PendingWrite> entry
                                : pending.entrySet()) {
                            PendingWrite write = entry.getValue();
                            long remaining = write.readyAtNanos - now;
                            if (remaining <= 0L) {
                                store = entry.getKey();
                                snapshot = write.values;
                                break;
                            }
                            if (remaining < waitNanos) waitNanos = remaining;
                        }
                        if (store == null) {
                            try {
                                if (pending.isEmpty()) {
                                    wait();
                                } else {
                                    long waitMillis = waitNanos / NANOS_PER_MILLISECOND;
                                    int extraNanos = (int) (waitNanos % NANOS_PER_MILLISECOND);
                                    wait(waitMillis, extraNanos);
                                }
                            } catch (InterruptedException ignored) {
                            }
                        } else {
                            pending.remove(store);
                        }
                    }
                }

                try {
                    store.persist(snapshot);
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    private static final class PendingWrite {
        final Properties values;
        final long readyAtNanos;

        PendingWrite(Properties pendingValues, long readyAt) {
            values = pendingValues;
            readyAtNanos = readyAt;
        }
    }

    public static final class Editor {
        private final UnifiedConfigStore store;
        private final Map<String, String> changes = new HashMap<String, String>();

        private Editor(UnifiedConfigStore targetStore) {
            store = targetStore;
        }

        public synchronized Editor putBoolean(String key, boolean value) {
            changes.put(key, Boolean.toString(value));
            return this;
        }

        public synchronized Editor putFloat(String key, float value) {
            changes.put(key, Float.toString(value));
            return this;
        }

        public synchronized Editor putInt(String key, int value) {
            changes.put(key, Integer.toString(value));
            return this;
        }

        public synchronized Editor putString(String key, String value) {
            changes.put(key, value);
            return this;
        }

        public void apply() {
            Map<String, String> snapshot;
            synchronized (this) {
                snapshot = new HashMap<String, String>(changes);
            }
            store.applyChanges(snapshot);
        }
    }
}
