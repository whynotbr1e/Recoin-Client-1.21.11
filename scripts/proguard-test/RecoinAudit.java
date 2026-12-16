package recoin.proguardtest;

import com.google.gson.*;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.apache.logging.log4j.*;
import org.apache.logging.log4j.core.*;
import org.apache.logging.log4j.core.appender.AbstractAppender;

public final class RecoinAudit {
    private static final String MODULE = "ru.recoin.api.feature.module.Module";
    private static final String SETTING = "ru.recoin.api.feature.module.setting.Setting";
    private static final String SETTINGS = SETTING + "Repository";
    private static final String IMPLEMENT = "ru.recoin.api.feature.module.setting.implement.";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path REPORT = Path.of("audit-report.json");
    private static JsonObject spec, mapping, report;
    private static JsonArray results;
    private static final Set<String> completed = new HashSet<>();
    private static final List<Object> modules = new ArrayList<>();
    private static final List<Probe> queue = new ArrayList<>();
    private static final Map<String,String> reverse = new HashMap<>();
    private static final List<String> errors = Collections.synchronizedList(new ArrayList<>());
    private static int phase, age, index, started;
    private static long firstFrame;
    private static Probe active;
    private static Class<?> expectedScreen;
    private static long screenFrames;
    private static Throwable failure;
    private static boolean creating;
    private static final Set<String> isolated = Set.of("AnyDesk", "TelegramAPI");
    private static final boolean UI_ONLY = Boolean.getBoolean("recoin.audit.ui");
    private static final boolean FOCUSED = Boolean.getBoolean("recoin.audit.focused");
    private static final boolean AUTO_TOTEM = Boolean.getBoolean("recoin.audit.autototem");
    private static final boolean AIR_STUCK = Boolean.getBoolean("recoin.audit.airstuck");
    private static final boolean AUTO_EC = Boolean.getBoolean("recoin.audit.autoec");
    private static final boolean PERFORMANCE = Boolean.getBoolean("recoin.audit.performance");
    private static final boolean VISUAL_BINDS = Boolean.getBoolean("recoin.audit.visualBinds");
    private static volatile boolean airCapture;
    private static final Queue<class_2596<?>> airPackets = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static class_745 macePlayer;
    private static final List<Runnable> guardRestores=new ArrayList<>();
    @FunctionalInterface interface Action { void run() throws Exception; }
    record Probe(String id, String kind, String label, int ticks, Action begin, Action end) {}

    public static void install() {
        try {
            spec = JsonParser.parseString(Files.readString(Path.of("audit-spec.json"))).getAsJsonObject();
            mapping = spec.getAsJsonObject("classes");
            mapping.entrySet().forEach(entry -> reverse.put(entry.getValue().getAsJsonObject().get("name").getAsString(),entry.getKey()));
            report = Files.exists(REPORT) ? JsonParser.parseString(Files.readString(REPORT)).getAsJsonObject() : new JsonObject();
            if (!report.has("sha256") || !report.get("sha256").equals(spec.get("sha256"))) report = new JsonObject();
            results = report.has("results") ? report.getAsJsonArray("results") : new JsonArray();
            if (report.has("running") && report.get("running").isJsonObject()) {
                JsonObject interrupted = report.getAsJsonObject("running").deepCopy();
                interrupted.addProperty("status","interrupted");
                interrupted.addProperty("error","Previous JVM exited or was stopped during this probe; inspect logs/crash-reports/hs_err.");
                results.add(interrupted);
            }
            for (var row : results) completed.add(row.getAsJsonObject().get("id").getAsString());
            report.add("results",results);
            report.add("sha256",spec.get("sha256"));
            report.add("artifact",spec.get("artifact"));
            report.addProperty("java",System.getProperty("java.runtime.version"));
            report.addProperty("externalProtector",false);
            report.addProperty("runId",System.getProperty("recoin.smoke.runId"));
            report.addProperty("status","running");
            report.remove("running");
            AbstractAppender appender = new AbstractAppender("RecoinAudit", null, null, true, null) {
                @Override public void append(LogEvent event) {
                    if (event.getLevel().isMoreSpecificThan(Level.ERROR) && event.getThreadName().contains("Render thread")) {
                        String text = event.getMessage().getFormattedMessage();
                        if (event.getThrown() != null) text += " | " + event.getThrown();
                        if (errors.size() < 40) errors.add(text);
                    }
                }
            };
            appender.start();
            ((LoggerContext) LogManager.getContext(false)).getRootLogger().addAppender(appender);
            save();
            ClientTickEvents.END_CLIENT_TICK.register(RecoinAudit::tick);
        } catch (Exception error) { throw new IllegalStateException("Cannot initialize audit",error); }
    }

