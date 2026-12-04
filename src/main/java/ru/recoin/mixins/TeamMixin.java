package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.player.NameProtect;

@Mixin(Team.class)
public class TeamMixin {
    @ModifyReturnValue(
            method = "decorateName(Lnet/minecraft/scoreboard/AbstractTeam;Lnet/minecraft/text/Text;)Lnet/minecraft/text/MutableText;",
            at = @At("RETURN")
    )
    private static MutableText recoin$protectAnarchy(MutableText original, AbstractTeam team, Text name) {
        return NameProtect.protectAnarchy(original);
    }
}
