package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public class AutoChorus extends Module {
    private static final Pattern DUEL_WORLD = Pattern.compile("duels?\\d*(?:_\\d+)?");
    private static final int COMBAT_TICKS = 30 * 20;
    private static final double MAX_DISTANCE_SQUARED = 12.0 * 12.0;
    private static final int TRAP_SEARCH_RADIUS = 4;

    private final Map<PlayerEntity, Integer> opponents = new HashMap<>();
    private final Set<PlayerEntity> responded = new HashSet<>();
    private ClientWorld world;
    private ClientPlayerEntity player;
    private Hand eatingHand;
    private int eatingDeadline;
    private int previousSlot = -1;
    private int chorusSlot = -1;

    public AutoChorus() {
        super("AutoChorus", "Auto Chorus", ModuleCategory.COMBAT);
    }

    public static AutoChorus getInstance() {
        return Instance.get(AutoChorus.class);
    }

    @EventHandler(Priority.LOWEST)
    public void onDamage(PacketEvent event) {
        if (!event.isReceive() || event.isCancelled() || !(event.getPacket() instanceof EntityDamageS2CPacket damage)) return;
        ClientWorld packetWorld = mc.world;
        ClientPlayerEntity local = mc.player;
        if (packetWorld == null || local == null || (damage.entityId() != local.getId() && damage.sourceCauseId() != local.getId())) return;
        mc.execute(() -> {
            if (!isState() || mc.world != packetWorld || mc.player != local) return;
            updateSession();
            int opponentId = damage.entityId() == local.getId() ? damage.sourceCauseId() : damage.entityId();
            var other = world.getEntityById(opponentId);
            if (other instanceof PlayerEntity opponent && opponent != local) {
                opponents.put(opponent, local.age + COMBAT_TICKS);
            }
        });
    }

    @EventHandler
    public void onTick(TickEvent event) {
        updateSession();
        if (world == null || player == null || mc.interactionManager == null) return;

        opponents.entrySet().removeIf(entry -> entry.getValue() <= player.age || entry.getKey().isRemoved());
        responded.removeIf(opponent -> opponent.isRemoved() || !isUsingChorus(opponent));

        boolean canPlay = player.isAlive() && !player.isSpectator() && mc.currentScreen == null;
        if (eatingHand != null) {
            boolean cancel = !canPlay || player.age >= eatingDeadline;
            if (!cancel && isEating(player)) return;
            finishEating(cancel);
        }
        if (!canPlay || player.isUsingItem() || PlayerInventoryComponent.isInventoryActionBusy()) return;

        PlayerEntity target = null;
        for (PlayerEntity opponent : opponents.keySet()) {
            if (canRespondTo(opponent) && (target == null || player.squaredDistanceTo(opponent) < player.squaredDistanceTo(target))) {
                target = opponent;
            }
        }
        if (target == null && opponents.isEmpty()
                && (ServerUtil.inPvp() || DUEL_WORLD.matcher(ServerUtil.getWorldType()).matches())) {
            PlayerEntity nearby = findOnlyNearbyOpponent();
            if (nearby != null && canRespondTo(nearby)) target = nearby;
        }
        if (target != null && attemptEating()) responded.add(target);
    }

    private PlayerEntity findOnlyNearbyOpponent() {
        PlayerEntity nearby = null;
        for (PlayerEntity candidate : world.getPlayers()) {
            if (!isOpponentNearby(candidate)) continue;
            if (nearby != null) return null;
            nearby = candidate;
        }
        return nearby;
    }

    private boolean isOpponentNearby(PlayerEntity opponent) {
        return opponent != player && opponent.isAlive() && !opponent.isSpectator() && !opponent.isCreative()
                && player.squaredDistanceTo(opponent) <= MAX_DISTANCE_SQUARED && !FriendUtils.isFriend(opponent);
    }

    private boolean canRespondTo(PlayerEntity opponent) {
        return !responded.contains(opponent) && isUsingChorus(opponent)
                && isOpponentNearby(opponent) && isInTrap(opponent);
    }

    private static boolean isUsingChorus(PlayerEntity player) {
        return player.isUsingItem() && player.getActiveItem().isOf(Items.CHORUS_FRUIT);
    }

    private boolean isInTrap(PlayerEntity opponent) {
        BlockPos origin = opponent.getBlockPos();
        Box body = opponent.getBoundingBox().contract(1.0E-5).offset(
                origin.getX() + 0.5 - opponent.getX(), 0, origin.getZ() + 0.5 - opponent.getZ());
        return isEnclosed(origin, body, box -> world.getBlockCollisions(opponent, box).iterator().hasNext());
    }

    static boolean isEnclosed(BlockPos origin, Box body, Predicate<Box> hasCollision) {
        if (hasCollision.test(body)) return false;

        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        open.add(origin);
        visited.add(origin);
        while (!open.isEmpty()) {
            BlockPos pos = open.removeFirst();
            int dx = pos.getX() - origin.getX();
            int dz = pos.getZ() - origin.getZ();
            Box current = body.offset(dx, 0, dz);
            if (Math.abs(dx) >= TRAP_SEARCH_RADIUS || Math.abs(dz) >= TRAP_SEARCH_RADIUS
                    || !hasCollision.test(current.stretch(0, 2, 0))) return false;

            boolean canJump = !hasCollision.test(current.stretch(0, 1, 0));
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos next = pos.offset(direction);
                if (visited.contains(next)) continue;
                Box passage = current.stretch(direction.getOffsetX(), 0, direction.getOffsetZ());
                if (!hasCollision.test(passage)) {
                    visited.add(next);
                    open.addLast(next);
                } else if (canJump && !hasCollision.test(passage.offset(0, 1, 0))) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean attemptEating() {
        if (canUse(player.getMainHandStack())) {
            use(Hand.MAIN_HAND);
            return true;
        }
        if (canUse(player.getOffHandStack())) {
            use(Hand.OFF_HAND);
            return true;
        }

        var inventory = player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            if (!canUse(inventory.getStack(slot))) continue;
            previousSlot = inventory.getSelectedSlot();
            chorusSlot = slot;
            inventory.setSelectedSlot(slot);
            use(Hand.MAIN_HAND);
            if (eatingHand == null) finishEating(false);
            return true;
        }
        return false;
    }

    private boolean canUse(ItemStack stack) {
        return stack.isOf(Items.CHORUS_FRUIT) && !player.getItemCooldownManager().isCoolingDown(stack);
    }

    private void use(Hand hand) {
        mc.interactionManager.interactItem(player, hand);
        if (!isUsingChorus(player) || player.getActiveHand() != hand) return;
        eatingHand = hand;
        eatingDeadline = player.age + player.getActiveItem().getMaxUseTime(player) + 10;
    }

    public boolean isEating(PlayerEntity entity) {
        return isState() && eatingHand != null && entity == player && mc.world == world && entity == mc.player
                && isUsingChorus(entity) && entity.getActiveHand() == eatingHand
                && (chorusSlot < 0 || player.getInventory().getSelectedSlot() == chorusSlot);
    }

    private void finishEating(boolean cancel) {
        if (player != null && player == mc.player && mc.world == world) {
            if (cancel && eatingHand != null && isUsingChorus(player) && player.getActiveHand() == eatingHand
                    && mc.interactionManager != null) {
                mc.interactionManager.stopUsingItem(player);
            }
            if (chorusSlot >= 0 && player.getInventory().getSelectedSlot() == chorusSlot) {
                player.getInventory().setSelectedSlot(previousSlot);
            }
        }
        eatingHand = null;
        chorusSlot = -1;
        previousSlot = -1;
    }

    private void updateSession() {
        if (world == mc.world && player == mc.player) return;
        finishEating(false);
        opponents.clear();
        responded.clear();
        world = mc.world;
        player = mc.player;
    }

    @Override
    public void deactivate() {
        finishEating(true);
        opponents.clear();
        responded.clear();
        world = null;
        player = null;
    }
}
