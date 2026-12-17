package wtf.wyvern.client.modules.combat;

import com.darkmagician6.eventapi.EventTarget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.Hand;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.PlayerListEntry;
import wtf.wyvern.Wyvern;
import wtf.wyvern.base.combat.AttackHelper;
import wtf.wyvern.base.event.impl.GameEvent10;
import wtf.wyvern.base.event.impl.GameEvent11;
import wtf.wyvern.base.event.impl.GameEvent17;
import wtf.wyvern.base.event.impl.GameEvent20;
import wtf.wyvern.base.event.impl.GameEvent8;
import wtf.wyvern.base.event.impl.InputEvent1;
import wtf.wyvern.base.event.impl.RenderEvent2;
import wtf.wyvern.base.script.ScriptManager;
import wtf.wyvern.client.modules.api.Category;
import wtf.wyvern.client.modules.api.Module;
import wtf.wyvern.client.modules.api.ModuleAnnotation;
import wtf.wyvern.client.modules.api.setting.BindSetting;
import wtf.wyvern.client.modules.api.setting.ModeSetting;
import wtf.wyvern.client.modules.api.setting.MultiModeSetting;
import wtf.wyvern.client.modules.api.setting.SliderSetting;
import wtf.wyvern.client.modules.helper.Helper2;
import wtf.wyvern.client.modules.helper.Helper3;
import wtf.wyvern.client.modules.helper.Helper4;
import wtf.wyvern.client.modules.helper.MathHelper1;
import wtf.wyvern.client.modules.helper.MathHelper2;
import wtf.wyvern.client.modules.helper.MathHelper5;
import wtf.wyvern.client.modules.helper.MathHelper6;
import wtf.wyvern.client.modules.helper.MathHelper7;
import wtf.wyvern.client.modules.helper.MathHelper8;
import wtf.wyvern.client.modules.helper.MathHelper9;
import wtf.wyvern.client.modules.helper.VecHelper1;
import wtf.wyvern.client.modules.helper.VecHelper2;
import wtf.wyvern.client.modules.helper.VecHelper4;
import wtf.wyvern.client.modules.helper.VecHelper5;
import wtf.wyvern.client.modules.helper.VecHelper7;
import wtf.wyvern.client.modules.movement.AirStuckModule;
import wtf.wyvern.client.modules.movement.AutoSprintModule;
import wtf.wyvern.utility.entity.EntityMotionUtil;
import wtf.wyvern.utility.player.ItemHelper1;
import wtf.wyvern.utility.render.CaptureRenderer;
import wtf.wyvern.utility.rotation.LookHandler;
import wtf.wyvern.utility.time.Stopwatch;
import wtf.wyvern.utility.time.VecHelper3;