    private static Class<?> type(String original) throws ClassNotFoundException {
        if (!mapping.has(original)) return Class.forName(original);
        return Class.forName(mapping.getAsJsonObject(original).get("name").getAsString());
    }
    private static String original(Object object) { String name = object.getClass().getName(); return reverse.getOrDefault(name, name.startsWith("ru.recoin.") ? name : null); }
    private static Object field(Object object,String owner,String name) throws Exception {
        JsonElement actual = mapping.has(owner) ? mapping.getAsJsonObject(owner).getAsJsonObject("fields").get(name) : null;
        Field field=type(owner).getDeclaredField(actual == null ? name : actual.getAsString());
        field.setAccessible(true); return field.get(object);
    }
    private static void field(Object object,String owner,String name,Object value) throws Exception {
        JsonElement actual = mapping.has(owner) ? mapping.getAsJsonObject(owner).getAsJsonObject("fields").get(name) : null;
        Field field=type(owner).getDeclaredField(actual == null ? name : actual.getAsString());
        field.setAccessible(true); field.set(object,value);
    }
    public static void renderedFrame() {
        if(expectedScreen!=null && expectedScreen.isInstance(class_310.method_1551().field_1755)) screenFrames++;
    }
    private static Object menu() throws Exception {
        String owner="ru.recoin.implement.screens.menu.MenuScreen";
        Object menu=type(owner).getDeclaredConstructor().newInstance();
        field(null,owner,"INSTANCE",menu);
        return menu;
    }
    private static Object call(Object object, String owner, String name, Object... args) throws Exception {
        JsonElement names = mapping.has(owner) ? mapping.getAsJsonObject(owner).getAsJsonObject("methods").get(name) : null;
        Set<String> candidates = new HashSet<>();
        if (names == null && type(owner).getName().equals(owner)) candidates.add(name);
        if (names != null) {
            if (names.isJsonArray()) for (var entry : names.getAsJsonArray()) candidates.add(entry.getAsString());
            else candidates.add(names.getAsString());
        }
        for (Method method : type(owner).getDeclaredMethods()) {
            if (!candidates.contains(method.getName()) || method.getParameterCount() != args.length) continue;
            Class<?>[] parameters = method.getParameterTypes();
            boolean match = true;
            for (int i=0;i<args.length;i++) {
                if (args[i] == null) continue;
                Class<?> parameter = parameters[i];
                if (parameter.isPrimitive()) parameter = parameter == boolean.class ? Boolean.class : parameter == int.class ? Integer.class : parameter == float.class ? Float.class : parameter == double.class ? Double.class : parameter == long.class ? Long.class : parameter;
                if (!parameter.isInstance(args[i])) match = false;
            }
            if (!match) continue;
            method.setAccessible(true);
            return method.invoke(object,args);
        }
        throw new NoSuchMethodException(owner + "." + name + "/" + args.length);
    }
    private static void save() throws Exception {
        report.addProperty("updatedAt",java.time.Instant.now().toString());
        Path temp = Path.of("audit-report.tmp");
        Files.writeString(temp,GSON.toJson(report));
        for(int attempt=0;;attempt++) {
            try { Files.move(temp,REPORT,StandardCopyOption.REPLACE_EXISTING); break; }
            catch(java.nio.file.FileSystemException busy) {
                if(attempt>=30) throw busy;
                Thread.sleep(25);
            }
        }
    }
    private static void add(String id,String kind,String label,int ticks,Action start,Action end) {
        if (!completed.contains(id)) queue.add(new Probe(id,kind,label,ticks,start,end));
    }
    private static void record(String id,String kind,String label,String status,String error) throws Exception {
        if (completed.contains(id)) return;
        JsonObject row = new JsonObject();
        row.addProperty("id",id); row.addProperty("kind",kind); row.addProperty("label",label); row.addProperty("status",status);
        if (error != null) row.addProperty("error",error);
        results.add(row); completed.add(id);
    }
    private static void discover() throws Exception {
        Object main = call(null,"ru.recoin.core.Main","getInstance");
        Object repository = call(main,"ru.recoin.core.Main","getModuleRepository");
        modules.addAll((List<?>)call(repository,"ru.recoin.api.feature.module.ModuleRepository","modules"));
        report.addProperty("registeredModules",modules.size());
        JsonArray inventory = new JsonArray();
        int count=0;
        for (Object module : modules) {
            String name=(String)call(module,MODULE,"getName");
            JsonObject row=new JsonObject(); row.addProperty("name",name); row.addProperty("class",original(module));
            row.addProperty("category",call(module,MODULE,"getCategory").toString());
            List<?> settings=(List<?>)call(module,SETTINGS,"settings");
            row.addProperty("settings",settings.size()); count+=settings.size(); inventory.add(row);
            call(module,MODULE,"setState",false);
            for (Object setting:settings) {
                String label=name+" / "+call(setting,SETTING,"getName");
                try {
                    call(setting,SETTING,"isVisible");
                    validateSetting(setting);
                    record("setting:"+label,"setting-schema",label,"passed",null);
                } catch(Throwable error) { record("setting:"+label,"setting-schema",label,"failed",trace(error)); }
            }
        }
        report.add("modules",inventory); report.addProperty("registeredSettings",count);
        if (VISUAL_BINDS) { save(); return; }
        for (var entry:mapping.entrySet()) {
            String name=entry.getKey();
            if (!name.startsWith("ru.recoin.") || name.startsWith("ru.recoin.mixins.")) continue;
            try {
                Class<?> clazz=Class.forName(entry.getValue().getAsJsonObject().get("name").getAsString(),false,RecoinAudit.class.getClassLoader());
                clazz.getDeclaredMethods(); clazz.getDeclaredFields(); clazz.getDeclaredConstructors();
                record("link:"+name,"class-linkage",name,"passed",null);
            } catch(Throwable error) {
                String text=trace(error);
                boolean optional=name.contains(".linux.") || text.contains("IllegalClassLoadError") && text.contains("mixin")
                        || text.contains("NoClassDefFoundError: com/terraformersmc/modmenu/")
                        || text.contains("NoClassDefFoundError: net/caffeinemc/mods/sodium/")
                        || text.contains("NoClassDefFoundError: net/dimaskama/mcef/")
                        || text.contains("NoClassDefFoundError: org/cef/");
                record("link:"+name,"class-linkage",name,optional?"skipped":"failed",text);
            }
        }
        screens(false);
        if(UI_ONLY || FOCUSED) uiProbes();
        save();
    }
    private static void validateSetting(Object setting) throws Exception {
        String owner=original(setting);
        if (owner == null) return;
        if (type(IMPLEMENT+"SelectSetting").isInstance(setting)) {
            List<?> list=(List<?>)call(setting,IMPLEMENT+"SelectSetting","getList");
            Object selected=call(setting,IMPLEMENT+"SelectSetting","getSelected");
            if (list == null || list.isEmpty()) throw new IllegalStateException("Empty select choices");
            if (selected != null && !list.contains(selected)) throw new IllegalStateException("Selected value not among choices: "+selected);
        } else if (type(IMPLEMENT+"ValueSetting").isInstance(setting)) {
            float min=(float)call(setting,IMPLEMENT+"ValueSetting","getMin"), max=(float)call(setting,IMPLEMENT+"ValueSetting","getMax");
            float value=(float)call(setting,IMPLEMENT+"ValueSetting","getValue");
            if (!Float.isFinite(value) || min>max || max>min && (value<min || value>max)) throw new IllegalStateException("Invalid numeric range/value");
        }
    }
    private static Object constructScreen(Class<?> clazz,class_310 client) throws Exception {
        for (Constructor<?> ctor:clazz.getDeclaredConstructors()) {
            if (ctor.isSynthetic()) continue;
            Object[] args=new Object[ctor.getParameterCount()]; boolean supported=true;
            for (int i=0;i<args.length;i++) {
                Class<?> parameter=ctor.getParameterTypes()[i];
                if (parameter==class_437.class) args[i]=new class_442();
                else if (client.field_1724 != null && parameter.isInstance(client.field_1724)) args[i]=client.field_1724;
                else {
                    args[i]=modules.stream().filter(parameter::isInstance).findFirst().orElse(null);
                    if(args[i]==null) supported=false;
                }
            }
            if(supported) {
                ctor.setAccessible(true); Object screen=ctor.newInstance(args);
                if(clazz==type("ru.recoin.implement.screens.menu.MenuScreen")) field(null,original(screen),"INSTANCE",screen);
                return screen;
            }
        }
        throw new IllegalArgumentException("No supported constructor/context");
    }
    private static void screens(boolean world) throws Exception {
        class_310 client=class_310.method_1551();
        for(var entry:mapping.entrySet()) {
            String name=entry.getKey();
            if(!name.startsWith("ru.recoin.implement.screens.") || name.contains("$") || !name.endsWith("Screen")) continue;
            Class<?> clazz=type(name);
            if(!class_437.class.isAssignableFrom(clazz) || Modifier.isAbstract(clazz.getModifiers())) continue;
            boolean needsWorld=name.contains("inventory") || name.contains("autobuy") || name.contains("cosmetics") || name.contains("rotation");
            if(needsWorld!=world) continue;
            if(name.endsWith("ReconnectScreen")) { record("screen:"+name,"screen",name,"skipped","Requires real server; auto-connect disabled in local audit"); continue; }
            add("screen:"+name,"screen",name,22,()->{ expectedScreen=clazz; screenFrames=0; client.method_1507((class_437)constructScreen(clazz,client)); },()->{ if(screenFrames<5) throw new IllegalStateException("Screen was not rendered"); expectedScreen=null; client.method_1507(world?null:new class_442()); });
        }
        if(!world) {
            for(Object category:type("ru.recoin.api.feature.module.ModuleCategory").getEnumConstants()) {
                add("category:"+category,"menu-category",category.toString(),16,()->{
                    Object menu=menu();
                    call(menu,"ru.recoin.implement.screens.menu.MenuScreen","setCategory",category);
                    expectedScreen=menu.getClass(); screenFrames=0;
                    client.method_1507((class_437)menu);
                },()->{ if(screenFrames<5) throw new IllegalStateException("Category was not rendered"); expectedScreen=null; client.method_1507(new class_442()); });
            }
        }
    }
    private static void uiProbes() throws Exception {
        String owner="ru.recoin.implement.screens.menu.MenuScreen";
        String dropdown="ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent";
        class_310 client=class_310.method_1551();
        for(String section:List.of("Configs","Bots","Scripts","Casino","Cosmetics","Themes","Favorites","AutoBuy")) {
            add("section:"+section,"menu-section",section,24,()->{
                Object menu=menu(); Object panel=field(menu,owner,"dropdownMenuComponent");
                call(panel,dropdown,"openSection",section);
                expectedScreen=menu.getClass(); screenFrames=0;
                client.method_1507((class_437)menu);
            },()->{ if(screenFrames<5) throw new IllegalStateException("Section was not rendered"); expectedScreen=null; client.method_1507(new class_442()); });
        }
        for(Object module:modules) {
            if(((List<?>)call(module,SETTINGS,"settings")).isEmpty()) continue;
            String label=(String)call(module,MODULE,"getName");
            Set<?> hidden=(Set<?>)field(null,dropdown,"HIDDEN_MODULES");
            Object probeMenu=menu();
            Object probePanel=field(probeMenu,owner,"dropdownMenuComponent");
            if(hidden.contains(label) || label.equals("Cosmetics") || !(boolean)call(probePanel,dropdown,"hasSettings",module)) {
                record("popup:"+original(module),"module-settings-ui",label,"skipped","Uses a dedicated screen/section, is hidden from the module list, or has no visible default settings");
                continue;
            }
            add("popup:"+original(module),"module-settings-ui",label,18,()->{
                Object menu=menu(); Object panel=field(menu,owner,"dropdownMenuComponent");
                call(menu,owner,"setCategory",call(module,MODULE,"getCategory"));
                Object search=field(menu,owner,"searchComponent");
                field(search,original(search),"text",label);
                field(panel,dropdown,"popupModule",module);
                field(panel,dropdown,"popupShown",module);
                field(panel,dropdown,"popupAnim",1.0F);
                expectedScreen=menu.getClass(); screenFrames=0;
                client.method_1507((class_437)menu);
            },()->{
                if(screenFrames<5) throw new IllegalStateException("Settings screen was not rendered");
                Object menu=client.field_1755;
                Object panel=field(menu,owner,"dropdownMenuComponent");
                if(field(panel,dropdown,"popupModule")!=module) throw new IllegalStateException("Settings popup was not visible for module");
                expectedScreen=null; client.method_1507(new class_442());
            });
        }
        report.addProperty("queuedUiProbes",queue.size());
    }
    private static void resetModules() throws Exception {
        for(Object module:modules) if((boolean)call(module,MODULE,"isState")) call(module,MODULE,"setState",false);
    }
    private static void moduleProbe(Object module,String suffix,Object setting,Object value,Object original,String setter,int ticks) throws Exception {
        String label=call(module,MODULE,"getName")+suffix;
        add("module:"+original(module)+suffix,"world-module",label,ticks,()->{
            resetModules();
            class_310 client=class_310.method_1551(); client.method_1507(null);
            if(client.field_1687==null || client.field_1724==null) throw new IllegalStateException("World/player missing during world probe");
            if(FOCUSED || PERFORMANCE) {
                if(client.field_1687.method_8469(-9001)==null) {
                    var fake=new class_745(client.field_1687,new com.mojang.authlib.GameProfile(UUID.fromString("9b09abc0-e211-4988-8910-c2517b0ae6b5"),"AuditTarget"));
                    fake.method_5838(-9001); fake.method_5808(0.0D,80.0D,4.0D,180.0F,0.0F); fake.method_24830(true); fake.method_6033(20.0F);
                    client.field_1687.method_53875(fake);
                }
                for(Object s:(List<?>)call(module,SETTINGS,"settings")) {
                    if(type(IMPLEMENT+"MultiSelectSetting").isInstance(s)) {
                        List<?> initial=new ArrayList<>((List<?>)call(s,IMPLEMENT+"MultiSelectSetting","getSelected"));
                        List<?> choices=(List<?>)call(s,IMPLEMENT+"MultiSelectSetting","getList");
                        if(choices!=null) {
                            String title=(String)call(s,SETTING,"getName");
                            call(s,IMPLEMENT+"MultiSelectSetting","setSelected",title.equalsIgnoreCase("Pause")?new ArrayList<>():new ArrayList<>(choices));
                            guardRestores.add(()->{try{call(s,IMPLEMENT+"MultiSelectSetting","setSelected",new ArrayList<>(initial));}catch(Exception e){throw new IllegalStateException(e);}});
                        }
                    }
                }
            }
            if(setting!=null) call(setting,original(setting),setter,value);
            for(Object s:(List<?>)call(module,SETTINGS,"settings")) call(s,SETTING,"isVisible");
            call(module,MODULE,"setState",true);
        },()->{
            boolean targetAcquired=true;
            if(suffix.contains("pause-disabled active target")) {
                targetAcquired=call(module,original(module),"getActiveTarget")!=null;
                report.getAsJsonObject("running").addProperty("targetAcquired",targetAcquired);
            }
            call(module,MODULE,"setState",false);
            if(setting!=null) call(setting,original(setting),setter,original);
            for(Runnable restore:guardRestores) restore.run(); guardRestores.clear();
            class_310.method_1551().method_1507(null);
            if(!targetAcquired) throw new IllegalStateException("Test fixture did not exercise CrystalAura target acquisition");
        });
    }
    private static void worldProbes() throws Exception {
        if (VISUAL_BINDS) { visualBindProbes(); return; }
        if (PERFORMANCE || AIR_STUCK || AUTO_EC) {
            if (PERFORMANCE) optimizationProbes();
            if (AIR_STUCK) airStuckProbes();
            if (AUTO_EC) autoECProbes();
            if (AUTO_TOTEM) autoTotemProbes();
            return;
        }
        if (AUTO_TOTEM) { autoTotemProbes(); return; }
        screens(true);
        for(Object module:modules) {
            String owner=original(module), simple=owner.substring(owner.lastIndexOf('.')+1);
            String category=call(module,MODULE,"getCategory").toString();
            if(FOCUSED && !category.equals("RENDER") && !category.equals("COMBAT")) continue;
            if(isolated.contains(simple)) {
                record("module:"+owner,"world-module",simple,"skipped","External messaging/remote connection not activated in local audit");
                continue;
            }
            moduleProbe(module," / default",null,null,null,null,20);
            for(Object setting:(List<?>)call(module,SETTINGS,"settings")) {
                String so=original(setting);
                if(so==null) continue;
                String title=" / "+call(setting,SETTING,"getName")+" = ";
                if(so.equals(IMPLEMENT+"SelectSetting")) {
                    Object selected=call(setting,so,"getSelected");
                    List<?> list=(List<?>)call(setting,so,"getList");
                    if(list!=null) for(Object option:list) if(!Objects.equals(option,selected)) moduleProbe(module,title+option,setting,option,selected,"setSelected",10);
                } else if(so.equals(IMPLEMENT+"BooleanSetting")) {
                    boolean initial=(boolean)call(setting,so,"isValue");
                    moduleProbe(module,title+!initial,setting,!initial,initial,"setValue",8);
                } else if(so.equals(IMPLEMENT+"ValueSetting") && !FOCUSED) {
                    float initial=(float)call(setting,so,"getValue");
                    for(String bound:List.of("getMin","getMax")) {
                        float value=(float)call(setting,so,bound);
                        if(value!=initial) moduleProbe(module,title+value,setting,value,initial,"setValue",6);
                    }
                }
            }
        }
        if(FOCUSED) {
            Object crystal=modules.stream().filter(m->original(m).endsWith(".CrystalAura")).findFirst().orElseThrow();
            Object pause=((List<?>)call(crystal,SETTINGS,"settings")).stream().filter(s->{try{return "Pause".equals(call(s,SETTING,"getName"));}catch(Exception e){throw new IllegalStateException(e);}}).findFirst().orElseThrow();
            Object initial=new ArrayList<>((List<?>)call(pause,IMPLEMENT+"MultiSelectSetting","getSelected"));
            moduleProbe(crystal," / pause-disabled active target",pause,new ArrayList<>(),initial,"setSelected",60);
        }
        report.addProperty("queuedWorldProbes",queue.size()); save();
    }
    private static Set<String> staffNames(Object staff) throws Exception {
        Map<?, ?> tracked = (Map<?, ?>) field(staff, "ru.recoin.implement.features.draggables.StaffList", "list");
        Set<String> names = new HashSet<>();
        for (Object entry : tracked.keySet()) names.add(((class_640) entry).method_2966().name());
        return names;
    }

