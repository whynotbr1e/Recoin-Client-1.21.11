import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;

import javax.lang.model.element.Modifier;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PerformanceClassInventory {
    private static final Set<String> RESOURCE_CALLS = Set.of(
            "createTexture", "createTextureView", "createBuffer", "createRenderPass", "registerTexture",
            "memAlloc", "memCalloc", "allocateDirect", "glGenBuffers", "glGenTextures", "glGenFramebuffers",
            "newFixedThreadPool", "newCachedThreadPool", "newSingleThreadExecutor", "newScheduledThreadPool");
    private static final Set<String> RESOURCE_TYPES = Set.of(
            "NativeImage", "NativeImageBackedTexture", "SimpleFramebuffer", "BufferAllocator",
            "Thread", "Timer", "Tessellator");
    private static final Set<String> RELEASE_CALLS = Set.of(
            "close", "delete", "destroyTexture", "memFree", "shutdown", "shutdownNow",
            "glDeleteBuffers", "glDeleteTextures", "glDeleteFramebuffers");

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]);
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        List<Path> files;
        try (var paths = Files.walk(root)) {
            files = paths.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        Files.createDirectories(output.toAbsolutePath().getParent());
        long count = 0;
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
             var writer = new PrintWriter(Files.newBufferedWriter(output, StandardCharsets.UTF_8))) {
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("--release", "21", "-proc:none"), null, manager.getJavaFileObjectsFromPaths(files));
            var positions = Trees.instance(task).getSourcePositions();
            writer.println("source\tline\tclass\tkind\tstaticFields\thotAllocations\tresourceAcquisitions\tresourceReleases\tresourceLines");
            for (CompilationUnitTree unit : task.parse()) {
                String source = root.relativize(Path.of(unit.getSourceFile().toUri())).toString().replace('\\', '/');
                class Inventory extends TreePathScanner<Void, ClassScan> {
                    int found;

                    int line(com.sun.source.tree.Tree tree) {
                        long start = positions.getStartPosition(unit, tree);
                        return start < 0 ? 0 : (int) unit.getLineMap().getLineNumber(start);
                    }

                    @Override
                    public Void visitClass(ClassTree node, ClassScan parent) {
                        String name = node.getSimpleName().toString();
                        if (name.isEmpty()) name = "<anonymous>";
                        var current = new ClassScan(parent == null ? name : parent.name + "$" + name);
                        super.visitClass(node, current);
                        writer.printf("%s\t%d\t%s\t%s\t%d\t%d\t%d\t%d\t%s%n", source, line(node),
                                current.name, node.getKind(), current.staticFields, current.hotAllocations,
                                current.acquisitions, current.releases, current.resourceLines);
                        found++;
                        return null;
                    }

                    @Override
                    public Void visitMethod(MethodTree node, ClassScan current) {
                        if (current == null) return super.visitMethod(node, null);
                        boolean previous = current.hot;
                        String name = node.getName().toString().toLowerCase(Locale.ROOT);
                        current.hot = name.contains("render") || name.contains("draw") || name.contains("tick");
                        super.visitMethod(node, current);
                        current.hot = previous;
                        return null;
                    }

                    @Override
                    public Void visitVariable(VariableTree node, ClassScan current) {
                        if (current != null && getCurrentPath().getParentPath().getLeaf() instanceof ClassTree
                                && node.getModifiers().getFlags().contains(Modifier.STATIC)) current.staticFields++;
                        return super.visitVariable(node, current);
                    }

                    @Override
                    public Void visitNewClass(NewClassTree node, ClassScan current) {
                        if (current != null) {
                            if (current.hot) current.hotAllocations++;
                            String type = node.getIdentifier().toString();
                            if (RESOURCE_TYPES.contains(type.substring(type.lastIndexOf('.') + 1))) current.acquire(line(node));
                        }
                        return super.visitNewClass(node, current);
                    }

                    @Override
                    public Void visitNewArray(NewArrayTree node, ClassScan current) {
                        if (current != null && current.hot) current.hotAllocations++;
                        return super.visitNewArray(node, current);
                    }

                    @Override
                    public Void visitMethodInvocation(MethodInvocationTree node, ClassScan current) {
                        if (current != null) {
                            String call = node.getMethodSelect() instanceof MemberSelectTree member
                                    ? member.getIdentifier().toString() : node.getMethodSelect().toString();
                            if (RESOURCE_CALLS.contains(call)) current.acquire(line(node));
                            if (RELEASE_CALLS.contains(call)) current.releases++;
                        }
                        return super.visitMethodInvocation(node, current);
                    }
                }
                Inventory inventory = new Inventory();
                inventory.scan(unit, null);
                count += inventory.found;
            }
            if (writer.checkError()) throw new IOException("Could not write " + output);
        }
        long errors = diagnostics.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR).count();
        System.out.printf("Parsed %d Java files and %d class declarations; syntax errors: %d%n", files.size(), count, errors);
        if (errors != 0) {
            diagnostics.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                    .limit(10).forEach(System.err::println);
            System.exit(1);
        }
    }

    private static final class ClassScan {
        final String name;
        final StringBuilder resourceLines = new StringBuilder();
        int staticFields;
        int hotAllocations;
        int acquisitions;
        int releases;
        boolean hot;

        ClassScan(String name) {
            this.name = name;
        }

        void acquire(int line) {
            if (acquisitions++ > 0) resourceLines.append(',');
            resourceLines.append(line);
        }
    }
}
