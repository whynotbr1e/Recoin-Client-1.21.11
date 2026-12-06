import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

public final class CelestialDumper {
    public static void main(String[] args) throws Exception {
        Path base = args.length > 0 ? Paths.get(args[0]) : Paths.get("C:\\rakej12111\\celestial-deobf");
        Path jarPath = base.resolve("celestial-sources\\libs\\celestial-client-remapped.jar");
        Path compiledDir = base.resolve("compiled-src");
        Path outDir = base.resolve("output");
        Path classesOut = outDir.resolve("classes");
        Files.createDirectories(classesOut);

        List<ClassDump> dumps = new ArrayList<>();

        // 1. Scan all celestial/rr*.class in celestial-client-remapped.jar
        try (JarFile jf = new JarFile(jarPath.toFile())) {
            Enumeration<JarEntry> entries = jf.entries();
            while (entries.hasMoreElements()) {
                JarEntry e = entries.nextElement();
                String name = e.getName();
                if (!name.endsWith(".class")) continue;
                if (!name.startsWith("celestial/rr")) continue;
                try (InputStream in = jf.getInputStream(e)) {
                    byte[] data = readAllBytes(in);
                    ClassDump dump = parseClass(data);
                    if (dump != null) dumps.add(dump);
                } catch (Throwable ex) {
                    System.err.println("Skip " + name + ": " + ex.getMessage());
                }
            }
        }

        // 2. Also scan compiled Celestial-Sources classes (celestial/core/*, celestial/modules/*)
        if (Files.isDirectory(compiledDir)) {
            Files.walk(compiledDir)
                    .filter(p -> p.toString().endsWith(".class"))
                    .forEach(p -> {
                        try {
                            byte[] data = Files.readAllBytes(p);
                            ClassDump dump = parseClass(data);
                            if (dump != null) dumps.add(dump);
                        } catch (Throwable ignored) {}
                    });
        }

        dumps.sort(Comparator.comparing(d -> d.className));

        int totalDecrypted = 0;
        int classesWithDes = 0;
        StringBuilder indexSb = new StringBuilder();
        indexSb.append("CLASS\tSUPER\tDES_KEY\tSTRINGS_COUNT\tPREVIEW\n");
        StringBuilder allStringsSb = new StringBuilder();

        for (ClassDump d : dumps) {
            if (d.desKey != null) classesWithDes++;
            totalDecrypted += d.decryptedStrings.size();

            // Write per-class readable dump
            String safeName = d.className.replace('/', '.');
            Path fileOut = classesOut.resolve(safeName + ".txt");
            Files.write(fileOut, d.format().getBytes(StandardCharsets.UTF_8));

            // Append to index
            StringBuilder preview = new StringBuilder();
            List<String> shown = d.decryptedStrings.isEmpty() ? d.plainStrings : d.decryptedStrings;
            int lim = Math.min(6, shown.size());
            for (int i = 0; i < lim; i++) {
                if (i > 0) preview.append(" | ");
                preview.append(escapeOneLine(shown.get(i)));
            }
            indexSb.append(safeName).append('\t')
                    .append(d.superName.replace('/', '.')).append('\t')
                    .append(d.desKey != null ? hex(d.desKey) : "-").append('\t')
                    .append(shown.size()).append('\t')
                    .append(preview).append('\n');

            if (!shown.isEmpty()) {
                allStringsSb.append("=== ").append(safeName)
                        .append(" (extends ").append(d.superName.replace('/', '.')).append(") ===\n");
                for (int i = 0; i < shown.size(); i++) {
                    allStringsSb.append("  [").append(i).append("] ").append(escapeOneLine(shown.get(i))).append('\n');
                }
            }
        }

        Files.write(outDir.resolve("index.tsv"), indexSb.toString().getBytes(StandardCharsets.UTF_8));
        Files.write(outDir.resolve("strings-all.txt"), allStringsSb.toString().getBytes(StandardCharsets.UTF_8));

        System.out.println("==========================================");
        System.out.println("Total classes dumped: " + dumps.size());
        System.out.println("Classes with NTF DES key: " + classesWithDes);
        System.out.println("Total DES-decrypted strings: " + totalDecrypted);
        System.out.println("Output directory: " + outDir.toAbsolutePath());
        System.out.println("==========================================");
    }

