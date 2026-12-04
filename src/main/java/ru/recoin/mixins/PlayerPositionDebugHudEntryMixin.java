package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.debug.DebugHudLines;
import net.minecraft.client.gui.hud.debug.PlayerPositionDebugHudEntry;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.FreeCam;

import java.util.List;
import java.util.Locale;

@Mixin(PlayerPositionDebugHudEntry.class)
public class PlayerPositionDebugHudEntryMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recoin$freeCamCoordinates(DebugHudLines lines, World world,
                                           WorldChunk clientChunk, WorldChunk serverChunk,
                                           CallbackInfo ci) {
        FreeCam freeCam = FreeCam.getInstance();
        if (freeCam == null || !freeCam.isState() || freeCam.pos == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        Entity camera = client.getCameraEntity();
        Vec3d pos = freeCam.pos;
        BlockPos block = BlockPos.ofFloored(pos);
        ChunkPos chunk = new ChunkPos(block);
        String facing = camera == null ? "Unknown" : camera.getHorizontalFacing().toString();
        float yaw = camera == null ? 0.0F : MathHelper.wrapDegrees(camera.getYaw());
        float pitch = camera == null ? 0.0F : MathHelper.wrapDegrees(camera.getPitch());

        lines.addLinesToSection(Identifier.ofVanilla("position"), List.of(
                String.format(Locale.ROOT, "XYZ: %.3f / %.5f / %.3f", pos.x, pos.y, pos.z),
                String.format(Locale.ROOT, "Block: %d %d %d", block.getX(), block.getY(), block.getZ()),
                String.format(Locale.ROOT, "Chunk: %d %d %d", chunk.x, block.getY() >> 4, chunk.z),
                String.format(Locale.ROOT, "Facing: %s (%.1f / %.1f)", facing, yaw, pitch),
                String.valueOf(world.getRegistryKey().getValue())
        ));
        ci.cancel();
    }
}
