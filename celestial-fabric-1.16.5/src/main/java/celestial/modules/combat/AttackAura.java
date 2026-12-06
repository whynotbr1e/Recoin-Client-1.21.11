package celestial.modules.combat;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.Render3D;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;

public final class AttackAura extends Module {
    public final Setting.Mode rotationMode = add(new Setting.Mode("Ротация", "Funtime", "Funtime", "Matrix", "Snap", "SpookyTime", "Legit"));
    public final Setting.Mode sortMode = add(new Setting.Mode("Сортировка", "Умная", "Умная", "По дистанции", "По здоровью"));
    public final Setting.Bool silentRotation = add(new Setting.Bool("Незаметная ротация", true));
    public final Setting.Number attackRange = add(new Setting.Number("Дистанция удара", 3.0, 2.5, 6.0, 0.1));
    public final Setting.Number trackRange = add(new Setting.Number("Дистанция наводки", 4.2, 3.0, 8.0, 0.1));
    public final Setting.Multi targets = add(new Setting.Multi("Цели", "Игроки", "Мобы", "Животные", "Невидимые", "Друзья").enable("Игроки", "Мобы"));
    public final Setting.Bool onlyCrits = add(new Setting.Bool("Только криты", true));
    public final Setting.Bool spaceOnly = add(new Setting.Bool("Только с пробелом", false));
    public final Setting.Bool stopOnUse = add(new Setting.Bool("Останавливать при еде", true));
    public final Setting.Bool stopOnScreen = add(new Setting.Bool("Останавливать в меню", true));
    public final Setting.Bool throughWalls = add(new Setting.Bool("Бить через стены", false));
    public final Setting.Bool breakShield = add(new Setting.Bool("Ломать щит", true));
    public final Setting.Bool targetEsp = add(new Setting.Bool("Таргет ESP", true));

    public LivingEntity currentTarget;
    private float serverYaw;
    private float serverPitch;
    private boolean rotating;

    public AttackAura() {
        super("Attack Aura", "Автоматически бьет окружающих вас существ", Category.COMBAT);
    }

    @Override
    protected void onEnable() {
        if (mc.player != null) {
            serverYaw = mc.player.yaw;
            serverPitch = mc.player.pitch;
        }
        currentTarget = null;
        rotating = false;
    }

    @Override
    protected void onDisable() {
        currentTarget = null;
        rotating = false;
    }

    @Override
    public String getSuffix() {
        return rotationMode.get();
    }

