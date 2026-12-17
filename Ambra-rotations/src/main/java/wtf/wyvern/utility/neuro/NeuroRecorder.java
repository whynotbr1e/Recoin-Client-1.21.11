package wtf.wyvern.utility.neuro;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.client.modules.combat.AttackAuraModule;
import wtf.wyvern.utility.player.rotation.VecHelper2;
import wtf.wyvern.utility.player.rotation.VecHelper4;
import wtf.wyvern.utility.text.TextHelper1;
import wtf.wyvern.utility.wrapper.IMinecraft;

public final class NeuroRecorder implements IMinecraft {
   private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
   private static final double DOUBLE_CONST = 8.0;
   private static final float FLOAT_CONST = 120.0F;
   private final NeuroAttackLogic neuroAttackLogic = new NeuroAttackLogic();
   private NeuroCsvWriter neuroCsvWriter;
   private NeuroInputFeatures neuroInputFeatures;
   private int intValue;
   private int intValue2;
   private int intValue3;
   private int intValue4 = -1;
   private LivingEntity livingEntity;
   private boolean flag;
   private float floatValue;
   private float floatValue2;
   private boolean flag2;
   private boolean flag3;
   private long longValue;
   private String text = "human";

   public void handleString(String text) {
      if (!this.flag3) {
         this.text = text;
         this.neuroAttackLogic.update2();
         this.neuroInputFeatures = null;
         this.intValue3 = 0;
         this.intValue4 = -1;
         this.livingEntity = null;
         this.flag = false;
         this.floatValue = 0.0F;
         this.floatValue2 = 0.0F;
         this.flag2 = false;
         this.longValue = 0L;
         this.neuroCsvWriter = null;
         this.flag3 = true;
         this.handleString2("Neuro v2: запись начнётся при появлении цели");
      }
   }

   public void update2() {
      if (this.flag3) {
         this.flag3 = false;
         this.neuroInputFeatures = null;
         if (this.neuroCsvWriter != null) {
            Path path = this.neuroCsvWriter.getPath();
            long l = this.neuroCsvWriter.getLongValue();
            this.neuroCsvWriter.close();
            this.neuroCsvWriter = null;
            this.handleString2("Neuro v2: записано " + this.longValue + " сэмплов в " + path + (l > 0L ? " (потеряно " + l + ")" : ""));
         } else {
            this.handleString2("Neuro v2: сэмплов нет, файл не создан");
         }

         this.neuroAttackLogic.update2();
      }
   }

   public boolean isFlag3() {
      return this.flag3;
   }

   public void update() {
      if (this.flag3 && af.player != null && af.world != null) {
         this.neuroAttackLogic.update3();
         LivingEntity livingEntity = this.getLivingEntity();
         if (livingEntity == null) {
            this.neuroInputFeatures = null;
            this.intValue4 = -1;
            this.neuroAttackLogic.update();
         } else {
            if (livingEntity.getId() != this.intValue4) {
               this.intValue4 = livingEntity.getId();
               this.intValue3++;
            }

            NeuroInputFeatures neuroInputFeatures = this.neuroAttackLogic.computeNeuroInputFeatures(livingEntity);
            if (this.neuroInputFeatures != null) {
               float f = MathHelper.wrapDegrees(af.player.getYaw() - this.neuroInputFeatures.getB1().getFloatValue());
               float f2 = af.player.getPitch() - this.neuroInputFeatures.getB1().getFloatValue2();
               NeuroOutputLabels neuroOutputLabels = new NeuroOutputLabels(f, f2, this.flag ? 1.0F : 0.0F, this.floatValue, this.floatValue2, this.flag2 ? 1.0F : 0.0F);
               if (this.neuroCsvWriter == null && !this.check()) {
                  return;
               }

               this.neuroCsvWriter
                  .handleNeuroSessionInfo(
                     new NeuroSessionInfo(this.neuroInputFeatures, neuroOutputLabels, this.neuroAttackLogic.getLongValue(), this.intValue2, this.intValue, this.getString2())
                  );
               this.longValue++;
               this.flag = false;
               this.floatValue = 0.0F;
               this.floatValue2 = 0.0F;
               this.flag2 = false;
            }

            this.neuroInputFeatures = neuroInputFeatures;
            this.intValue = livingEntity.getId();
            this.intValue2 = this.intValue3;
         }
      }
   }