    private static ClassDump parseClass(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        int magic = in.readInt();
        if (magic != 0xCAFEBABE) return null;
        in.readUnsignedShort(); // minor
        in.readUnsignedShort(); // major

        int cpCount = in.readUnsignedShort();
        Object[] cp = new Object[cpCount];
        int[] cpTag = new int[cpCount];
        for (int i = 1; i < cpCount; i++) {
            int tag = in.readUnsignedByte();
            cpTag[i] = tag;
            switch (tag) {
                case 1: cp[i] = in.readUTF(); break;
                case 3: cp[i] = in.readInt(); break;
                case 4: cp[i] = in.readFloat(); break;
                case 5: cp[i] = in.readLong(); i++; break;
                case 6: cp[i] = in.readDouble(); i++; break;
                case 7: case 8: case 16: case 19: case 20:
                    cp[i] = in.readUnsignedShort(); break;
                case 9: case 10: case 11: case 12: case 17: case 18:
                    cp[i] = new int[]{in.readUnsignedShort(), in.readUnsignedShort()}; break;
                case 15:
                    cp[i] = new int[]{in.readUnsignedByte(), in.readUnsignedShort()}; break;
                default:
                    throw new IOException("Unknown CP tag: " + tag);
            }
        }

        int access = in.readUnsignedShort();
        int thisIdx = in.readUnsignedShort();
        int superIdx = in.readUnsignedShort();
        ClassDump dump = new ClassDump();
        dump.className = className(cp, thisIdx);
        dump.superName = superIdx == 0 ? "java/lang/Object" : className(cp, superIdx);

        int ifaceCount = in.readUnsignedShort();
        for (int i = 0; i < ifaceCount; i++) {
            dump.interfaces.add(className(cp, in.readUnsignedShort()));
        }

        // Collect all constant pool numbers & strings
        for (int i = 1; i < cpCount; i++) {
            if (cpTag[i] == 4) dump.floatConstants.add((Float) cp[i]);
            else if (cpTag[i] == 6) dump.doubleConstants.add((Double) cp[i]);
            else if (cpTag[i] == 3) dump.intConstants.add((Integer) cp[i]);
        }

        // Fields
        int fieldCount = in.readUnsignedShort();
        for (int i = 0; i < fieldCount; i++) {
            int fAcc = in.readUnsignedShort();
            String fName = utf(cp, in.readUnsignedShort());
            String fDesc = utf(cp, in.readUnsignedShort());
            dump.fields.add(modStr(fAcc) + fDesc + " " + fName);
            skipAttributes(in);
        }

        // Methods
        int methodCount = in.readUnsignedShort();
        List<MethodInfo> methods = new ArrayList<>();
        for (int i = 0; i < methodCount; i++) {
            int mAcc = in.readUnsignedShort();
            String mName = utf(cp, in.readUnsignedShort());
            String mDesc = utf(cp, in.readUnsignedShort());
            byte[] code = readCodeAttribute(in, cp);
            MethodInfo mi = new MethodInfo(mAcc, mName, mDesc, code);
            methods.add(mi);
            dump.methods.add(modStr(mAcc) + mName + mDesc);
        }

        // Find NTF DES decryption method (static (Ljava/lang/String;)Ljava/lang/String; using DES/CBC/PKCS5Padding)
        String desMethodName = null;
        for (MethodInfo mi : methods) {
            if (mi.code != null && mi.desc.equals("(Ljava/lang/String;)Ljava/lang/String;")) {
                byte[] key = extractDesKey(mi.code, cp, cpTag);
                if (key != null) {
                    dump.desKey = key;
                    desMethodName = mi.name;
                    break;
                }
            }
        }

        // Decrypt all strings passed to the DES method
        if (dump.desKey != null && desMethodName != null) {
            for (MethodInfo mi : methods) {
                if (mi.code == null) continue;
                extractDecryptedStrings(mi.code, cp, cpTag, dump.className, desMethodName, dump.desKey, dump.decryptedStrings);
            }
        }

        // Also collect plain non-DES strings from constant pool (for already-deobfuscated Celestial-Sources classes)
        for (int i = 1; i < cpCount; i++) {
            if (cpTag[i] == 8) {
                String s = utf(cp, (Integer) cp[i]);
                if (s != null && !s.isEmpty() && !s.equals("DES") && !s.equals("DES/CBC/PKCS5Padding") && isMostlyPrintable(s)) {
                    dump.plainStrings.add(s);
                }
            }
        }

        return dump;
    }