@ModuleAnnotation(name = "AttackAura", category = Category.COMBAT, description = "Автоматически бьет цель")
public final class AttackAuraModule extends Module {
   public static final AttackAuraModule INSTANCE = new AttackAuraModule();
   private final MultiModeSetting multiModeSetting = MultiModeSetting.createFromString("Атаковать", List.of("Игроков", "Мобов", "Животных"));
   public final ModeSetting modeSetting = new ModeSetting("Ротация");
   private final MultiModeSetting multiModeSetting2 = MultiModeSetting.createFromString("Приоритет", List.of("Здоровье", "Дистанция", "Зрение"));
   private final BindSetting bindSetting = new BindSetting("Перегонять противника", true);
   private final ModeSetting modeSetting2 = new ModeSetting("Перегон по", () -> this.bindSetting.isFlag(), "По тикам", "По смещению хитбокса");
   private final ModeSetting.a a;
   private final ModeSetting.a a2;
   private final ModeSetting.a a3;
   private final ModeSetting.a a4;
   private final ModeSetting.a a5;
   private final ModeSetting.a a6;
   private final ModeSetting.a a7;
   private final ModeSetting.a a8;
   private final ModeSetting.a a9;
   private final ModeSetting.a a10;
   private final ModeSetting.a a11;
   private final ModeSetting.a a12;
   private final ModeSetting.a a13;
   private final ModeSetting.a a14;
   private final ModeSetting.a a15;
   private final MathHelper9 A = new MathHelper9();
   private final MathHelper1 B = new MathHelper1();
   private final MathHelper8 C = new MathHelper8();
   private final MathHelper6 D = new MathHelper6();
   private final MathHelper7 E = new MathHelper7();
   private final Helper2 F = new Helper2();
   private final Helper4 G = new Helper4();
   private final MathHelper2 H = new MathHelper2();
   private final VecHelper2 I = new VecHelper2();
   private final VecHelper7 J = new VecHelper7();
   private final MathHelper5 K = new MathHelper5();
   private final VecHelper1 L = new VecHelper1(false);
   private final VecHelper1 M = new VecHelper1(true);
   private final VecHelper5 N = new VecHelper5();
   private final VecHelper4 O = new VecHelper4();
   private final ModeSetting P;
   private final ModeSetting.a Q;
   private final ModeSetting.a R;
   private final ModeSetting.a S;
   private final SliderSetting T;
   private final SliderSetting U;
   private final BindSetting V;
   private final BindSetting W;
   private final BindSetting X;
   private final BindSetting Y;
   private final BindSetting Z;
   public final SliderSetting sliderSetting;
   public final BindSetting bindSetting2;
   private final BindSetting aa;
   private final BindSetting ab = new BindSetting(
      "Визуальный разворот", true, () -> this.bindSetting.isFlag() && this.modeSetting2.checkString("По смещению хитбокса")
   );
   private final BindSetting ac = new BindSetting("Визуализация предсказания", true);
   private final BindSetting ad;
   private final BindSetting ah;
   private LivingEntity ai;
   private Vec3d aj;
   private final Stopwatch ak;
   private final ScriptManager.a al;
   private int am;
   public float floatValue;
   public float floatValue2;
   private int an = 0;
   private boolean ao = false;
   private boolean ap = false;
   private int aq = 0;
   private int ar = 0;
   private Vec3d as;
   private Vec3d at = Vec3d.ZERO;
   private float au;
   private float av;
   private boolean aw;
   private boolean ax;

   private AttackAuraModule() {
      this.a = new ModeSetting.a(this.modeSetting, "Vanilla");
      this.a2 = new ModeSetting.a(this.modeSetting, "FunTime");
      this.a3 = new ModeSetting.a(this.modeSetting, "Universal (OLD)");
      this.a4 = new ModeSetting.a(this.modeSetting, "Sloth1");
      this.a5 = new ModeSetting.a(this.modeSetting, "Sloth2");
      this.a6 = new ModeSetting.a(this.modeSetting, "ReallyWorld");
      this.a7 = new ModeSetting.a(this.modeSetting, "SlimeWorld");
      this.a8 = new ModeSetting.a(this.modeSetting, "HVH");
      this.a9 = new ModeSetting.a(this.modeSetting, "HVH 2");
      this.a10 = new ModeSetting.a(this.modeSetting, "Space Time");
      this.a11 = new ModeSetting.a(this.modeSetting, "Neuro v2");
      this.a12 = new ModeSetting.a(this.modeSetting, "Arty Grief");
      this.a13 = new ModeSetting.a(this.modeSetting, "Arty Grief Fast");
      this.a14 = new ModeSetting.a(this.modeSetting, "Legit");
      this.a15 = new ModeSetting.a(this.modeSetting, "Legends Grief");
      this.P = new ModeSetting("Коррекция");
      this.Q = new ModeSetting.a(this.P, "Фокус");
      this.R = new ModeSetting.a(this.P, "Свободная").getA();
      this.S = new ModeSetting.a(this.P, "Нет");
      this.T = new SliderSetting("Дистанция", 3.0F, 0.5F, 6.0F, 0.1F, "Дистанция атаки");
      this.U = new SliderSetting("Дистанция аима", 0.1F, 0.0F, 6.0F, 0.1F);
      this.V = new BindSetting("Ломать щит", true);
      BindSetting bindSetting = this.V;
      this.W = new BindSetting("Легитно ломать", true, bindSetting::isFlag);
      this.X = new BindSetting("Проверка на наведение", false);
      this.Y = new BindSetting("Бить через стены", false);
      this.Z = new BindSetting("Двойной удар", true);
      this.sliderSetting = new SliderSetting("Насколько перегонять", 2.0F, 1.0F, 8.0F, 0.1F, () -> this.bindSetting.isFlag());
      this.bindSetting2 = new BindSetting("Только с пробелом", true);
      this.aa = new BindSetting("Визуальная ротация элитр", true);
      this.ad = new BindSetting("Удерживать одну цель", true);
      this.ah = new BindSetting("Сброс спринта", true);
      this.ai = null;
      this.ak = new Stopwatch();
      this.al = new ScriptManager.a();
      this.am = -1;
   }