   public void handleEntity(Entity entity) {
      if (this.flag3 && af.player != null && entity instanceof LivingEntity livingEntity) {
         this.neuroAttackLogic.handleLivingEntity(livingEntity);
         this.livingEntity = livingEntity;
         if (livingEntity.getId() == this.intValue) {
            this.flag = true;
            VecHelper2 vecHelper2 = new VecHelper2(af.player.getYaw(), af.player.getPitch());
            VecHelper1.a a = VecHelper1.computeA(livingEntity, af.player.getEyePos(), vecHelper2);
            this.floatValue = a.getFloatValue();
            this.floatValue2 = a.getFloatValue2();
            this.flag2 = a.isFlag();
            this.neuroAttackLogic.handleBoolean(a.isFlag());
         }
      }
   }

   public long getLongValue() {
      return this.longValue;
   }

   private boolean check() {
      try {
         Path path = NeuroPaths.getPath2();
         String text = LocalDateTime.now().format(DATE_TIME_FORMATTER) + "_" + computeString(this.getString());
         String text2 = "session_id="
            + text
            + "; server="
            + this.getString()
            + "; sensitivity="
            + af.options.getMouseSensitivity().getValue()
            + "; fov="
            + af.options.getFov().getValue()
            + "; version=Ambra Dlc; source="
            + this.text;
         this.neuroCsvWriter = NeuroCsvWriter.computeNeuroCsvWriter(path, text, text2);
         this.handleString2("Neuro v2: запись в " + this.neuroCsvWriter.getPath());
         return true;
      } catch (IOException ex) {
         this.handleString2("Neuro v2: не удалось открыть датасет: " + ex.getMessage());
         ex.printStackTrace();
         this.flag3 = false;
         return false;
      }
   }

   private void handleString2(String text) {
      if (af.player != null) {
         TextHelper1.handleObject3(text);
      } else {
         System.out.println("[NeuroV2] " + text);
      }
   }

   private String getString2() {
      return AttackAuraModule.INSTANCE.isEnabled() && AttackAuraModule.INSTANCE.modeSetting.checkString("Neuro v2") ? "policy" : this.text;
   }

   private LivingEntity getLivingEntity() {
      if (af.targetedEntity instanceof LivingEntity livingEntity && this.checkLivingEntity2(livingEntity)) {
         return livingEntity;
      } else {
         if (this.livingEntity != null && this.checkLivingEntity2(this.livingEntity) && this.checkLivingEntity(this.livingEntity)) {
            return this.livingEntity;
         }

         LivingEntity livingEntity2 = null;
         double d = Double.MAX_VALUE;
         float f = af.player.getYaw();
         float f2 = af.player.getPitch();

         for (Entity entity : af.world.getEntities()) {
            if (entity instanceof LivingEntity livingEntity3 && this.checkLivingEntity2(livingEntity3) && this.checkLivingEntity(livingEntity3)) {
               VecHelper2 vecHelper2 = VecHelper4.computeVecHelper22(livingEntity3.getBoundingBox().getCenter().subtract(af.player.getEyePos()));
               double d2 = Math.abs(MathHelper.wrapDegrees(vecHelper2.getFloatValue() - f)) + Math.abs(vecHelper2.getFloatValue22() - f2);
               if (d2 < d) {
                  d = d2;
                  livingEntity2 = livingEntity3;
               }
            }
         }

         return livingEntity2;
      }
   }

   private boolean checkLivingEntity2(LivingEntity livingEntity) {
      if (livingEntity == af.player || livingEntity.isRemoved() || !livingEntity.isAlive()) {
         return false;
      }

      if (livingEntity instanceof ArmorStandEntity) {
         return false;
      }

      if (livingEntity.getWorld() != af.world) {
         return false;
      }

      double d = af.player.getEyePos().distanceTo(livingEntity.getBoundingBox().getCenter());
      return d <= 8.0;
   }

   private boolean checkLivingEntity(LivingEntity livingEntity) {
      Vec3d vec3d = livingEntity.getBoundingBox().getCenter().subtract(af.player.getEyePos());
      if (vec3d.lengthSquared() < 1.0E-6) {
         return true;
      }

      double d = vec3d.normalize().dotProduct(af.player.getRotationVector());
      return d >= Math.cos(Math.toRadians(60.0));
   }

   private String getString() {
      return af.getCurrentServerEntry() != null && af.getCurrentServerEntry().address != null ? af.getCurrentServerEntry().address : "singleplayer";
   }

   private static String computeString(String text) {
      return text.replaceAll("[^a-zA-Z0-9._-]", "_");
   }
}
