package ru.recoin.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Arrays;

@Pseudo
@Mixin(targets = "net.dimaskama.mcef.impl.MCEFApiImpl", remap = false)
public class MCEFApiImplMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lme/friwi/jcefmaven/CefAppBuilder;addJcefArgs([Ljava/lang/String;)V"), require = 0, remap = false)
    private String[] recoin$silenceChromiumLogs(String[] args) {
        String[] result = Arrays.copyOf(args, args.length + 1);
        result[args.length] = "--log-severity=disable";
        return result;
    }
}