    private static void optimizationProbes() throws Exception {
        add("opt:rect-batch-pixels", "visual-regression", "Batched HUD rectangles match direct draws with overlap, scissor changes and overflow", 1,
                () -> {}, RecoinAudit::checkRectBatchPixels);
        add("opt:cape-entity-lifetime", "regression", "Cape state follows the player object and clears when the render state is reused", 1,
                () -> {}, RecoinAudit::checkCapeLifetime);
        add("opt:cape-geometry", "visual-regression", "Record transformed cape vertices, normals, UV and light", 1,
                () -> {}, RecoinAudit::checkCapeGeometry);
        add("opt:blur-gpu-lifetime", "regression", "Blur and shadow buffers close on resize and are recreated after shutdown", 1,
                () -> {}, RecoinAudit::checkBlurLifetime);
        class_310 client = class_310.method_1551();
        String owner = "ru.recoin.implement.features.draggables.StaffList";
        String registry = "ru.recoin.api.repository.staff.StaffRegistry";
        Object staff = type(owner).getDeclaredConstructor().newInstance();
        var teams = new ArrayList<class_268>();
        Set<String> saved = new HashSet<>((Set<String>) call(null, registry, "names"));
        add("opt:staff-scoreboard", "regression", "Staff detection with 3000 ordinary scoreboard teams", 1, () -> {
            resetModules(); client.method_1507(null);
            call(null, registry, "clear");
            var board = client.field_1687.method_8428();
            for (int i = 0; i < 3000; i++) {
                class_268 team = board.method_1171("opt_" + i);
                board.method_1172("OptNormal" + i, team); teams.add(team);
            }
            class_268 helper = board.method_1171("opt_helper"); teams.add(helper);
            helper.method_1138(class_2561.method_43470("[Helper] "));
            board.method_1172("OptHelper", helper);
            class_268 manual = board.method_1171("opt_manual"); teams.add(manual);
            board.method_1172("OptNamed", manual); call(null, registry, "add", "OptNamed");
            call(staff, owner, "tick");
            if (!staffNames(staff).equals(Set.of("OptHelper", "OptNamed")))
                throw new IllegalStateException("Staff roster changed: " + staffNames(staff));
            long begin = System.nanoTime();
            for (int i = 0; i < 40; i++) call(staff, owner, "tick");
            report.addProperty("staff3000Teams40TicksMs", (System.nanoTime() - begin) / 1e6);
        }, () -> {});
        add("opt:staff-prefix-change", "regression", "Changed team prefix is recognized on the next tick", 1, () -> {
            teams.getFirst().method_1138(class_2561.method_43470("[Admin] "));
            call(staff, owner, "tick");
            if (!staffNames(staff).contains("OptNormal0")) throw new IllegalStateException("Changed team prefix was cached");
        }, () -> {});
        add("opt:staff-membership-change", "regression", "Scoreboard removal still fades out staff", 12, () -> {
            client.field_1687.method_8428().method_1157("OptHelper", teams.get(3000));
            call(staff, owner, "tick");
        }, () -> {
            try {
                call(staff, owner, "tick");
                if (staffNames(staff).contains("OptHelper")) throw new IllegalStateException("Removed staff never faded out");
            } finally {
                for (class_268 team : teams) client.field_1687.method_8428().method_1191(team);
                call(null, registry, "clear"); for (String name : saved) call(null, registry, "add", name);
            }
        });
        add("opt:cooldown-components", "regression", "Cooldown snapshots refresh after custom name changes", 1, () -> {
            String notifierOwner = "ru.recoin.common.util.item.CooldownReadyNotifier";
            Object notifier = field(null, notifierOwner, "INSTANCE");
            var inventory = client.field_1724.method_31548();
            class_1799 previous = inventory.method_5438(3).method_7972();
            try {
                class_1799 stack = new class_1799(class_1802.field_8477);
                inventory.method_5447(3, stack); call(notifier, notifierOwner, "tick");
                Map<?, ?> known = (Map<?, ?>) field(notifier, notifierOwner, "knownItems");
                Object group = client.field_1724.method_7357().method_62836(stack);
                if (known.containsKey(group)) throw new IllegalStateException("Ordinary diamond treated as cooldown item");
                stack.method_57379(class_9334.field_49631, class_2561.method_43470("Дезориентирующая штука"));
                call(notifier, notifierOwner, "tick");
                if (!known.containsKey(group)) throw new IllegalStateException("Changed custom item name was not recognized");
            } finally { inventory.method_5447(3, previous); }
        }, () -> {});
        for (String name : List.of("Hud", "EntityESP", "ProjectilePrediction", "Arrows", "TargetESP", "Trails", "HandsShader", "ShaderESP", "PlayerGlass", "WorldTweaks")) {
            for (Object module : modules) {
                if (!name.equals(call(module, MODULE, "getName")) && !(name.equals("Hud") && "Interface".equals(call(module, MODULE, "getName")))) continue;
                moduleProbe(module, " / optimized rendering", null, null, null, null, 35);
                break;
            }
        }
    }