    private static byte[] extractDesKey(byte[] code, Object[] cp, int[] cpTag) {
        // Check if method references DES/CBC/PKCS5Padding
        boolean hasDes = false;
        for (int pc = 0; pc < code.length; ) {
            int op = code[pc] & 0xFF;
            if (op == 18 && pc + 1 < code.length) { // ldc
                int idx = code[pc + 1] & 0xFF;
                if (idx < cp.length && cpTag[idx] == 8 && "DES/CBC/PKCS5Padding".equals(utf(cp, (Integer) cp[idx]))) {
                    hasDes = true;
                }
            } else if (op == 19 && pc + 2 < code.length) { // ldc_w
                int idx = ((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF);
                if (idx < cp.length && cpTag[idx] == 8 && "DES/CBC/PKCS5Padding".equals(utf(cp, (Integer) cp[idx]))) {
                    hasDes = true;
                }
            }
            int len = instrLen(code, pc);
            if (len <= 0) break;
            pc += len;
        }
        if (!hasDes) return null;

        // Parse: bipush 8, newarray 8 (T_BYTE), then 8x (dup, iconst_i/bipush i, iconst/bipush val, bastore)
        byte[] key = new byte[8];
        int filled = 0;
        int lastIdx = -1;
        int lastVal = 0;
        boolean sawNewByteArray = false;
        for (int pc = 0; pc < code.length; ) {
            int op = code[pc] & 0xFF;
            if (op == 188 && pc + 1 < code.length && (code[pc + 1] & 0xFF) == 8) { // newarray T_BYTE
                sawNewByteArray = true;
            } else if (sawNewByteArray) {
                Integer pushed = pushedInt(code, pc);
                if (pushed != null) {
                    if (lastIdx == -1) lastIdx = pushed;
                    else lastVal = pushed;
                } else if (op == 84) { // bastore
                    if (lastIdx >= 0 && lastIdx < 8) {
                        key[lastIdx] = (byte) lastVal;
                        filled++;
                    }
                    lastIdx = -1;
                    if (filled == 8) return key;
                } else if (op == 89) { // dup
                    lastIdx = -1;
                }
            }
            int len = instrLen(code, pc);
            if (len <= 0) break;
            pc += len;
        }
        return filled == 8 ? key : null;
    }

    private static void extractDecryptedStrings(byte[] code, Object[] cp, int[] cpTag,
                                                String owner, String desMethod, byte[] key, List<String> out) {
        String lastLdcString = null;
        for (int pc = 0; pc < code.length; ) {
            int op = code[pc] & 0xFF;
            if (op == 18 && pc + 1 < code.length) { // ldc
                int idx = code[pc + 1] & 0xFF;
                if (idx < cp.length && cpTag[idx] == 8) lastLdcString = utf(cp, (Integer) cp[idx]);
                else lastLdcString = null;
            } else if (op == 19 && pc + 2 < code.length) { // ldc_w
                int idx = ((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF);
                if (idx < cp.length && cpTag[idx] == 8) lastLdcString = utf(cp, (Integer) cp[idx]);
                else lastLdcString = null;
            } else if (op == 184 && pc + 2 < code.length) { // invokestatic
                int idx = ((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF);
                if (lastLdcString != null && idx < cp.length && cpTag[idx] == 10) {
                    int[] mr = (int[]) cp[idx];
                    String mOwner = className(cp, mr[0]);
                    int[] nat = (int[]) cp[mr[1]];
                    String mName = utf(cp, nat[0]);
                    String mDesc = utf(cp, nat[1]);
                    if (mOwner.equals(owner) && mName.equals(desMethod) && mDesc.equals("(Ljava/lang/String;)Ljava/lang/String;")) {
                        String dec = decryptDes(lastLdcString, key);
                        if (dec != null) out.add(dec);
                    }
                }
                lastLdcString = null;
            }
            int len = instrLen(code, pc);
            if (len <= 0) break;
            pc += len;
        }
    }

    private static String decryptDes(String encrypted, byte[] key) {
        try {
            Cipher c = Cipher.getInstance("DES/CBC/PKCS5Padding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "DES"), new IvParameterSpec(new byte[8]));
            byte[] dec = c.doFinal(encrypted.getBytes(StandardCharsets.ISO_8859_1));
            return new String(dec, StandardCharsets.UTF_8);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Integer pushedInt(byte[] code, int pc) {
        int op = code[pc] & 0xFF;
        if (op >= 2 && op <= 8) return op - 3; // iconst_m1..iconst_5
        if (op == 16 && pc + 1 < code.length) return (int) code[pc + 1]; // bipush
        if (op == 17 && pc + 2 < code.length) return (int) (short) (((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF)); // sipush
        return null;
    }

    private static int instrLen(byte[] code, int pc) {
        int op = code[pc] & 0xFF;
        if (op == 170) { // tableswitch
            int pad = (4 - ((pc + 1) & 3)) & 3;
            int base = pc + 1 + pad;
            if (base + 12 > code.length) return -1;
            int low = readIntBE(code, base + 4);
            int high = readIntBE(code, base + 8);
            return (base + 12 + (high - low + 1) * 4) - pc;
        }
        if (op == 171) { // lookupswitch
            int pad = (4 - ((pc + 1) & 3)) & 3;
            int base = pc + 1 + pad;
            if (base + 8 > code.length) return -1;
            int npairs = readIntBE(code, base + 4);
            return (base + 8 + npairs * 8) - pc;
        }
        if (op == 196) { // wide
            if (pc + 1 >= code.length) return -1;
            int next = code[pc + 1] & 0xFF;
            return next == 132 ? 6 : 4;
        }
        switch (op) {
            case 16: case 18: case 21: case 22: case 23: case 24: case 25:
            case 54: case 55: case 56: case 57: case 58: case 169: case 188:
                return 2;
            case 17: case 19: case 20: case 132: case 153: case 154: case 155:
            case 156: case 157: case 158: case 159: case 160: case 161: case 162:
            case 163: case 164: case 165: case 166: case 167: case 168: case 178:
            case 179: case 180: case 181: case 182: case 183: case 184: case 187:
            case 189: case 192: case 193: case 198: case 199:
                return 3;
            case 197:
                return 4;
            case 185: case 186: case 200: case 201:
                return 5;
            default:
                return 1;
        }
    }

    private static int readIntBE(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16) | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static byte[] readCodeAttribute(DataInputStream in, Object[] cp) throws IOException {
        int attrCount = in.readUnsignedShort();
        byte[] code = null;
        for (int i = 0; i < attrCount; i++) {
            String name = utf(cp, in.readUnsignedShort());
            int len = in.readInt();
            if ("Code".equals(name)) {
                in.readUnsignedShort(); // max_stack
                in.readUnsignedShort(); // max_locals
                int codeLen = in.readInt();
                code = new byte[codeLen];
                in.readFully(code);
                int remaining = len - 8 - codeLen;
                if (remaining > 0) skipFully(in, remaining);
            } else {
                skipFully(in, len);
            }
        }
        return code;
    }

    private static void skipAttributes(DataInputStream in) throws IOException {
        int attrCount = in.readUnsignedShort();
        for (int i = 0; i < attrCount; i++) {
            in.readUnsignedShort();
            int len = in.readInt();
            skipFully(in, len);
        }
    }

    private static void skipFully(DataInputStream in, int len) throws IOException {
        int rem = len;
        while (rem > 0) {
            int s = in.skipBytes(rem);
            if (s <= 0) {
                if (in.read() < 0) break;
                rem--;
            } else rem -= s;
        }
    }

    private static String className(Object[] cp, int idx) {
        if (idx <= 0 || idx >= cp.length || !(cp[idx] instanceof Integer)) return "?";
        return utf(cp, (Integer) cp[idx]);
    }

    private static String utf(Object[] cp, int idx) {
        if (idx <= 0 || idx >= cp.length || !(cp[idx] instanceof String)) return "";
        return (String) cp[idx];
    }

    private static String modStr(int acc) {
        StringBuilder sb = new StringBuilder();
        if ((acc & 0x0001) != 0) sb.append("public ");
        if ((acc & 0x0002) != 0) sb.append("private ");
        if ((acc & 0x0004) != 0) sb.append("protected ");
        if ((acc & 0x0008) != 0) sb.append("static ");
        if ((acc & 0x0010) != 0) sb.append("final ");
        return sb.toString();
    }

    private static boolean isMostlyPrintable(String s) {
        int ok = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 32 || c == '\n' || c == '\r' || c == '\t') ok++;
        }
        return ok * 10 >= s.length() * 8;
    }

    private static String escapeOneLine(String s) {
        return s.replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02X", x));
        return sb.toString();
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static final class MethodInfo {
        final int acc;
        final String name, desc;
        final byte[] code;

        MethodInfo(int acc, String name, String desc, byte[] code) {
            this.acc = acc;
            this.name = name;
            this.desc = desc;
            this.code = code;
        }
    }

    private static final class ClassDump {
        String className;
        String superName;
        byte[] desKey;
        final List<String> interfaces = new ArrayList<>();
        final List<String> fields = new ArrayList<>();
        final List<String> methods = new ArrayList<>();
        final List<String> decryptedStrings = new ArrayList<>();
        final List<String> plainStrings = new ArrayList<>();
        final List<Float> floatConstants = new ArrayList<>();
        final List<Double> doubleConstants = new ArrayList<>();
        final List<Integer> intConstants = new ArrayList<>();

        String format() {
            StringBuilder sb = new StringBuilder();
            sb.append("CLASS: ").append(className.replace('/', '.')).append('\n');
            sb.append("SUPER: ").append(superName.replace('/', '.')).append('\n');
            if (!interfaces.isEmpty()) {
                sb.append("INTERFACES: ").append(interfaces).append('\n');
            }
            if (desKey != null) {
                sb.append("NTF_DES_KEY: ").append(hex(desKey)).append('\n');
            }
            if (!decryptedStrings.isEmpty()) {
                sb.append("\n--- DECRYPTED STRINGS (").append(decryptedStrings.size()).append(") ---\n");
                for (int i = 0; i < decryptedStrings.size(); i++) {
                    sb.append("  [").append(i).append("] \"").append(escapeOneLine(decryptedStrings.get(i))).append("\"\n");
                }
            } else if (!plainStrings.isEmpty()) {
                sb.append("\n--- STRINGS (").append(plainStrings.size()).append(") ---\n");
                for (int i = 0; i < plainStrings.size(); i++) {
                    sb.append("  [").append(i).append("] \"").append(escapeOneLine(plainStrings.get(i))).append("\"\n");
                }
            }
            if (!floatConstants.isEmpty()) sb.append("\n--- FLOATS ---\n  ").append(floatConstants).append('\n');
            if (!doubleConstants.isEmpty()) sb.append("\n--- DOUBLES ---\n  ").append(doubleConstants).append('\n');
            if (!intConstants.isEmpty()) {
                sb.append("\n--- INTS (HEX) ---\n  [");
                for (int i = 0; i < intConstants.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(intConstants.get(i)).append(" (0x").append(String.format("%08X", intConstants.get(i))).append(")");
                }
                sb.append("]\n");
            }
            sb.append("\n--- FIELDS (").append(fields.size()).append(") ---\n");
            for (String f : fields) sb.append("  ").append(f).append('\n');
            sb.append("\n--- METHODS (").append(methods.size()).append(") ---\n");
            for (String m : methods) sb.append("  ").append(m).append('\n');
            return sb.toString();
        }
    }
}
