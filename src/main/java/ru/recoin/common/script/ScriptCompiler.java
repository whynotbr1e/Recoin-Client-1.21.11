package ru.recoin.common.script;

import hex.script.api.Script;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import org.eclipse.jdt.internal.compiler.tool.EclipseCompiler;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ScriptCompiler {
    static {
        System.setProperty("jdt.compiler.useSingleThread", "true");
    }

    private final File root;
    private final List<String> errors = new ArrayList<>();
    private final Set<Source> failed = new HashSet<>();
    private final Map<String, byte[]> classes = new LinkedHashMap<>();
    private final Map<String, String> owners = new LinkedHashMap<>();
    private String hash;

    public ScriptCompiler(File root) {
        this.root = root;
    }

    public List<String> errors() {
        return errors;
    }

    public Map<String, byte[]> classes() {
        return classes;
    }

    public byte[] bytes(String name) {
        return classes.get(name);
    }

    public boolean compile(List<ScriptJar> jars) {
        errors.clear();
        failed.clear();
        List<Source> sources = new ArrayList<>();
        for (ScriptJar jar : jars) {
            for (Map.Entry<String, String> entry : jar.sources().entrySet()) {
                sources.add(new Source(jar, entry.getKey(), entry.getValue()));
            }
        }
        if (sources.isEmpty()) {
            reset();
            return true;
        }
        String digest = digest(sources);
        if (digest != null && digest.equals(hash) && !classes.isEmpty()) {
            assign(jars);
            return true;
        }
        File api = apiJar();
        if (api == null) {
            errors.add("не найден script-api.jar — компиляция невозможна");
            return false;
        }
        hash = null;
        if (run(api, sources)) {
            hash = digest;
            assign(jars);
            return true;
        }
        List<Source> healthy = new ArrayList<>();
        for (Source source : sources) {
            if (!failed.contains(source)) healthy.add(source);
        }
        if (!healthy.isEmpty() && healthy.size() != sources.size()) {
            errors.add("не собрано файлов: " + (sources.size() - healthy.size()) + ", остальные загружены");
            if (run(api, healthy)) assign(jars);
            else reset();
            return false;
        }
        reset();
        return false;
    }

    private void reset() {
        classes.clear();
        owners.clear();
        hash = null;
    }

    private void assign(List<ScriptJar> jars) {
        for (Map.Entry<String, String> entry : owners.entrySet()) {
            for (ScriptJar jar : jars) {
                if (jar.id().equals(entry.getValue())) jar.classes().add(entry.getKey());
            }
        }
    }

    private File apiJar() {
        try {
            File exported = ScriptPaths.apiJar();
            if (exported.isFile()) return exported;
        } catch (Throwable ignored) {
        }
        try {
            Path path = Path.of(Script.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.exists(path)) return path.toFile();
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String digest(List<Source> sources) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(String.valueOf(Script.API_VERSION).getBytes(StandardCharsets.UTF_8));
            List<Source> sorted = new ArrayList<>(sources);
            sorted.sort((a, b) -> a.path.compareTo(b.path));
            for (Source source : sorted) {
                digest.update(source.path.getBytes(StandardCharsets.UTF_8));
                digest.update(source.content.getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception e) {
            return null;
        }
    }

    private boolean run(File api, List<Source> sources) {
        classes.clear();
        owners.clear();
        EclipseCompiler compiler = new EclipseCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StringWriter output = new StringWriter();
        Map<JavaFileObject, String> sourceOwners = new IdentityHashMap<>();
        for (Source source : sources) sourceOwners.put(source, source.jar.id());
        try (StandardJavaFileManager standard = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
             Manager manager = new Manager(standard, sourceOwners, sources)) {
            standard.setLocation(StandardLocation.SOURCE_PATH, List.of(root));
            List<String> options = List.of("-source", "21", "-target", "21", "-encoding", "UTF-8", "-nowarn", "-proc:none",
                    "-classpath", classpath(api));
            boolean success = Boolean.TRUE.equals(compiler.getTask(new PrintWriter(output), manager, diagnostics, options, null, sources).call());
            report(diagnostics);
            if (!success && errors.isEmpty() && !output.toString().isBlank()) errors.add(output.toString().trim());
            return success;
        } catch (Throwable e) {
            errors.add("компилятор упал: " + e);
            return false;
        }
    }

    private void report(DiagnosticCollector<JavaFileObject> diagnostics) {
        for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
            if (diagnostic.getKind() != Diagnostic.Kind.ERROR) continue;
            if (diagnostic.getSource() instanceof Source source) {
                failed.add(source);
                errors.add(source.path + ":" + diagnostic.getLineNumber() + " — " + diagnostic.getMessage(Locale.ROOT));
            } else {
                errors.add(diagnostic.getMessage(Locale.ROOT));
            }
        }
    }

    private String classpath(File api) {
        Set<String> entries = new LinkedHashSet<>();
        entries.add(api.getAbsolutePath());
        try {
            for (Path path : FabricLauncherBase.getLauncher().getClassPath()) {
                if (Files.exists(path)) entries.add(path.toAbsolutePath().toString());
            }
        } catch (Throwable ignored) {
        }
        String property = System.getProperty("java.class.path");
        if (property != null) {
            for (String entry : property.split(Pattern.quote(File.pathSeparator))) {
                if (!entry.isBlank() && new File(entry).exists()) entries.add(new File(entry).getAbsolutePath());
            }
        }
        return String.join(File.pathSeparator, entries);
    }

    private final class Manager extends ForwardingJavaFileManager<StandardJavaFileManager> {
        private final Map<JavaFileObject, String> sourceOwners;
        private final List<Source> sources;

        Manager(StandardJavaFileManager manager, Map<JavaFileObject, String> sourceOwners, List<Source> sources) {
            super(manager);
            this.sourceOwners = sourceOwners;
            this.sources = sources;
        }

        @Override
        public boolean contains(JavaFileManager.Location location, FileObject file) throws IOException {
            if (file instanceof Source) return location == StandardLocation.SOURCE_PATH;
            try {
                return super.contains(location, file);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        @Override
        public JavaFileObject getJavaFileForOutput(JavaFileManager.Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
            String name = className.replace('/', '.');
            String owner = sibling == null ? null : sourceOwners.get(sibling);
            if (owner == null) owner = guess(name);
            if (owner != null) owners.put(name, owner);
            return new Output(name);
        }

        private String guess(String name) {
            String path = name.replace('.', '/');
            int inner = path.indexOf('$');
            if (inner > 0) path = path.substring(0, inner);
            String file = path + ".java";
            for (Source source : sources) {
                if (source.file.equals(file)) return source.jar.id();
            }
            return null;
        }
    }

    private final class Output extends SimpleJavaFileObject {
        private final String name;

        Output(String name) {
            super(URI.create("script:///" + name.replace('.', '/') + Kind.CLASS.extension), Kind.CLASS);
            this.name = name;
        }

        @Override
        public OutputStream openOutputStream() {
            return new ByteArrayOutputStream() {
                @Override
                public void close() {
                    classes.put(name, toByteArray());
                }

                @Override
                public void flush() {
                    classes.put(name, toByteArray());
                }
            };
        }
    }

    private static final class Source extends SimpleJavaFileObject {
        private final ScriptJar jar;
        private final String file;
        private final String content;
        private final String path;

        Source(ScriptJar jar, String file, String content) {
            super(URI.create("script:///" + jar.id() + "/" + file), Kind.SOURCE);
            this.jar = jar;
            this.file = file;
            this.content = content;
            this.path = jar.id() + "/" + ScriptJar.CODE + file;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return content;
        }
    }
}