    private static void ecFixture(Object module, int filled, boolean chest, boolean gear, boolean automatic) throws Exception {
        resetModules();
        airSetting(module, "Мало тотемов", automatic);
        class_310 client = class_310.method_1551();
        client.method_1507(null);
        var server = client.method_1576();
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            for (String command : List.of("gamemode survival @a", "clear @a", "tp @a 0 80 0 0 0",
                    "setblock 2 80 0 " + (chest ? "minecraft:ender_chest" : "minecraft:air")))
                server.method_3734().method_44252(server.method_3739(), command);
            var player = server.method_3760().method_14571().getFirst();
            var ec = player.method_7274();
            for (int i = 0; i < 27; i++) ec.method_5447(i, i < filled ? new class_1799(class_1802.field_20391, 64) : class_1799.field_8037);
            var inventory = player.method_31548();
            inventory.method_5447(0, new class_1799(class_1802.field_8477, 3));
            inventory.method_5447(1, new class_1799(class_1802.field_23141, 8));
            if (!chest) inventory.method_5447(18, new class_1799(class_1802.field_8466));
            if (automatic) inventory.method_5447(2, new class_1799(class_1802.field_8288));
            if (gear) {
                inventory.method_5447(39, new class_1799(class_1802.field_8805));
                inventory.method_5447(36, new class_1799(class_1802.field_8285));
                player.method_6122(class_1268.field_5810, new class_1799(class_1802.field_8255));
            }
        }, server).get(5, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static int[] ecSnapshot() throws Exception {
        class_310 client = class_310.method_1551();
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            var player = client.method_1576().method_3760().method_14571().getFirst();
            int[] result = new int[7];
            class_1792[] wanted = {class_1802.field_23141, class_1802.field_8477, class_1802.field_8255,
                    class_1802.field_8805, class_1802.field_8285, class_1802.field_8288, class_1802.field_8466};
            for (int i = 0; i < 27; i++) for (int j = 0; j < wanted.length; j++) {
                var stack = player.method_7274().method_5438(i);
                if (stack.method_31574(wanted[j])) result[j] += stack.method_7947();
            }
            return result;
        }, client.method_1576()).get(5, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static void autoECProbes() throws Exception {
        String owner = "ru.recoin.implement.features.modules.player.AutoEC";
        Object module = call(null, owner, "getInstance");
        class_310 client = class_310.method_1551();
        add("ec:priority-fixture", "regression", "Ender chest with one free slot", 60,
                () -> ecFixture(module, 26, true, true, false), () -> {});
        add("ec:anchors-first", "regression", "Anchors occupy the last slot; worn gear stays equipped", 150, () -> {
            call(module, MODULE, "setState", true); call(module, owner, "requestDeposit");
        }, () -> {
            int[] stored = ecSnapshot();
            if (stored[0] != 8 || stored[1] != 0 || stored[2] != 0 || stored[3] != 0 || stored[4] != 0)
                throw new IllegalStateException("Anchor priority or capacity protection failed: " + Arrays.toString(stored) + " / " + call(module, owner, "getStatus"));
            if (!client.field_1724.method_6118(class_1304.field_6169).method_31574(class_1802.field_8805))
                throw new IllegalStateException("Armor removed despite a full ender chest");
            call(module, MODULE, "setState", false);
        });
        add("ec:offhand-fixture", "regression", "Full inventory with anchors in the offhand and one chest slot free", 60, () -> {
            ecFixture(module, 26, true, true, false);
            var server = client.method_1576();
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                var player = server.method_3760().method_14571().getFirst();
                for (int i = 0; i < 36; i++) player.method_31548().method_5447(i, new class_1799(class_1802.field_8477, 64));
                player.method_6122(class_1268.field_5810, new class_1799(class_1802.field_23141, 8));
            }, server).get(5, java.util.concurrent.TimeUnit.SECONDS);
        }, () -> {});
        add("ec:offhand-anchor-priority", "regression", "Offhand anchors are stored before other items even with a full inventory", 150, () -> {
            call(module, MODULE, "setState", true); call(module, owner, "requestDeposit");
        }, () -> {
            int[] stored = ecSnapshot();
            if (stored[0] != 8 || stored[1] != 0 || stored[3] != 0 || stored[4] != 0)
                throw new IllegalStateException("Offhand anchor priority failed: " + Arrays.toString(stored) + " / " + call(module, owner, "getStatus"));
            call(module, MODULE, "setState", false);
        });
        add("ec:gear-fixture", "regression", "Empty ender chest and equipped gear", 60,
                () -> ecFixture(module, 0, true, true, false), () -> {});
        add("ec:all-items-and-gear", "regression", "Store inventory, offhand and armor with competing modules enabled", 220, () -> {
            for (Object candidate : modules) {
                String name = (String) call(candidate, MODULE, "getName");
                if (Set.of("AutoArmor", "AutoTotem", "EnderChestPlus").contains(name)) call(candidate, MODULE, "setState", true);
            }
            call(module, MODULE, "setState", true); call(module, owner, "requestDeposit");
        }, () -> {
            int[] stored = ecSnapshot();
            if (stored[0] != 8 || stored[1] != 3 || stored[2] != 1 || stored[3] != 1 || stored[4] != 1)
                throw new IllegalStateException("Inventory/offhand/armor not stored: " + Arrays.toString(stored) + " / " + call(module, owner, "getStatus"));
            resetModules();
        });
        add("ec:placement-fixture", "regression", "No nearby chest; ender chest item in main inventory", 60,
                () -> ecFixture(module, 0, false, false, false), () -> {});
        add("ec:place-own-chest", "regression", "Place an ender chest, open it and store items", 220, () -> {
            call(module, MODULE, "setState", true); call(module, owner, "requestDeposit");
        }, () -> {
            int[] stored = ecSnapshot();
            if (stored[0] != 8 || stored[1] != 3 || stored[6] != 0)
                throw new IllegalStateException("Own chest placement/deposit failed: " + Arrays.toString(stored) + " / " + call(module, owner, "getStatus"));
            call(module, MODULE, "setState", false);
        });
        add("ec:auto-fixture", "regression", "Low totem count starts storage automatically", 60,
                () -> ecFixture(module, 0, true, false, true), () -> {});
        add("ec:auto-low-totems", "regression", "Automatic trigger stores the remaining totem and inventory", 180, () -> {
            call(module, MODULE, "setState", true);
        }, () -> {
            int[] stored = ecSnapshot();
            if (stored[0] != 8 || stored[1] != 3 || stored[5] != 1)
                throw new IllegalStateException("Automatic low-totem trigger failed: " + Arrays.toString(stored) + " / " + call(module, owner, "getStatus"));
            call(module, MODULE, "setState", false);
        });
        report.addProperty("queuedWorldProbes", queue.size()); save();
    }

    public static void recordAirPacket(class_2596<?> packet) {
        if (AIR_STUCK && airCapture && (packet instanceof class_2828 || packet instanceof class_2824)) airPackets.add(packet);
    }

    private static void airSetting(Object module, String name, Object value) throws Exception {
        for (Object setting : (List<?>) call(module, SETTINGS, "settings")) {
            if (!name.equals(call(setting, SETTING, "getName"))) continue;
            String owner = original(setting);
            call(setting, owner, value instanceof Boolean ? "setValue" : "setSelected", value);
            return;
        }
        throw new IllegalStateException("Missing AirStuck setting " + name);
    }

    private static Object airMove(Object module, double y, double dy, class_1792 main, class_1792 off) throws Exception {
        class_310 client = class_310.method_1551();
        client.field_1724.method_5808(0.0D, y, 0.0D, 0.0F, 0.0F);
        client.field_1724.method_24830(false);
        client.field_1724.method_18800(0.0D, -0.5D, 0.0D);
        client.field_1724.field_6017 = 4.0D;
        client.field_1724.method_6122(class_1268.field_5808, new class_1799(main));
        client.field_1724.method_6122(class_1268.field_5810, new class_1799(off));
        Object move = type("ru.recoin.implement.events.player.MoveEvent").getDeclaredConstructor(class_243.class)
                .newInstance(new class_243(0.0D, dy, 0.0D));
        call(module, "ru.recoin.implement.features.modules.movement.AirStuck", "onMove", move);
        return move;
    }

    private static void airStuckProbes() throws Exception {
        String owner = "ru.recoin.implement.features.modules.movement.AirStuck";
        Object air = call(null, owner, "getInstance");
        class_310 client = class_310.method_1551();
        add("air:fixture", "regression", "AirStuck local-world fixture", 30, () -> {
            resetModules(); client.method_1507(null);
        }, () -> {});
        add("air:mace-wait", "regression", "Mace waits above ground and stops at 0.07 blocks", 1, () -> {
            airSetting(air, "Mode", "SpookyTime");
            airSetting(air, "Ждать с булавой", true);
            airSetting(air, "Ground Stop", false);
            call(air, MODULE, "setState", true);
            airMove(air, 84.0D, -0.5D, class_1802.field_49814, class_1802.field_8162);
            if ((boolean) call(air, owner, "isFrozen")) throw new IllegalStateException("Mace froze before approaching ground");
            airMove(air, 80.2D, -0.5D, class_1802.field_49814, class_1802.field_8162);
            if (!(boolean) call(air, owner, "isFrozen") || Math.abs(client.field_1724.method_23318() - 80.07D) > 1.0E-6D)
                throw new IllegalStateException("Mace did not freeze at the donor ground offset: frozen=" + call(air, owner, "isFrozen")
                        + ", y=" + client.field_1724.method_23318() + ", ground=" + call(air, owner, "findMaceGroundY"));
        }, () -> { call(air, MODULE, "setState", false); });
        add("air:offhand-mace", "regression", "Mace waiting also recognizes the offhand", 1, () -> {
            call(air, MODULE, "setState", true);
            airMove(air, 80.2D, -0.5D, class_1802.field_8162, class_1802.field_49814);
            if (!(boolean) call(air, owner, "isFrozen")) throw new IllegalStateException("Offhand mace not recognized");
        }, () -> { call(air, MODULE, "setState", false); });
        add("air:wait-disabled", "regression", "Disabling mace waiting preserves the existing freeze", 1, () -> {
            airSetting(air, "Ждать с булавой", false);
            call(air, MODULE, "setState", true);
            airMove(air, 84.0D, -0.5D, class_1802.field_49814, class_1802.field_8162);
            if (!(boolean) call(air, owner, "isFrozen")) throw new IllegalStateException("Existing freeze stopped working");
        }, () -> { call(air, MODULE, "setState", false); });
        add("air:repeat-cycle", "regression", "Four-second cycle retains ground clearance and old-position target", 1, () -> {
            airSetting(air, "Ждать с булавой", true);
            call(air, MODULE, "setState", true);
            airMove(air, 80.2D, -0.5D, class_1802.field_49814, class_1802.field_8162);
            var marker = new class_745(client.field_1687, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "AirMarker"));
            field(air, owner, "oldPositionTarget", marker);
            field(air, owner, "freezeStartedAt", System.nanoTime() - 5_000_000_000L);
            call(air, owner, "updateFreezeState");
            if ((boolean) call(air, owner, "isFrozen") || !(boolean) field(air, owner, "spookyReleased"))
                throw new IllegalStateException("Existing timed release was changed");
            Object move = type("ru.recoin.implement.events.player.MoveEvent").getDeclaredConstructor(class_243.class)
                    .newInstance(new class_243(0, -0.5, 0));
            call(air, owner, "onMove", move);
            class_243 movement = (class_243) call(move, "ru.recoin.implement.events.player.MoveEvent", "getMovement");
            if (client.field_1724.method_23318() + movement.field_1351 < 80.05D) throw new IllegalStateException("Timed release would land the player");
            call(air, owner, "updateFreezeState");
            if (!(boolean) call(air, owner, "isFrozen") || field(air, owner, "oldPositionTarget") != marker)
                throw new IllegalStateException("Repeat freeze or old-position target was lost");
            field(air, owner, "oldPositionTarget", null);
        }, () -> { field(air, owner, "oldPositionTarget", null); call(air, MODULE, "setState", false); });
        add("air:attack-look-order", "regression", "Silent look precedes attacks and unchanged angles are deduplicated", 10, () -> {
            call(air, MODULE, "setState", true);
            airMove(air, 80.2D, -0.5D, class_1802.field_49814, class_1802.field_8162);
            Object rotations = field(null, "ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController", "INSTANCE");
            Class<?> angle = type("ru.recoin.implement.features.modules.combat.killaura.rotation.Angle");
            var target = new class_745(client.field_1687, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "AirPacketTarget"));
            target.method_5838(-9003);
            airPackets.clear(); airCapture = true;
            call(rotations, "ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController", "setRotation", angle.getDeclaredConstructor(float.class, float.class).newInstance(17F, 23F));
            client.method_1562().method_52787(class_2824.method_34206(target, false));
            client.method_1562().method_52787(class_2824.method_34206(target, false));
            call(rotations, "ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController", "setRotation", angle.getDeclaredConstructor(float.class, float.class).newInstance(42F, -18F));
            client.method_1562().method_52787(class_2824.method_34206(target, false));
        }, () -> {
            airCapture = false;
            try {
                var packets = new ArrayList<>(airPackets);
                if (packets.size() != 5 || !(packets.get(0) instanceof class_2828) || !(packets.get(1) instanceof class_2824)
                        || !(packets.get(2) instanceof class_2824) || !(packets.get(3) instanceof class_2828) || !(packets.get(4) instanceof class_2824))
                    throw new IllegalStateException("Expected LOOK, ATTACK, ATTACK, LOOK, ATTACK; got " + packets.stream().map(p -> p.getClass().getSimpleName()).toList());
                class_2828 first = (class_2828) packets.get(0), second = (class_2828) packets.get(3);
                if (first.method_12271(0) != 17F || first.method_12270(0) != 23F || second.method_12271(0) != 42F || second.method_12270(0) != -18F)
                    throw new IllegalStateException("Attack look used camera angles instead of silent rotations");
            } finally { call(air, MODULE, "setState", false); }
        });
        report.addProperty("queuedWorldProbes", queue.size()); save();
    }

    private static void autoTotemProbes() throws Exception {
        String owner = "ru.recoin.implement.features.modules.combat.AutoTotem";
        Object totem = call(null, owner, "getInstance");
        class_310 client = class_310.method_1551();
        add("mace:fixture", "regression", "Local inventory and collision fixture", 50, () -> {
            resetModules();
            client.method_1507(null);
            client.method_1576().execute(() -> {
                for (String command : List.of("clear @a", "item replace entity @a weapon.offhand with minecraft:shield",
                        "give @a minecraft:totem_of_undying 4", "setblock 6 79 0 minecraft:stone_slab[type=bottom]")) {
                    client.method_1576().method_3734().method_44252(client.method_1576().method_3739(), command);
                }
            });
            macePlayer = new class_745(client.field_1687,
                    new com.mojang.authlib.GameProfile(UUID.fromString("db90ee5a-8fbe-431d-9343-39e6b925aa24"), "MaceLandingTest"));
            macePlayer.method_5838(-9002);
            macePlayer.method_6033(20.0F);
            macePlayer.method_6122(class_1268.field_5808, new class_1799(class_1802.field_49814));
            client.field_1687.method_53875(macePlayer);
        }, () -> {});
        add("mace:ground-without-flag", "regression", "Remote player lands while onGround remains false", 1, () -> {
            macePlayer.method_5808(0.0D, 80.0D, 3.0D, 0.0F, 0.0F);
            macePlayer.method_24830(false);
            if (!(boolean) call(totem, owner, "hasLanded", macePlayer)) throw new IllegalStateException("Solid ground not detected without remote onGround flag");
        }, () -> {});
        add("mace:air-with-ground-flag", "regression", "Stale onGround does not end an airborne threat", 1, () -> {
            macePlayer.method_5808(0.0D, 84.0D, 3.0D, 0.0F, 0.0F);
            macePlayer.method_24830(true);
            if ((boolean) call(totem, owner, "hasLanded", macePlayer)) throw new IllegalStateException("Air treated as supporting ground");
        }, () -> {});
        add("mace:slab-without-flag", "regression", "Remote player lands on a half slab", 1, () -> {
            macePlayer.method_5808(6.5D, 79.5D, 0.5D, 0.0F, 0.0F);
            macePlayer.method_24830(false);
            if (!(boolean) call(totem, owner, "hasLanded", macePlayer)) throw new IllegalStateException("Slab support not detected");
        }, () -> {});
        add("mace:just-above-ground", "regression", "Threat remains during the final centimeters of falling", 1, () -> {
            macePlayer.method_5808(0.0D, 80.02D, 3.0D, 0.0F, 0.0F);
            macePlayer.method_24830(false);
            if ((boolean) call(totem, owner, "hasLanded", macePlayer)) throw new IllegalStateException("Threat ended before ground contact");
        }, () -> {});
        add("mace:equip-totem", "regression", "Falling mace equips a totem", 30, () -> {
            Object triggers = field(totem, owner, "triggerSetting");
            call(triggers, IMPLEMENT + "MultiSelectSetting", "setSelected", new ArrayList<>(List.of("Mace")));
            macePlayer.method_5808(0.0D, 84.0D, 3.0D, 0.0F, 0.0F);
            macePlayer.method_24830(false);
            if (!client.field_1724.method_6079().method_31574(class_1802.field_8255)) throw new IllegalStateException("Initial offhand shield missing");
            call(totem, MODULE, "setState", true);
        }, () -> {
            if (!client.field_1724.method_6079().method_31574(class_1802.field_8288)) throw new IllegalStateException("Mace threat did not equip a totem");
            macePlayer.method_5808(0.0D, 80.0D, 3.0D, 0.0F, 0.0F);
            macePlayer.method_24830(false);
        });
        add("mace:restore-offhand", "regression", "Landing releases threat and restores original shield", 40, () -> {}, () -> {
            try {
                if ((boolean) call(totem, owner, "isMaceThreat")) throw new IllegalStateException("Landed player remains a mace threat");
                if (!client.field_1724.method_6079().method_31574(class_1802.field_8255)) throw new IllegalStateException("Original shield not restored after landing");
                client.field_1724.method_6033(2.0F);
                if (!(boolean) call(totem, owner, "trigger")) throw new IllegalStateException("Low-health protection was lost");
            } finally {
                client.field_1724.method_6033(20.0F);
                call(totem, MODULE, "setState", false);
            }
        });
        String inventory = "ru.recoin.common.util.entity.PlayerInventoryComponent";
        String swaps = "ru.recoin.common.util.entity.ScreenWalkInventorySync";
        String screenWalk = "ru.recoin.implement.features.modules.movement.ScreenWalk";
        String script = "ru.recoin.common.util.task.scripts.Script";
        add("swap:release-after-error", "regression", "A failed inventory swap releases movement and the inventory queue", 1, () -> {
            Object walk = call(null, screenWalk, "getInstance");
            Object steps = field(null, inventory, "script");
            call(null, swaps, "deltaRun", (Runnable) () -> { throw new IllegalStateException("simulated click failure"); });
            if ((boolean) field(null, inventory, "canMove")) throw new IllegalStateException("Test swap did not block movement");
            String listener = "ru.recoin.core.listener.impl.EventListener";
            Object wasSprinting = field(null, listener, "serverSprint");
            try {
                field(null, listener, "serverSprint", false);
                field(null, inventory, "frozenInputTicks", 1);
                call(null, inventory, "tick");
            } finally {
                field(null, listener, "serverSprint", wasSprinting);
            }
            if (!(boolean) field(null, inventory, "canMove")
                    || (boolean) call(walk, screenWalk, "isExternalInventorySwapBlocked")
                    || !(boolean) call(steps, script, "isFinished")
                    || (boolean) call(null, inventory, "isInventoryActionBusy")) {
                throw new IllegalStateException("Failed swap left movement or inventory blocked");
            }
            if (!errors.removeIf(message -> message.contains("Inventory operation failed")
                    && message.contains("simulated click failure"))) {
                throw new IllegalStateException("The simulated failure was not logged");
            }
        }, () -> {});
        add("swap:release-after-timeout", "regression", "A stalled swap releases movement after the input timeout", 1, () -> {
            Object walk = call(null, screenWalk, "getInstance");
            Object steps = field(null, inventory, "script");
            call(null, swaps, "deltaRun", (Runnable) () -> { throw new AssertionError("Timed out swap must not run"); });
            call(steps, script, "setInterrupt", true);
            String input = "ru.recoin.implement.events.player.InputEvent";
            Object event = type(input).getConstructor(class_10185.class)
                    .newInstance(new class_10185(true, false, false, false, false, false, false));
            field(null, inventory, "frozenInputTicks", 60);
            call(null, inventory, "input", event);
            if ((int) call(event, input, "forward") != 1
                    || !(boolean) field(null, inventory, "canMove")
                    || (boolean) call(walk, screenWalk, "isExternalInventorySwapBlocked")
                    || !(boolean) call(steps, script, "isFinished")
                    || (boolean) call(null, inventory, "isInventoryActionBusy")) {
                throw new IllegalStateException("Stalled swap left movement or inventory blocked");
            }
        }, () -> {});
        report.addProperty("queuedWorldProbes", queue.size());
        save();
    }
    private static void visualBindProbes() throws Exception {
        class_310 client = class_310.method_1551();
        Object atmosphere = modules.stream().filter(m -> original(m).endsWith(".Atmosphere")).findFirst().orElseThrow();
        Object tweaks = modules.stream().filter(m -> original(m).endsWith(".WorldTweaks")).findFirst().orElseThrow();
        Object mode = field(atmosphere, original(atmosphere), "mode");
        for (Object option : (List<?>) call(mode, IMPLEMENT + "SelectSetting", "getList")) {
            add("visual:atmosphere:" + option, "visual-regression", "Atmosphere / " + option, 15, () -> {
                resetModules(); client.method_1507(null);
                call(mode, IMPLEMENT + "SelectSetting", "setSelected", option);
                call(atmosphere, MODULE, "setState", true);
            }, () -> {
                checkVisualPixels("Atmosphere / " + option);
                checkSyntheticEffect(atmosphere, "render");
                call(atmosphere, MODULE, "setState", false);
            });
        }
        Object worldModes = field(tweaks, original(tweaks), "modeSetting");
        Object skyMode = field(tweaks, original(tweaks), "skyShader");
        for (Object option : (List<?>) call(skyMode, IMPLEMENT + "SelectSetting", "getList")) {
            add("visual:sky:" + option, "visual-regression", "WorldTweaks sky / " + option, 15, () -> {
                resetModules(); client.method_1507(null);
                call(skyMode, IMPLEMENT + "SelectSetting", "setSelected", option);
                call(worldModes, IMPLEMENT + "MultiSelectSetting", "setSelected", new ArrayList<>(List.of("Sky Shader")));
                call(tweaks, MODULE, "setState", true);
            }, () -> {
                checkVisualPixels("sky / " + option);
                call(tweaks, MODULE, "setState", false);
            });
        }
        for (Object option : (List<?>) call(mode, IMPLEMENT + "SelectSetting", "getList")) {
            add("visual:combined:" + option, "visual-regression", "Atmosphere with WorldTweaks / " + option, 15, () -> {
                resetModules(); client.method_1507(null);
                call(mode, IMPLEMENT + "SelectSetting", "setSelected", option);
                call(worldModes, IMPLEMENT + "MultiSelectSetting", "setSelected", new ArrayList<>(List.of("Fog", "Fog Blur", "Sky Shader", "Aurora Sky")));
                call(tweaks, MODULE, "setState", true);
                call(atmosphere, MODULE, "setState", true);
            }, () -> {
                checkVisualPixels("combined / " + option);
                call(tweaks, MODULE, "setState", false);
                call(atmosphere, MODULE, "setState", false);
            });
        }
        for (String option : List.of("Fog", "Fog Blur", "Sky Shader", "Aurora Sky", "Time")) {
            add("visual:world:" + option, "visual-regression", "WorldTweaks / " + option, 15, () -> {
                resetModules(); client.method_1507(null);
                call(worldModes, IMPLEMENT + "MultiSelectSetting", "setSelected", new ArrayList<>(List.of(option)));
                call(tweaks, MODULE, "setState", true);
            }, () -> {
                checkVisualPixels("WorldTweaks / " + option);
                if (option.equals("Fog")) checkSyntheticEffect(tweaks, "renderFog");
                if (option.equals("Fog Blur")) checkSyntheticEffect(tweaks, "renderFogBlur");
                call(tweaks, MODULE, "setState", false);
            });
        }
        add("visual:fog-overflow", "visual-regression", "Fog remains finite at high altitude looking down", 5, () -> {
            resetModules(); client.method_1507(null);
        }, () -> {
            var fb = client.method_1522();
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
                    .clearColorAndDepthTextures(fb.method_30277(), 0xFF4080C0, fb.method_30278(), 0.99998D);
            Object pipeline = field(null, original(tweaks), "FOG_PIPELINE");
            var projection = new org.joml.Matrix4f().perspective((float) Math.toRadians(70),
                    fb.field_1482 / (float) fb.field_1481, 0.05F, 100000.0F);
            call(pipeline, "ru.recoin.common.util.render.pipeline.AtmospherePipeline", "drawFog",
                    projection, new org.joml.Matrix4f().rotationX((float) -Math.PI / 2.0F),
                    new org.joml.Vector3f(0.0F, 10000.0F, 0.0F), 1.0F, 1.0F, 0xFFC8CCD4, 0.7F);
            checkVisualPixels("high-altitude fog");
        });
        String owner = "ru.recoin.implement.screens.menu.MenuScreen";
        String dropdown = "ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent";
        add("bind:open-menu", "bind-regression", "Open the WorldTweaks binding control", 20, () -> {
            resetModules();
            Object menu = menu();
            call(menu, owner, "setCategory", call(tweaks, MODULE, "getCategory"));
            Object search = field(menu, owner, "searchComponent");
            field(search, original(search), "text", "WorldTweaks");
            client.method_1507((class_437) menu);
        }, () -> {});
        add("bind:text-focus", "bind-regression", "Assign K after editing a text setting", 5, () -> {
            Object menu = client.field_1755;
            Object panel = field(menu, owner, "dropdownMenuComponent");
            Object text = type(IMPLEMENT + "TextSetting").getConstructor(String.class, String.class).newInstance("Probe", "Probe");
            field(panel, dropdown, "editingText", text);
            field(panel, dropdown, "bindingModule", tweaks);
            ((class_437) menu).method_25404(new class_11908(75, 0, 0));
            if ((int) call(tweaks, MODULE, "getKey") != 75) throw new IllegalStateException("Text editor intercepted the binding key");
        }, () -> {});
        add("bind:escape-preserves", "bind-regression", "Cancel rebinding without deleting the assigned key", 5, () -> {
            Object menu = client.field_1755;
            Object panel = field(menu, owner, "dropdownMenuComponent");
            field(panel, dropdown, "editingText", null);
            call(tweaks, MODULE, "setKey", 75);
            field(panel, dropdown, "bindingModule", tweaks);
            ((class_437) menu).method_25404(new class_11908(256, 0, 0));
            if ((int) call(tweaks, MODULE, "getKey") != 75) throw new IllegalStateException("Escape deleted the assigned key");
        }, () -> {});
        add("bind:menu-reopen", "bind-regression", "Reopen the menu without retaining an unfinished rebind", 10, () -> {
            Object menu = client.field_1755;
            Object panel = field(menu, owner, "dropdownMenuComponent");
            call(tweaks, MODULE, "setKey", 75);
            field(panel, dropdown, "bindingModule", tweaks);
            client.method_1507(null);
            call(menu, owner, "openGui");
            ((class_437) menu).method_25404(new class_11908(76, 0, 0));
            if ((int) call(tweaks, MODULE, "getKey") != 75) throw new IllegalStateException("Unfinished rebind survived closing the menu");
        }, () -> { client.method_1507(null); });
        add("bind:delete-explicit", "bind-regression", "Delete explicitly clears a key while Escape cancels", 5, () -> {
            Object menu = menu();
            client.method_1507((class_437) menu);
            Object panel = field(menu, owner, "dropdownMenuComponent");
            call(tweaks, MODULE, "setKey", 75);
            field(panel, dropdown, "bindingModule", tweaks);
            ((class_437) menu).method_25404(new class_11908(261, 0, 0));
            if ((int) call(tweaks, MODULE, "getKey") != -1) throw new IllegalStateException("Delete no longer clears the binding");
        }, () -> { client.method_1507(null); });
        add("bind:config-roundtrip", "bind-regression", "Assigned keys survive saving and loading a configuration", 5, () -> {
            call(tweaks, MODULE, "setKey", 75);
            Object main = call(null, "ru.recoin.core.Main", "getInstance");
            Object controller = call(main, "ru.recoin.core.Main", "getFileController");
            Object config = ((List<?>) field(controller, "ru.recoin.api.file.FileController", "clientFiles")).stream()
                    .filter(f -> original(f).equals("ru.recoin.api.file.impl.ModuleFile")).findFirst().orElseThrow();
            String json = (String) call(config, original(config), "exportJson");
            call(tweaks, MODULE, "setKey", -1);
            call(config, original(config), "importJson", json);
            if ((int) call(tweaks, MODULE, "getKey") != 75) throw new IllegalStateException("Configuration roundtrip lost the binding");
        }, () -> {});
        add("bind:mouse-button", "bind-regression", "A mouse button is captured before menu windows", 5, () -> {
            Object menu = menu();
            client.method_1507((class_437) menu);
            Object panel = field(menu, owner, "dropdownMenuComponent");
            field(panel, dropdown, "bindingModule", tweaks);
            ((class_437) menu).method_25402(new class_11909(0.0D, 0.0D, new class_11910(4, 0)), false);
            if ((int) call(tweaks, MODULE, "getKey") != 4) throw new IllegalStateException("Menu intercepted the mouse binding");
        }, () -> { client.method_1507(null); });
        add("bind:closing-window", "bind-regression", "A closing binding window cannot overwrite a key", 5, () -> {
            String managerOwner = "ru.recoin.implement.screens.menu.components.implement.window.WindowManager";
            String windowOwner = "ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow";
            Object manager = type(managerOwner).getDeclaredConstructor().newInstance();
            Object window = type("ru.recoin.implement.screens.menu.components.implement.window.implement.module.ModuleBindWindow")
                    .getConstructor(type(MODULE)).newInstance(tweaks);
            call(tweaks, MODULE, "setKey", 75);
            field(window, "ru.recoin.implement.screens.menu.components.implement.window.implement.AbstractBindWindow", "binding", true);
            call(window, windowOwner, "startCloseAnimation");
            call(manager, managerOwner, "add", window);
            call(manager, managerOwner, "keyPressed", 76, 0, 0);
            if ((int) call(tweaks, MODULE, "getKey") != 75) throw new IllegalStateException("A closing window changed the key");
        }, () -> {});
        add("bind:window-hit-test", "bind-regression", "Click reaches the window under the pointer", 5, () -> {
            String managerOwner = "ru.recoin.implement.screens.menu.components.implement.window.WindowManager";
            String windowOwner = "ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow";
            Object manager = type(managerOwner).getDeclaredConstructor().newInstance();
            var constructor = type("ru.recoin.implement.screens.menu.components.implement.window.implement.module.ModuleBindWindow")
                    .getConstructor(type(MODULE));
            Object left = constructor.newInstance(tweaks), right = constructor.newInstance(atmosphere);
            call(tweaks, MODULE, "setType", 1);
            call(atmosphere, MODULE, "setType", 1);
            call(left, windowOwner, "size", 160.0F, 70.0F);
            call(left, windowOwner, "position", 0.0F, 0.0F);
            call(right, windowOwner, "size", 160.0F, 70.0F);
            call(right, windowOwner, "position", 200.0F, 0.0F);
            call(manager, managerOwner, "add", left);
            call(manager, managerOwner, "add", right);
            call(manager, managerOwner, "mouseClicked", 130.0D, 43.0D, 0);
            if ((int) call(tweaks, MODULE, "getType") != 0 || (int) call(atmosphere, MODULE, "getType") != 1)
                throw new IllegalStateException("Click was dispatched to the wrong binding window");
            call(tweaks, MODULE, "setType", 1);
        }, () -> {});
        add("bind:disk-persistence", "bind-regression", "A menu-assigned key is written without waiting for autosave", 30, () -> {
            Object menu = menu();
            client.method_1507((class_437) menu);
            Object panel = field(menu, owner, "dropdownMenuComponent");
            field(panel, dropdown, "bindingModule", tweaks);
            ((class_437) menu).method_25404(new class_11908(75, 0, 0));
            client.method_1507(null);
        }, () -> {
            JsonObject config = JsonParser.parseString(Files.readString(Path.of("recoin/files/autoCfg.json"))).getAsJsonObject();
            if (config.getAsJsonObject("worldtweaks").get("bind").getAsInt() != 75)
                throw new IllegalStateException("Assigned key was not saved to disk");
        });
        report.addProperty("queuedWorldProbes", queue.size());
        save();
    }

    private static void checkSyntheticEffect(Object module, String method) throws Exception {
        var client = class_310.method_1551();
        var fb = client.method_1522();
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
                .clearColorAndDepthTextures(fb.method_30277(), 0xFF4080C0, fb.method_30278(), 0.999D);
        org.joml.Matrix4f projection = new org.joml.Matrix4f().perspective((float) Math.toRadians(70),
                fb.field_1482 / (float) fb.field_1481, 0.05F, 512.0F);
        while (org.lwjgl.opengl.GL11C.glGetError() != 0) {}
        call(module, original(module), method, projection);
        int error = org.lwjgl.opengl.GL11C.glGetError();
        if (error != 0) throw new IllegalStateException("GPU error after " + method + ": " + error);
        checkVisualPixels("synthetic " + method);
    }

    private static void checkCapeLifetime() throws Exception {
        var client = class_310.method_1551();
        var replacement = new class_745(client.field_1687,
                new com.mojang.authlib.GameProfile(client.field_1724.method_5667(), "CapeReplacement"));
        replacement.method_5838(client.field_1724.method_5628());
        var unrelated = new class_745(client.field_1687,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "NoCape"));
        class_1007 renderer = (class_1007) client.method_1561().method_3953(client.field_1724);
        var state = new class_10055();
        String owner = "ru.recoin.api.accessor.IWaveyCapeState";
        String getter = "recoin$getCapeSimulation";

        renderer.method_62604(client.field_1724, state, 0.25F);
        Object first = call(state, owner, getter);
        if (first == null || first != call(client.field_1724, owner, getter))
            throw new IllegalStateException("Missing simulation from the render state's player");
        renderer.method_62604(replacement, state, 0.25F);
        Object second = call(state, owner, getter);
        if (second == null || second == first || second != call(replacement, owner, getter))
            throw new IllegalStateException("A replacement player inherited another player's simulation");
        renderer.method_62604(unrelated, state, 0.25F);
        if (call(state, owner, getter) != null)
            throw new IllegalStateException("Reused render state retained the last player's simulation");
        renderer.method_62604(client.field_1724, state, 0.75F);
        if (call(state, owner, getter) != first)
            throw new IllegalStateException("Cape simulation was reset for the same player");
    }

    private static void checkBlurLifetime() throws Exception {
        String pipeline = "ru.recoin.common.util.render.pipeline.";
        String shadowOwner = pipeline + "DropShadowPipeline";
        Object shadow = field(null, shadowOwner, "INSTANCE");
        float[] radii = {4F, 4F, 4F, 4F};
        int tint = 0x8020354A;
        for (boolean styled : new boolean[] {false, true}) {
            String owner = pipeline + (styled ? "StyledBlurPipeline" : "DirectBlurPipeline");
            Object blur = type(owner).getDeclaredConstructor().newInstance();
            try {
                for (int cycle = 0; cycle < 3; cycle++) {
                    call(blur, owner, "drawBlur", 16F, 16F, 32F, 24F, 3F, radii, tint);
                    if (styled) {
                        call(blur, owner, "drawHudBlur", 16F, 16F, 32F, 24F, 1F, radii, tint, 0.6F, 0.8F);
                        call(blur, owner, "drawLiquidGlass", 16F, 16F, 32F, 24F, 3F, radii,
                                tint, 0.6F, 0.8F, 0.25F, 0.1F, 0.3F, 0.1F);
                    }
                    var oldCopy = (GpuTexture) field(blur, owner, "copyTexture");
                    var oldView = (GpuTextureView) field(blur, owner, "copyTextureView");
                    call(blur, owner, "ensureTextures", 64 + cycle * 16, 48);
                    if (!oldView.isClosed() || !oldCopy.isClosed())
                        throw new IllegalStateException("Blur retained its old framebuffer");

                    var copy = (GpuTexture) field(blur, owner, "copyTexture");
                    var view = (GpuTextureView) field(blur, owner, "copyTextureView");
                    var vertex = (GpuBuffer) field(blur, owner, "dummyVertexBuffer");
                    call(shadow, shadowOwner, "draw", 16F, 16F, 32F, 24F, radii, 2F, 1F, tint);
                    var shadowVertex = (GpuBuffer) field(shadow, shadowOwner, "vertexBuffer");
                    int glError = org.lwjgl.opengl.GL11C.glGetError();
                    if (glError != 0) throw new IllegalStateException("GPU error during blur lifecycle: " + glError);
                    call(blur, owner, "close");
                    call(blur, owner, "close");
                    call(shadow, shadowOwner, "close");
                    if (!view.isClosed() || !copy.isClosed() || !vertex.isClosed() || !shadowVertex.isClosed()
                            || field(blur, owner, "dataBuffer") != null
                            || (styled && (field(blur, owner, "glassBuffer") != null
                            || field(blur, owner, "hudBackdrop") != null))) {
                        throw new IllegalStateException("Blur or shadow retained resources at close");
                    }
                }
            } finally {
                call(blur, owner, "close");
                call(shadow, shadowOwner, "close");
            }
        }
    }

    private static void checkCapeGeometry() throws Exception {
        String owner = "ru.recoin.common.util.render.WaveyCapeRenderer";
        String simulationOwner = owner + "$Simulation";
        var constructor = type(simulationOwner).getDeclaredConstructor();
        constructor.setAccessible(true);
        Object simulation = constructor.newInstance();
        Object[] points = (Object[]) field(simulation, simulationOwner, "points");
        String pointOwner = owner + "$Point";
        for (int i = 0; i < points.length; i++) {
            field(points[i], pointOwner, "x", -0.18 * i * i);
            field(points[i], pointOwner, "y", -0.7 * i);
            field(points[i], pointOwner, "z", 0.08 * i * i);
        }
        var matrices = new class_4587();
        matrices.method_46416(3.0F, -2.0F, 0.5F);
        matrices.method_22905(0.75F, 1.25F, 0.875F);

        var hash = java.security.MessageDigest.getInstance("SHA-256");
        int[] attributes = {0};
        class_4588 consumer = (class_4588) Proxy.newProxyInstance(
                class_4588.class.getClassLoader(), new Class<?>[] {class_4588.class},
                (proxy, method, args) -> {
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    hash.update(method.getName().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    for (Object arg : args) {
                        int bits = arg instanceof Float f ? Float.floatToIntBits(f) : ((Number) arg).intValue();
                        for (int shift = 0; shift < 32; shift += 8) hash.update((byte) (bits >>> shift));
                    }
                    attributes[0]++;
                    return proxy;
                });
        for (float delta : new float[] {0.25F, 0.75F}) {
            call(null, owner, "renderSmoothCape", matrices.method_23760(), consumer, 0x00F000F0, simulation, delta);
        }
        String geometryHash = HexFormat.of().formatHex(hash.digest());
        report.addProperty("capeGeometrySha256", geometryHash);
        report.addProperty("capeGeometryAttributeCalls", attributes[0]);
        if (attributes[0] != 3168
                || !geometryHash.equals("24856775fa597b9efcd76d67350243389264e901da1c83c0e341f545e427d246"))
            throw new IllegalStateException("Cape vertices differ from the original geometry: " + geometryHash);
    }

    private static void checkRectBatchPixels() throws Exception {
        String pipelineOwner = "ru.recoin.common.util.render.pipeline.DirectRectPipeline";
        String mainOwner = "ru.recoin.core.Main";
        String scissorOwner = "ru.recoin.common.util.render.ScissorManager";
        Object pipeline = type(pipelineOwner).getDeclaredConstructor().newInstance();
        Object scissors = call(call(null, mainOwner, "getInstance"), mainOwner, "getScissorManager");
        var framebuffer = class_310.method_1551().method_1522();
        var encoder = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
        int texture = ((class_10868) framebuffer.method_30277()).method_68427();
        int bytes = Math.multiplyExact(Math.multiplyExact(framebuffer.field_1482, framebuffer.field_1481), 4);
        var pixels = org.lwjgl.system.MemoryUtil.memAlloc(bytes);
        byte[] expected = new byte[bytes];
        int background = 0xFF243049;
        try {
            for (boolean batch : new boolean[] {false, true}) {
                encoder.clearColorAndDepthTextures(framebuffer.method_30277(), background,
                        framebuffer.method_30278(), 1.0D);
                if (batch) call(pipeline, pipelineOwner, "beginBatch");
                for (int part = 0; part < 3; part++) {
                    boolean clipped = part == 1;
                    if (clipped) call(scissors, scissorOwner, "push", new org.joml.Matrix4f(), 13F, 11F, 72F, 68F);
                    try {
                        for (int i = 0; i < 25; i++) {
                            float x = 6F + (i * 11 + part * 7) % 76;
                            float y = 5F + (i * 13 + part * 9) % 76;
                            int[] colors = i % 2 == 0 ? new int[] {0x6673CFFE} :
                                    new int[] {0x80FF3333, 0x9933FF33, 0x77FFCCCC, 0x802D23FF};
                            call(pipeline, pipelineOwner, "drawRect", x, y, 24F, 26F, colors,
                                    new float[] {2F, 7F, 4F, 1F}, i % 3 == 0 ? -1F : 0F);
                        }
                    } finally {
                        if (clipped) call(scissors, scissorOwner, "pop");
                    }
                }
                if (batch) call(pipeline, pipelineOwner, "endBatch");
                int error = org.lwjgl.opengl.GL11C.glGetError();
                if (error != 0) throw new IllegalStateException("GPU error after rectangle draws: " + error);
                pixels.clear();
                org.lwjgl.opengl.GL45C.glGetTextureImage(texture, 0, org.lwjgl.opengl.GL11C.GL_RGBA,
                        org.lwjgl.opengl.GL11C.GL_UNSIGNED_BYTE, pixels);
                if (!batch) {
                    pixels.get(expected);
                    boolean drew = false;
                    for (int i = 0; i < bytes; i += 4) {
                        if (expected[i] != expected[0] || expected[i + 1] != expected[1] || expected[i + 2] != expected[2]) {
                            drew = true;
                            break;
                        }
                    }
                    if (!drew) throw new IllegalStateException("Direct rectangle reference produced a uniform image");
                } else {
                    for (int i = 0; i < bytes; i++) {
                        if (expected[i] != pixels.get(i)) throw new IllegalStateException("Rectangle batch differs at byte " + i);
                    }
                }
            }
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(pixels);
            call(pipeline, pipelineOwner, "close");
        }
        report.addProperty("rectangleBatchMatchedBytes", bytes);
    }

    private static void checkVisualPixels(String label) {
        var fb = class_310.method_1551().method_1522();
        int id = ((class_10868) fb.method_30277()).method_68427();
        int lit = 0, sum = 0;
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var pixel = stack.malloc(4);
            for (int y = 1; y <= 5; y++) for (int x = 1; x <= 7; x++) {
                pixel.clear();
                org.lwjgl.opengl.GL45C.glGetTextureSubImage(id, 0, x * fb.field_1482 / 8,
                        y * fb.field_1481 / 6, 0, 1, 1, 1, org.lwjgl.opengl.GL11C.GL_RGBA,
                        org.lwjgl.opengl.GL11C.GL_UNSIGNED_BYTE, pixel);
                int rgb = (pixel.get(0) & 255) + (pixel.get(1) & 255) + (pixel.get(2) & 255);
                sum += rgb;
                if (rgb > 9) lit++;
            }
        }
        System.out.println("RECOIN_VISUAL_PIXELS " + label + " lit=" + lit + "/35 sum=" + sum);
        if (lit < 7 || sum < 350) throw new IllegalStateException(label + " produced a black framebuffer: lit=" + lit + ", sum=" + sum);
    }

    private static void startWorld(class_310 client) throws Exception {
        if(Files.isDirectory(Path.of("saves/RecoinAudit"))) client.method_41735().method_57784("RecoinAudit",()->client.method_1507(new class_442()));
        else { creating=true; class_525.method_31130(client,()->client.method_1507(new class_442())); }
    }
    private static void fixture(class_310 client) {
        var server=client.method_1576();
        server.execute(()->{
            for (int x = -1; x <= 0; x++) for (int z = -1; z <= 0; z++) server.method_30002().method_8497(x, z);
            for(String command:List.of("gamemode creative @a","difficulty peaceful","gamerule minecraft:send_command_feedback false","fill -12 79 -12 12 79 12 minecraft:stone","fill -12 80 -12 12 94 12 minecraft:air","tp @a 0 80 0 0 10","time set noon","weather clear","give @a minecraft:diamond_sword","give @a minecraft:totem_of_undying","give @a minecraft:end_crystal 64","give @a minecraft:obsidian 64","setblock 0 79 3 minecraft:obsidian","setblock 2 80 3 minecraft:chest","summon minecraft:armor_stand 1 80 4 {NoGravity:1b}","summon minecraft:item 2 80 3 {Item:{id:\"minecraft:diamond\",count:1}}")) {
                server.method_3734().method_44252(server.method_3739(),command);
            }
        });
    }
    private static void tick(class_310 client) {
        try {
            if(client.method_18506()!=null) return;
            if(phase==0) { client.method_1507(new class_442()); phase=1; age=0; return; }
            if(phase==1) { if(++age<60) return; discover(); phase=2; age=0; if(AUTO_TOTEM || AIR_STUCK || AUTO_EC || PERFORMANCE || VISUAL_BINDS) queue.clear(); }
            if(phase==3) {
                if(creating && client.field_1755 instanceof class_525 create) {
                    var creator=create.method_48657(); creator.method_48710("RecoinAudit"); creator.method_48704(class_8100.class_4539.field_20626); creator.method_48713(true);
                    Method method=class_525.class.getDeclaredMethod("method_2736"); method.setAccessible(true); creating=false; method.invoke(create);
                }
                if(client.field_1687==null || client.field_1724==null) return;
                if(++age<80) return;
                fixture(client); queue.clear(); index=0; phase=6; age=0;
            }
            if (phase==6) {
                if (age > 600) throw new IllegalStateException("Audit platform was not synchronized to the client");
                if (++age < 60 || !client.field_1687.method_8320(new class_2338(0,79,0)).method_27852(class_2246.field_10340)) return;
                worldProbes(); phase=4; age=0;
            }
            if(phase!=2 && phase!=4) return;
            if(active==null) {
                if(index>=queue.size()) {
                    if(phase==2 && !UI_ONLY) { phase=3; age=0; startWorld(client); return; }
                    resetModules(); report.addProperty("status","completed"); report.remove("running"); save(); client.method_1490(); phase=5; return;
                }
                active=queue.get(index++); failure=null; errors.clear(); age=0; firstFrame=RecoinSmoke.frames;
                JsonObject running=new JsonObject(); running.addProperty("id",active.id); running.addProperty("kind",active.kind); running.addProperty("label",active.label); running.addProperty("startedAt",java.time.Instant.now().toString()); report.add("running",running); save();
                System.out.println("RECOIN_AUDIT_BEGIN "+active.id);
                try { active.begin.run(); } catch(Throwable error) { failure=error; }
                return;
            }
            if(failure==null && (++age<active.ticks || RecoinSmoke.frames-firstFrame<5)) return;
            try { active.end.run(); } catch(Throwable error) { if(failure==null) failure=error; }
            if(failure==null && !errors.isEmpty()) failure=new IllegalStateException(String.join("\n",errors));
            record(active.id,active.kind,active.label,failure==null?"passed":"failed",failure==null?null:trace(failure));
            JsonObject last=results.get(results.size()-1).getAsJsonObject(); last.addProperty("ticks",age); last.addProperty("frames",RecoinSmoke.frames-firstFrame);
            if(report.getAsJsonObject("running").has("targetAcquired")) last.add("targetAcquired",report.getAsJsonObject("running").get("targetAcquired"));
            System.out.println("RECOIN_AUDIT_END "+active.id+" "+last.get("status"));
            report.remove("running"); active=null; save();
        } catch(Throwable error) {
            try { report.addProperty("status","harness-error"); report.addProperty("harnessError",trace(error)); save(); } catch(Exception ignored) {}
            throw new IllegalStateException("Audit harness failed",error);
        }
    }
    private static String trace(Throwable error) {
        while(error instanceof InvocationTargetException && error.getCause()!=null) error=error.getCause();
        java.io.StringWriter text=new java.io.StringWriter(); error.printStackTrace(new java.io.PrintWriter(text)); return text.toString();
    }
}