    @EventTarget
    public void onTick(Events.Tick event) {
        if (nullCheck() || mc.interactionManager == null) {
            currentTarget = null;
            rotating = false;
            return;
        }
        if (mc.player.isSpectator() || mc.player.isDead()
                || (stopOnUse.is() && mc.player.isUsingItem())
                || (stopOnScreen.is() && mc.currentScreen != null)) {
            currentTarget = null;
            rotating = false;
            return;
        }

        currentTarget = findTarget();
        if (currentTarget == null) {
            rotating = false;
            return;
        }

        Vec3d eyes = mc.player.getCameraPosVec(1.0f);
        Box box = currentTarget.getBoundingBox();
        Vec3d aim = aimPoint(eyes, box);
        Vec3d delta = aim.subtract(eyes);
        float targetYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90f;
        float targetPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));

        double distSq = distanceSquared(eyes, box);
        boolean inAttackRange = distSq <= attackRange.getDouble() * attackRange.getDouble();
        boolean ready = inAttackRange && mc.player.getAttackCooldownProgress(0.5f) >= 0.93f && canCrit();

        float baseYaw = silentRotation.is() ? serverYaw : mc.player.yaw;
        float basePitch = silentRotation.is() ? serverPitch : mc.player.pitch;
        double phase = mc.player.age * 0.47;

        float nextYaw = baseYaw;
        float nextPitch = basePitch;

        String mode = rotationMode.get();
        if ("Snap".equals(mode)) {
            if (!ready) {
                rotating = false;
                return;
            }
            nextYaw = targetYaw;
            nextPitch = targetPitch;
        } else if ("Matrix".equals(mode)) {
            nextYaw = approach(baseYaw, targetYaw + (float) (Math.sin(phase) * 0.35), 50f);
            nextPitch = approach(basePitch, targetPitch + (float) (Math.cos(phase) * 0.22), 24f);
        } else if ("SpookyTime".equals(mode)) {
            nextYaw = approach(baseYaw, targetYaw, ready ? 62f : 34f);
            boolean intersects = hits(box, eyes, nextYaw, basePitch);
            nextPitch = intersects ? approach(basePitch, targetPitch, 2f) : approach(basePitch, targetPitch, 18f);
        } else if ("Legit".equals(mode)) {
            nextYaw = approach(baseYaw, targetYaw, 22f);
            nextPitch = approach(basePitch, targetPitch, 14f);
        } else {
            // Funtime
            nextYaw = approach(baseYaw, targetYaw + (float) (Math.sin(phase) * 0.55), ready ? 54f : 26f);
            nextPitch = approach(basePitch, targetPitch + (float) (Math.sin(phase * 0.71) * 0.32), ready ? 28f : 13f);
        }

        serverYaw = baseYaw + MathHelper.wrapDegrees(nextYaw - baseYaw);
        serverPitch = MathHelper.clamp(nextPitch, -90f, 90f);
        rotating = true;

        if (!silentRotation.is()) {
            mc.player.yaw = serverYaw;
            mc.player.pitch = serverPitch;
        }

        if (ready && hits(box, eyes, serverYaw, serverPitch)) {
            performAttack(currentTarget);
        }
    }

    @EventTarget
    public void onMotion(Events.Motion event) {
        if (event.pre && rotating && silentRotation.is() && currentTarget != null) {
            event.yaw = serverYaw;
            event.pitch = serverPitch;
        }
    }

    @EventTarget
    public void onRender3D(Events.Render3D event) {
        if (!targetEsp.is() || currentTarget == null || nullCheck()) return;
        double t = (System.currentTimeMillis() % 1800L) / 1800.0;
        double heightOffset = (0.5 + 0.5 * Math.sin(t * Math.PI * 2.0)) * currentTarget.getHeight();
        Vec3d pos = new Vec3d(
                MathHelper.lerp(event.tickDelta, currentTarget.prevX, currentTarget.getX()),
                MathHelper.lerp(event.tickDelta, currentTarget.prevY, currentTarget.getY()) + heightOffset,
                MathHelper.lerp(event.tickDelta, currentTarget.prevZ, currentTarget.getZ())
        );
        int col = CelestialClient.INSTANCE.themeManager.accent(0);
        Render3D.drawCircle3D(event.matrices, pos, currentTarget.getWidth() * 0.85f, 36, ColorHelper.withAlpha(col, 220), 2.0f);
    }

    private void performAttack(LivingEntity target) {
        if (mc.player == null || mc.interactionManager == null) return;
        boolean wasSprinting = mc.player.isSprinting();
        if (onlyCrits.is() && wasSprinting && mc.player.fallDistance > 0f && !mc.player.isOnGround()) {
            if (mc.getNetworkHandler() != null) {
                mc.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            }
        }

        int prevSlot = mc.player.inventory.selectedSlot;
        boolean swappedForShield = false;
        if (breakShield.is() && target instanceof PlayerEntity && ((PlayerEntity) target).isBlocking()) {
            int axeSlot = findAxeSlot();
            if (axeSlot != -1 && axeSlot != prevSlot && mc.getNetworkHandler() != null) {
                mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(axeSlot));
                swappedForShield = true;
            }
        }

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);

        if (swappedForShield && mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(prevSlot));
        }
    }

    private int findAxeSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.inventory.getStack(i);
            if (st.getItem() instanceof AxeItem) return i;
        }
        return -1;
    }

    private boolean canCrit() {
        if (!onlyCrits.is()) return true;
        if (spaceOnly.is() && !mc.options.keyJump.isPressed()) return true;
        if (mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing()
                || mc.player.hasVehicle() || mc.player.abilities.flying) return true;
        return !mc.player.isOnGround() && mc.player.fallDistance > 0.05f;
    }

    private LivingEntity findTarget() {
        double maxDist = Math.max(attackRange.getDouble(), trackRange.getDouble());
        Vec3d eyes = mc.player.getCameraPosVec(1.0f);
        Comparator<LivingEntity> cmp;
        if (sortMode.is("По здоровью")) {
            cmp = Comparator.comparingDouble(LivingEntity::getHealth);
        } else if (sortMode.is("По дистанции")) {
            cmp = Comparator.comparingDouble(e -> distanceSquared(eyes, e.getBoundingBox()));
        } else {
            cmp = Comparator.comparingDouble(e -> distanceSquared(eyes, e.getBoundingBox()) + e.getHealth() * 0.25);
        }
        return mc.world.getEntitiesByClass(LivingEntity.class, mc.player.getBoundingBox().expand(maxDist), this::isValidTarget)
                .stream()
                .filter(e -> distanceSquared(eyes, e.getBoundingBox()) <= maxDist * maxDist)
                .min(cmp)
                .orElse(null);
    }

    private boolean isValidTarget(LivingEntity e) {
        if (e == mc.player || !e.isAlive() || e.isDead()) return false;
        if (!targets.is("Невидимые") && e.isInvisible()) return false;
        if (!throughWalls.is() && !mc.player.canSee(e)) return false;
        if (e instanceof PlayerEntity) {
            if (e.isSpectator()) return false;
            if (!targets.is("Игроки")) return false;
            if (!targets.is("Друзья") && CelestialClient.INSTANCE.friendManager.isFriend(e.getEntityName())) return false;
            AntiBot antiBot = CelestialClient.INSTANCE.moduleManager.get(AntiBot.class);
            if (antiBot != null && antiBot.isEnabled() && antiBot.isBot((PlayerEntity) e)) return false;
            return true;
        }
        if (e instanceof HostileEntity) return targets.is("Мобы");
        if (e instanceof AnimalEntity) return targets.is("Животные");
        return false;
    }

    private Vec3d aimPoint(Vec3d eyes, Box box) {
        Vec3d center = box.getCenter();
        if (!rotationMode.is("SpookyTime")) return center;
        Vec3d best = center;
        double bestScore = Double.POSITIVE_INFINITY;
        for (double frac : new double[]{0.28, 0.45, 0.62, 0.78}) {
            Vec3d cand = new Vec3d(center.x, box.minY + (box.maxY - box.minY) * frac, center.z);
            Vec3d d = cand.subtract(eyes);
            double pitch = -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            double score = Math.abs(pitch - serverPitch);
            if (score < bestScore) {
                bestScore = score;
                best = cand;
            }
        }
        return best;
    }

    private boolean hits(Box box, Vec3d eye, float yaw, float pitch) {
        return box.contains(eye) || box.raycast(eye, eye.add(Vec3d.fromPolar(pitch, yaw).multiply(attackRange.getDouble() + 0.3))).isPresent();
    }

    private static float approach(float cur, float target, float maxStep) {
        return cur + MathHelper.clamp(MathHelper.wrapDegrees(target - cur), -maxStep, maxStep);
    }

    private static double distanceSquared(Vec3d p, Box b) {
        double x = p.x - MathHelper.clamp(p.x, b.minX, b.maxX);
        double y = p.y - MathHelper.clamp(p.y, b.minY, b.maxY);
        double z = p.z - MathHelper.clamp(p.z, b.minZ, b.maxZ);
        return x * x + y * y + z * z;
    }
}
