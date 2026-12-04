-injars 'build/libs/RecoinDLC-1.1.jar'(!**.jar;!META-INF/versions/**,!META-INF/*.SF,!META-INF/*.DSA,!META-INF/*.RSA)
-outjars 'build/libs/RecoinDLC-1.1-obfuscated.jar'
-include 'build/proguard/libraries.pro'

-dontshrink
-dontoptimize
-dontskipnonpubliclibraryclassmembers
-dontwarn dev.redstones.mediaplayerinfo.impl.linux.**
-dontwarn org.eclipse.jdt.core.JDTCompilerAdapter
-dontwarn org.eclipse.jdt.internal.compiler.apt.model.ElementsImpl9
-dontwarn net.minecraft.**
-dontwarn java.lang.invoke.MethodHandle
-dontusemixedcaseclassnames
-keeppackagenames **
-keepdirectories
-keepattributes Exceptions,InnerClasses,EnclosingMethod,Signature,*Annotation*,AnnotationDefault,MethodParameters,Record,NestHost,NestMembers,PermittedSubclasses,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-printmapping 'build/proguard/mapping.txt'
-printseeds 'build/proguard/seeds.txt'
-printconfiguration 'build/proguard/effective.pro'

-keep class !ru.recoin.**,** { *; }
-keep interface * extends com.sun.jna.Library { *; }
-keep interface * extends com.sun.jna.Callback { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class ru.recoin.core.Main {
    public <init>();
    public void onInitialize();
}
-keep class ru.recoin.mixins.** { *; }
-keep @org.spongepowered.asm.mixin.Mixin class * { *; }
-keep class ru.recoin.**Accessor { *; }
-keep class ru.recoin.**Invoker { *; }
-keep class ru.recoin.api.accessor.** { *; }
-keep class ru.recoin.api.mods.geckolib.** { *; }
-keep class ru.recoin.api.mods.zakoopt.MixinPlugin { *; }
-keep class ru.recoin.api.mods.zakoopt.ModMenuEntry { *; }
-keep class ru.recoin.api.mods.zakoopt.SodiumOptions { *; }
-keep class ru.recoin.api.mods.zakoopt.Guard {
    public static void fail(java.lang.Throwable,java.lang.String,java.lang.String);
}
-keep class ru.recoin.common.script.** { *; }
-keep class ru.recoin.common.compat.** { *; }
-keepnames class ru.recoin.implement.features.draggables.**

-keep @interface * { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
    @org.spongepowered.asm.mixin.gen.Accessor <methods>;
    @org.spongepowered.asm.mixin.gen.Invoker <methods>;
}
-keepclassmembers class ru.recoin.api.repository.** {
    <fields>;
}
-keepclassmembers class ru.recoin.common.util.bot.BotPreferences$Profile {
    <fields>;
}
-keepclassmembers class ru.recoin.common.navigation.mine.MineRecordingData**,ru.recoin.common.navigation.mine.MinePatternModel**,ru.recoin.common.util.stats.ClientStats$**,ru.recoin.implement.screens.mainmenu.RoomStore**,ru.recoin.implement.screens.mainmenu.AltAccountStore$AccountData,ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic,ru.recoin.implement.features.modules.render.cosmetics.custom.UserCube,ru.recoin.implement.features.modules.render.tv.TVScreen {
    <fields>;
}
-keepclassmembers enum * {
    public static final ** *;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers class * extends java.lang.Record { *; }
-keepclasseswithmembers,includedescriptorclasses class * {
    native <methods>;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    private void readObjectNoData();
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
