package ru.recoin.implement.features.modules.misc.funpay;

import com.sun.jna.platform.win32.Crypt32Util;
import com.sun.jna.platform.win32.WinCrypt;
import ru.recoin.api.file.SafeFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

/** Client-thread only. The settings serializer and the legacy text file are never used. */
public final class FunPayKeyStore {
    public enum Storage { NONE, WINDOWS, SESSION }

    public static final int MAX_LENGTH = 256;
    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{16," + MAX_LENGTH + "}");
    private final Path protectedFile;
    private transient byte[] temporary;

    public FunPayKeyStore(Path folder) {
        protectedFile = folder.resolve("golden_key.dpapi");
    }

    public static boolean valid(CharSequence text) {
        return text != null && FORMAT.matcher(text).matches();
    }

    public Storage storage() {
        if (temporary != null) return Storage.SESSION;
        return Files.isRegularFile(protectedFile) ? Storage.WINDOWS : Storage.NONE;
    }

    public Storage save(CharSequence value) throws IOException {
        if (!valid(value)) throw new IllegalArgumentException();
        byte[] bytes = new byte[value.length()];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) value.charAt(i);
        try {
            if (protect(bytes)) {
                forgetTemporary();
                return Storage.WINDOWS;
            }
            // Never shadow a saved credential with a temporary replacement.
            if (!Files.notExists(protectedFile)) throw new IOException();
            forgetTemporary();
            temporary = bytes;
            return Storage.SESSION;
        } finally {
            if (temporary != bytes) Arrays.fill(bytes, (byte) 0);
        }
    }

    private boolean protect(byte[] bytes) {
        if (!System.getProperty("os.name", "").startsWith("Windows")) return false;
        try {
            // Current Windows user only. Never use CRYPTPROTECT_LOCAL_MACHINE.
            byte[] encrypted = Crypt32Util.cryptProtectData(bytes, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN);
            SafeFile.writeString(protectedFile, Base64.getEncoder().encodeToString(encrypted));
            return true;
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    /** Called only when the user starts delivery, never to prefill the editor. */
    public String load() throws IOException {
        if (temporary != null) return new String(temporary, StandardCharsets.US_ASCII);
        if (Files.notExists(protectedFile)) return null;
        byte[] bytes = null;
        try {
            if (Files.size(protectedFile) > 8192) throw new IOException();
            byte[] encrypted = Base64.getDecoder().decode(Files.readString(protectedFile));
            bytes = Crypt32Util.cryptUnprotectData(encrypted, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN);
            String key = new String(bytes, StandardCharsets.US_ASCII);
            if (!valid(key)) throw new IOException();
            return key;
        } catch (RuntimeException | LinkageError unavailable) {
            throw new IOException();
        } finally {
            if (bytes != null) Arrays.fill(bytes, (byte) 0);
        }
    }

    public void clear() throws IOException {
        Files.deleteIfExists(protectedFile);
        forgetTemporary();
    }

    private void forgetTemporary() {
        if (temporary != null) Arrays.fill(temporary, (byte) 0);
        temporary = null;
    }
}