   private void update2() {
      boolean flag = false;
      boolean flag2 = false;
      int i = ItemHelper1.computeIntValue(
         List.of(Items.field_8406, Items.field_8062, Items.field_8475, Items.field_8825, Items.field_8556, Items.field_22025),
         0,
         8
      );
      int i2 = ItemHelper1.computeIntValue(
         List.of(Items.field_8406, Items.field_8062, Items.field_8475, Items.field_8825, Items.field_8556, Items.field_22025),
         8,
         35
      );
      if (!this.check4()) {
         if (i != -1 && this.V.isFlag() && this.ai.isBlocking()) {
            if (this.W.isFlag()) {
               this.am = af.player.getInventory().selectedSlot;
               af.player.getInventory().selectedSlot = i;
            } else {
               af.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(i));
            }

            flag = true;
         }

         if (i == -1 && i2 != -1 && this.V.isFlag() && this.ai.isBlocking()) {
            if (this.W.isFlag()) {
               af.interactionManager.clickSlot(0, i2, 8, SlotActionType.SWAP, af.player);
               af.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(0));
               this.am = af.player.getInventory().selectedSlot;
               af.player.getInventory().selectedSlot = 8;
            } else {
               af.interactionManager.clickSlot(0, i2, 8, SlotActionType.SWAP, af.player);
               af.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(0));
               af.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(i));
            }

            flag2 = true;
         }

         af.interactionManager.attackEntity(af.player, this.ai);
         if (this.Z.isFlag()) {
            af.interactionManager.attackEntity(af.player, this.ai);
         }

         af.player.swingHand(Hand.field_5808);
         this.an = 7;
         this.update3();
         if (flag) {
            if (this.W.isFlag()) {
               Wyvern.getInstance().getScriptManager().handleA(this.al);
               this.al.computeA(GameEvent20.class, lambdaArg -> {
                  af.player.getInventory().selectedSlot = this.am;
                  this.am = -1;
                  return true;
               });
            } else {
               af.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(af.player.getInventory().selectedSlot));
            }
         }

         if (flag2) {
            if (this.W.isFlag()) {
               Wyvern.getInstance().getScriptManager().handleA(this.al);
               this.al.computeA(GameEvent20.class, lambdaArg2 -> {
                  af.player.getInventory().selectedSlot = this.am;
                  af.interactionManager.clickSlot(0, i2, 8, SlotActionType.SWAP, af.player);
                  af.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(0));
                  this.am = -1;
                  return true;
               });
            } else {
               af.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(af.player.getInventory().selectedSlot));
               af.interactionManager.clickSlot(0, i2, 8, SlotActionType.SWAP, af.player);
               af.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(0));
            }
         }
      }
   }

   @EventTarget
   public void onTick(GameEvent10 gameEvent10) {
      if (af.player != null && af.world != null) {
         if (this.ap) {
            this.aq++;
         }

         LivingEntity livingEntity = this.getLivingEntity();
         boolean flag = (this.ad.isFlag() || this.a9.check() || this.a10.check() || this.a12.check() || this.a13.check() || this.a15.check())
            && this.ai != null
            && this.checkLivingEntity(this.ai);
         if (flag) {
            this.ar = 0;
         } else if (livingEntity != null) {
            this.ai = livingEntity;
            this.ar = 0;
         } else if (this.ai != null && !this.checkLivingEntity(this.ai)) {
            if (this.ai.isAlive() && !(this.ai.getHealth() <= 0.0F)) {
               this.ar++;
               if (this.ar > (!this.a9.check() && !this.a10.check() && !this.a12.check() && !this.a13.check() && !this.a15.check() ? 5 : 12)) {
                  this.ai = null;
               }
            } else {
               this.ai = null;
               this.ar = 0;
            }
         }

         if (this.ai != null && this.check2() && this.ak.checkLong(458L) && !this.ai.isBlocking()) {
            if (this.check4()) {
               return;
            }

            af.interactionManager.attackEntity(af.player, this.ai);
            af.player.swingHand(Hand.field_5808);
            this.an = 7;
            this.update3();
            this.ak.update();
         }

         if (!this.check5()) {
            this.update4();
         }
      }
   }

   @EventTarget
   public void onTickMovement(GameEvent11 gameEvent11) {
      if (this.ai != null && this.ai.isBlocking() && this.ak.checkLong(200L)) {
         this.update2();
         this.ak.update();
      }
   }

   @EventTarget
   public void eventRotate(GameEvent8 gameEvent8) {
      if (this.ai != null) {
         Wyvern.getInstance().getModuleManager().setFloatValue(0.0F);
         Vec3d vec3d = af.player.getEyePos();
         boolean flag = this.check5();
         boolean flag2 = this.modeSetting2.checkString("По смещению хитбокса");
         boolean flag3 = flag && flag2 && this.ab.isFlag();
         boolean flag4 = flag && this.aa.isFlag() && !flag3;
         Vec3d vec3d2 = VecHelper3.computeVec3d2(this.ai, this.T.getFloatValue());
         if (flag) {
            double d = af.player.getEyePos().distanceTo(this.ai.getBoundingBox().getCenter());
            float f = this.getIntValue() / 1000.0F;
            float f2 = d > 8.0 ? 8.0F : this.sliderSetting.getFloatValue();
            float f3 = f2 + f * 2.0F;
            Vec3d vec3d3 = this.ai.getVelocity();
            Vec3d vec3d4 = af.player.getVelocity();
            double d2 = vec3d4.subtract(vec3d3).horizontalLength();
            if (d2 > 1.5) {
               f3 += (float)(d2 * 0.3);
            }

            if (this.modeSetting2.checkString("По тикам")) {
               Vec3d vec3d5 = EntityMotionUtil.computeVec3d(this.ai, this.ai.getPos(), f3);
               vec3d2 = vec3d5.add(vec3d3.x * f * 3.0, vec3d3.y * f, vec3d3.z * f * 3.0);
               this.as = vec3d2;
            } else {
               vec3d2 = this.computeVec3d(vec3d, f, f3, d);
            }
         }

         this.aj = vec3d2;
         wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2 = wtf.wyvern.utility.player.rotation.VecHelper4.computeVecHelper22(vec3d2.subtract(vec3d));
         if (flag3) {
            this.handleVec3d(vec3d2);
         } else {
            this.update();
         }

         Helper3 helper3 = null;
         if (this.a.check()) {
            helper3 = this.A;
         } else if (this.a6.check()) {
            helper3 = this.F;
         } else if (this.a7.check()) {
            helper3 = this.G;
         } else if (this.a2.check()) {
            helper3 = this.B;
         } else if (this.a3.check()) {
            helper3 = this.C;
         } else if (this.a4.check()) {
            helper3 = this.D;
         } else if (this.a5.check()) {
            helper3 = this.E;
         } else if (this.a8.check()) {
            helper3 = this.H;
         } else if (this.a9.check()) {
            helper3 = this.I;
         } else if (this.a10.check()) {
            helper3 = this.J;
         } else if (this.a11.check()) {
            helper3 = this.K;
         } else if (this.a12.check()) {
            helper3 = this.L;
         } else if (this.a13.check()) {
            helper3 = this.M;
         } else if (this.a14.check()) {
            helper3 = this.N;
         } else if (this.a15.check()) {
            helper3 = this.O;
         }

         if (helper3 != null) {
            helper3.setFloatValue(this.floatValue);
            helper3.setFloatValue2(this.floatValue2);
            if (helper3 instanceof MathHelper1) {
               ((MathHelper1)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof Helper2) {
               ((Helper2)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof MathHelper8) {
               ((MathHelper8)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof MathHelper6) {
               ((MathHelper6)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof MathHelper7) {
               ((MathHelper7)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof VecHelper2) {
               ((VecHelper2)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof VecHelper7) {
               ((VecHelper7)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof MathHelper5) {
               ((MathHelper5)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof VecHelper1) {
               ((VecHelper1)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof VecHelper5) {
               ((VecHelper5)helper3).handleLivingEntity(this.ai, vecHelper2, flag4);
            } else if (helper3 instanceof VecHelper4) {
               ((VecHelper4)helper3).handleLivingEntity(this.ai, vecHelper2, af.player.distanceTo(this.ai), this.sliderSetting.getFloatValue(), flag4);
            } else {
               helper3.handleVecHelper2(vecHelper2, flag4);
            }

            this.floatValue = helper3.getFloatValue();
            this.floatValue2 = helper3.getFloatValue2();
         }
      } else {
         this.update4();
      }
   }

   private boolean check() {
      return af.player != null && af.player.isGliding() && this.ai != null && this.ai instanceof PlayerEntity && this.ai.isGliding();
   }

   private boolean check5() {
      return this.isEnabled() && this.bindSetting.isFlag() && this.check();
   }

   private void update() {
      this.aw = false;
      if (this.ax) {
         LookHandler.handleBoolean(false);
         this.ax = false;
      }
   }

   private void update4() {
      this.aj = null;
      this.as = null;
      this.at = Vec3d.ZERO;
      this.update();
   }

   private Vec3d computeVec3d(Vec3d vec3d, float f, float f2, double d) {
      Vec3d vec3d2 = this.ai.getVelocity();
      Vec3d vec3d3 = af.player.getVelocity();
      Vec3d vec3d4 = vec3d2.subtract(vec3d3);
      this.at = this.at.multiply(0.55).add(vec3d2.multiply(0.45));
      double d2 = this.at.horizontalLength();
      double d3 = vec3d4.horizontalLength();
      Vec3d vec3d5;
      if (d2 >= 0.05) {
         vec3d5 = new Vec3d(this.at.x, this.at.y * 0.42, this.at.z).normalize();
      } else {
         vec3d5 = Vec3d.fromPolar(this.ai.getPitch() * 0.35F, this.ai.getYaw()).normalize();
      }

      double d4 = MathHelper.clamp(d / Math.max(d3 + d2, 0.75), 0.35, 2.5);
      double d5 = f * Math.min(d2 * 4.5 + d3 * 1.15, 5.5);
      double d6 = this.sliderSetting.getFloatValue() * (0.92 + Math.min(d / 14.0, 0.65));
      double d7 = MathHelper.clamp(d6 + d5 + d3 * 0.42 + f2 * 0.18, 1.25, 10.0);
      Vec3d vec3d6 = vec3d5.multiply(d7);
      vec3d6 = vec3d6.add(vec3d4.multiply(d4 * (0.85 + f * 1.35)));
      double d8 = Math.max(d * 0.58, 2.0);
      if (vec3d6.length() > d8) {
         vec3d6 = vec3d6.normalize().multiply(d8);
      }

      Vec3d vec3d7 = this.ai.getBoundingBox().getCenter().add(vec3d6);
      if (this.as == null) {
         this.as = vec3d7;
      } else {
         double d9 = MathHelper.clamp(0.18 + d2 * 0.14 + d3 * 0.06, 0.18, 0.55);
         this.as = new Vec3d(
            MathHelper.lerp(d9, this.as.x, vec3d7.x),
            MathHelper.lerp(d9, this.as.y, vec3d7.y),
            MathHelper.lerp(d9, this.as.z, vec3d7.z)
         );
      }

      return this.as;
   }

   private void handleVec3d(Vec3d vec3d) {
      if (af.player != null) {
         wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2 = wtf.wyvern.utility.player.rotation.VecHelper4.computeVecHelper22(
            vec3d.subtract(af.player.getEyePos())
         );
         if (!this.aw) {
            this.au = af.gameRenderer.getCamera().getYaw();
            this.av = af.gameRenderer.getCamera().getPitch();
            this.aw = true;
         }

         float f = MathHelper.wrapDegrees(vecHelper2.getFloatValue() - this.au);
         float f2 = vecHelper2.getFloatValue22() - this.av;
         float f3 = 28.0F;
         f = MathHelper.clamp(f, -f3, f3);
         f2 = MathHelper.clamp(f2, -f3 * 0.65F, f3 * 0.65F);
         this.au = MathHelper.wrapDegrees(this.au + f);
         this.av = MathHelper.clamp(this.av + f2, -90.0F, 90.0F);
         LookHandler.handleBoolean(true);
         LookHandler.handleFloat2(this.au);
         LookHandler.handleFloat(this.av);
         this.ax = true;
         float f4 = MathHelper.wrapDegrees(this.au + 180.0F);
         af.player.bodyYaw = f4;
         af.player.headYaw = f4;
         af.player.prevBodyYaw = f4;
         af.player.prevHeadYaw = f4;
      }
   }

   @EventTarget
   private void onCameraRotation(GameEvent17 gameEvent17) {
      if (this.isEnabled() && this.check5()) {
         if (this.modeSetting2.checkString("По смещению хитбокса") && this.ab.isFlag()) {
            LookHandler.handleBoolean(true);
            gameEvent17.setFloatValue(this.au);
            gameEvent17.setFloatValue2(this.av);
         }
      }
   }

   private int getIntValue() {
      if (af.getNetworkHandler() != null && af.player != null) {
         PlayerListEntry playerListEntry = af.getNetworkHandler().getPlayerListEntry(af.player.getUuid());
         if (playerListEntry != null) {
            return playerListEntry.getLatency();
         }
      }

      return 50;
   }

   private boolean check2() {
      if (af.player.getAttackCooldownProgress(0.5F) < 0.9F) {
         return false;
      }

      if (!AttackHelper.check3()) {
         return false;
      }

      if (this.bindSetting2.isFlag() && af.player.isOnGround()) {
         af.player.jump();
         return false;
      }

      if (AirStuckModule.airStuckModule.isEnabled() && AirStuckModule.airStuckModule.flag2) {
         double d = af.player.getEyePos().distanceTo(this.ai.getBoundingBox().getCenter());
         if (d > 6.0) {
            return false;
         }
      } else if (this.ai instanceof PlayerEntity && this.bindSetting.isFlag() && af.player.isGliding() && this.ai.isGliding()) {
         float f = this.getIntValue() / 1000.0F;
         double d2 = Math.min(f * af.player.getVelocity().length() * 2.5, 2.0);
         double d3 = this.T.getFloatValue() + d2;
         double d4 = af.player.getEyePos().distanceTo(this.aj != null ? this.aj : this.ai.getBoundingBox().getCenter());
         double d5 = af.player.getEyePos().distanceTo(this.ai.getBoundingBox().getCenter());
         if (d4 > d3 && d5 > d3) {
            return false;
         }
      } else if ((!af.player.isGliding() || !this.ai.isGliding())
         && af.player.getEyePos().distanceTo(VecHelper3.computeVec3d(this.ai, this.T.getFloatValue())) > this.T.getFloatValue()) {
         return false;
      }

      return this.X.isFlag() && !this.Y.isFlag()
         ? wtf.wyvern.utility.player.VecHelper3.checkVec3d(af.player.getRotationVector(), this.T.getFloatValue(), this.ai.getBoundingBox()) || af.targetedEntity != null
         : true;
   }

   private LivingEntity getLivingEntity() {
      ArrayList arrayList = new ArrayList();

      for (PlayerEntity playerEntity : af.world.getPlayers()) {
         if (playerEntity instanceof LivingEntity) {
            PlayerEntity playerEntity2 = playerEntity;
            if (this.checkLivingEntity(playerEntity2)) {
               arrayList.add(playerEntity2);
            }
         }
      }

      try {
         for (Entity entity : af.world.getEntities()) {
            if (entity instanceof LivingEntity livingEntity && !(entity instanceof PlayerEntity) && this.checkLivingEntity(livingEntity)) {
               arrayList.add(livingEntity);
            }
         }
      } catch (Exception ex) {
      }

      if (!arrayList.isEmpty() && this.isEnabled()) {
         arrayList.sort(
            Comparator.comparingDouble(
               lambdaArg -> {
                  double d = 0.0;
                  if (this.multiModeSetting2.checkString("Здоровье")) {
                     d += lambdaArg.getHealth();
                  }

                  if (this.multiModeSetting2.checkString("Дистанция")) {
                     d += af.player.squaredDistanceTo(lambdaArg) * 0.1;
                  }

                  if (this.multiModeSetting2.checkString("Зрение")) {
                     wtf.wyvern.utility.player.rotation.VecHelper2 vecHelper2 = wtf.wyvern.utility.player.rotation.VecHelper2.createFromVec3d(
                        lambdaArg.getBoundingBox().getCenter()
                     );
                     double d2 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - af.player.getYaw()));
                     double d3 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue22() - af.player.getPitch()));
                     d += (d2 + d3) * 0.5;
                  }

                  return d;
               }
            )
         );
         return (LivingEntity)arrayList.get(0);
      } else {
         return null;
      }
   }

   public boolean checkLivingEntity(LivingEntity livingEntity) {
      if (livingEntity == af.player) {
         return false;
      }

      if (!livingEntity.isAlive() || livingEntity.getHealth() <= 0.0F) {
         return false;
      }

      if (af.player.isAlive() && !(af.player.getHealth() <= 0.0F)) {
         if (livingEntity instanceof PlayerEntity playerEntity) {
            if (!this.multiModeSetting.checkString("Игроков")) {
               return false;
            }

            if (Wyvern.getInstance().getFriendManager().checkString2(livingEntity.getName().getString())) {
               return false;
            }

            if (AntiBotModule.INSTANCE.checkPlayerEntity2(playerEntity)) {
               return false;
            }
         }

         if (!(livingEntity instanceof PassiveEntity) && !(livingEntity instanceof FishEntity)
            || this.multiModeSetting.checkString("Животных") && !Wyvern.getInstance().getServerHandler().check7()) {
            if (!(livingEntity instanceof HostileEntity) && !(livingEntity instanceof AmbientEntity)
               || this.multiModeSetting.checkString("Мобов") && !Wyvern.getInstance().getServerHandler().check7()) {
               return af.player.getEyePos().distanceTo(VecHelper3.computeVec3d(livingEntity, this.T.getFloatValue() + this.U.getFloatValue()))
                     > (af.player.isGliding() ? 20.0F : this.T.getFloatValue() + this.U.getFloatValue())
                  ? false
                  : !(livingEntity instanceof ArmorStandEntity);
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @EventTarget
   public void onRender3D(RenderEvent2 renderEvent2) {
      if (af.player != null && af.world != null && this.ai != null) {
         int i = Wyvern.getInstance().getThemeManager().getTheme().getBottom7().getIntValue5();
         if (this.check5() && this.ac.isFlag() && this.aj != null) {
            Box box = new Box(
               this.aj.x - 0.3,
               this.aj.y - 0.3,
               this.aj.z - 0.3,
               this.aj.x + 0.3,
               this.aj.y + 0.3,
               this.aj.z + 0.3
            );
            CaptureRenderer.handleBox(box, i, 1.0F);
         }
      }
   }

   @EventTarget
   private void onMoveInput(InputEvent1 inputEvent1) {
      if (this.ao) {
         inputEvent1.setFloatValue(0.0F);
         inputEvent1.setFloatValue2(0.0F);
         this.ao = false;
         this.ap = true;
         this.aq = 0;
         af.player.setSprinting(false);
      } else {
         if (!this.S.check() && this.ai != null) {
            if (this.Q.check()) {
               wtf.wyvern.utility.player.VecHelper1.handleInputEvent1(inputEvent1, af.player.getYaw());
            } else {
               wtf.wyvern.utility.player.VecHelper1.handleInputEvent1(inputEvent1);
            }
         }
      }
   }

   private boolean check4() {
      if (!this.ah.isFlag() || !af.player.isSprinting() || this.check3()) {
         return false;
      }

      if (this.ap) {
         return this.aq < 1;
      }

      this.ao = true;
      AutoSprintModule.handleInt(2);
      return true;
   }

   private boolean check3() {
      return af.player != null && (af.player.isTouchingWater() || af.player.isSubmergedInWater()) && AutoSprintModule.INSTANCE.check();
   }

   private void update3() {
      this.ao = false;
      this.ap = false;
      this.aq = 0;
   }

   public LivingEntity getLivingEntity2() {
      return this.isEnabled() ? this.ai : null;
   }

   @Override
   public void enable() {
      this.ai = null;
      this.aj = null;
      this.as = null;
      this.at = Vec3d.ZERO;
      this.aw = false;
      this.I.update();
      this.J.update();
      this.L.update();
      this.M.update();
      this.N.update();
      this.O.update();
      this.update3();
      super.enable();
   }

   @Override
   public void disable() {
      Wyvern.getInstance().getModuleManager().setFloatValue(0.0F);
      this.I.update();
      this.J.update();
      this.L.update();
      this.M.update();
      this.N.update();
      this.O.update();
      this.update4();
      this.update3();
      super.disable();
   }
}
