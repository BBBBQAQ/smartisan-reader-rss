package com.smartisan.reader.rss;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

/**
 * v5.5.6: small pure-Java disk cache used by {@link ImgLoader} for thumbnails.
 *
 * Files are named by the MD5 of the URL, written atomically (temp file + rename) and
 * bounded by a total-size budget: when a write pushes the directory above the budget,
 * the oldest files (by lastModified) are deleted until it fits again.
 */
public final class RssDiskCache {

    private RssDiskCache() {
    }

    /** Stable 32-char lowercase hex key for a URL (trimmed); null/empty -> null. */
    public static String key(String url) {
        if (url == null) return null;
        String s = url.trim();
        if (s.length() == 0) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) {
                int v = b & 0xff;
                if (v < 16) sb.append('0');
                sb.append(Integer.toHexString(v));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads the cached bytes for a key; null when absent, unreadable or empty. */
    public static byte[] read(File dir, String key) {
        if (dir == null || key == null) return null;
        File f = new File(dir, key);
        if (!f.isFile()) return null;
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            byte[] data = bos.toByteArray();
            return data.length > 0 ? data : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static final java.util.concurrent.atomic.AtomicInteger WRITE_SEQ =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private static final Object TRIM_LOCK = new Object();
    private static final int TRIM_EVERY_N_WRITES = 8;
    private static final int LARGE_WRITE_BYTES = 256 * 1024;

    /**
     * Writes bytes for a key and trims the directory to {@code maxBytes}. Returns false when
     * the payload is empty, larger than maxBytes, or the directory is not writable.
     */
    public static boolean write(File dir, String key, byte[] data, long maxBytes) {
        if (dir == null || key == null || data == null || data.length == 0) return false;
        if (maxBytes > 0 && data.length > maxBytes) return false;
        int seq = WRITE_SEQ.incrementAndGet();
        File tmp = new File(dir, key + "." + Thread.currentThread().getId() + "." + seq + ".tmp");
        File out = new File(dir, key);
        FileOutputStream fos = null;
        try {
            if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) return false;
            fos = new FileOutputStream(tmp);
            fos.write(data);
            fos.flush();
            try {
                fos.getFD().sync();
            } catch (Exception ignored) {
            }
            fos.close();
            fos = null;
            if (!tmp.renameTo(out)) {
                // rename may fail across an existing target on some file systems
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) {
                    tmp.delete();
                    return false;
                }
            }
            if (maxBytes > 0 && (data.length >= LARGE_WRITE_BYTES || (seq % TRIM_EVERY_N_WRITES) == 0)) {
                synchronized (TRIM_LOCK) {
                    trim(dir, maxBytes);
                }
            }
            return true;
        } catch (Exception e) {
            try {
                if (fos != null) fos.close();
            } catch (Exception ignored) {
            }
            tmp.delete();
            return false;
        }
    }

    /**
     * v5.5.8: total size in bytes of the regular files directly inside the cache directory
     * (0 when the directory is missing or unreadable).
     */
    public static long size(File dir) {
        if (dir == null) return 0L;
        try {
            File[] files = dir.listFiles();
            if (files == null) return 0L;
            long total = 0L;
            for (File f : files) {
                if (f != null && f.isFile()) total += f.length();
            }
            return total;
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * v5.5.8: deletes every regular file directly inside the cache directory (the directory
     * itself is kept). Returns the number of files removed.
     */
    public static int clear(File dir) {
        if (dir == null) return 0;
        int n = 0;
        try {
            File[] files = dir.listFiles();
            if (files == null) return 0;
            for (File f : files) {
                if (f != null && f.isFile() && f.delete()) n++;
            }
        } catch (Exception ignored) {
        }
        return n;
    }

    /** v5.5.8: compact human-readable byte size ("0 B", "812 B", "12.3 KB", "4.5 MB"). */
    public static String formatSize(long bytes) {
        long b = Math.max(0L, bytes);
        if (b < 1024L) return b + " B";
        if (b < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        return String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0));
    }

    /** Deletes oldest files in the directory until its total size is at most maxBytes. */
    public static void trim(File dir, long maxBytes) {
        if (dir == null || maxBytes <= 0) return;
        try {
            File[] files = dir.listFiles();
            if (files == null || files.length == 0) return;
            long total = 0;
            for (File f : files) {
                if (f.isFile()) total += f.length();
            }
            if (total <= maxBytes) return;
            Arrays.sort(files, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    long d = a.lastModified() - b.lastModified();
                    return d < 0 ? -1 : (d > 0 ? 1 : 0);
                }
            });
            for (File f : files) {
                if (total <= maxBytes) break;
                if (!f.isFile()) continue;
                long len = f.length();
                if (f.delete()) total -= len;
            }
        } catch (Exception ignored) {
        }
    }
}
