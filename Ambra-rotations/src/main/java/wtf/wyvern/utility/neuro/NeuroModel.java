package wtf.wyvern.utility.neuro;

import com.darkmagician6.eventapi.EventManager;
import com.darkmagician6.eventapi.EventTarget;
import java.nio.file.Path;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import wtf.wyvern.base.event.impl.EntityEvent2;
import wtf.wyvern.utility.player.rotation.VecHelper2;
import wtf.wyvern.utility.wrapper.IMinecraft;

public final class NeuroModel implements IMinecraft {
   private static final NeuroModel INSTANCE = new NeuroModel();
   private final NeuroAttackLogic neuroAttackLogic = new NeuroAttackLogic();
   private volatile NeuroPredictorImpl neuroPredictorImpl = new NeuroPredictorImpl();
   private volatile boolean flag;
   private volatile boolean flag2;
   private long longValue = Long.MIN_VALUE;
   private int intValue = -1;
   private VecHelper2 vecHelper2;
   private VecHelper2 vecHelper22;

   private NeuroModel() {
      EventManager.register(this);
   }

   public static NeuroModel getInstance() {
      return INSTANCE;
   }

   public NeuroPredictor getNeuroPredictorImpl() {
      return this.neuroPredictorImpl;
   }

   public boolean check() {
      NeuroPredictorImpl neuroPredictorImpl = this.neuroPredictorImpl;
      return neuroPredictorImpl != null && neuroPredictorImpl.isFlag();
   }

   public void update5() {
      if (!this.flag && !this.flag2 && !this.check()) {
         this.flag2 = true;
         this.update4();
      }
   }

   public void update() {
      this.flag2 = true;
      this.neuroAttackLogic.update2();
      this.vecHelper22 = null;
      this.vecHelper2 = null;
      this.update4();
   }

   public void update3() {
      this.neuroAttackLogic.update2();
      NeuroPredictorImpl neuroPredictorImpl = this.neuroPredictorImpl;
      if (neuroPredictorImpl != null) {
         neuroPredictorImpl.update();
      }

      this.vecHelper2 = null;
      this.vecHelper22 = null;
      this.longValue = Long.MIN_VALUE;
      this.intValue = -1;
   }

   public VecHelper2 computeVecHelper2(LivingEntity livingEntity, VecHelper2 vecHelper2, VecHelper2 vecHelper22) {
      if (af.player == null) {
         return vecHelper2;
      }

      NeuroPredictorImpl neuroPredictorImpl = this.neuroPredictorImpl;
      if (neuroPredictorImpl == null || !neuroPredictorImpl.isFlag()) {
         this.update5();
         neuroPredictorImpl = this.neuroPredictorImpl;
         if (neuroPredictorImpl == null || !neuroPredictorImpl.isFlag()) {
            return this.computeVecHelper2(vecHelper2, vecHelper22);
         }
      }

      long l = af.player.age;
      if (l != this.longValue) {
         if (this.longValue == Long.MIN_VALUE) {
            this.neuroAttackLogic.update2();
            this.vecHelper22 = null;
         }

         this.longValue = l;
         if (livingEntity.getId() != this.intValue) {
            this.intValue = livingEntity.getId();
            neuroPredictorImpl.update();
         }

         VecHelper2 vecHelper23 = vecHelper2;
         VecHelper2 vecHelper24 = this.vecHelper22 != null ? this.vecHelper22 : vecHelper2;
         this.neuroAttackLogic.update3();
         NeuroInputFeatures neuroInputFeatures = this.neuroAttackLogic
            .computeNeuroInputFeatures(livingEntity, vecHelper23.getFloatValue(), vecHelper23.getFloatValue22(), vecHelper24.getFloatValue(), vecHelper24.getFloatValue22());
         NeuroPredictor.a a = neuroPredictorImpl.computeA(neuroInputFeatures.getFloatArray());
         float f = computeFloatValue(a.getFloatValue(), -60.0F, 60.0F);
         float f2 = computeFloatValue(a.getFloatValue2(), -60.0F, 60.0F);
         this.vecHelper2 = new VecHelper2(vecHelper23.getFloatValue() + f, MathHelper.clamp(vecHelper23.getFloatValue22() + f2, -90.0F, 90.0F));
         this.vecHelper22 = vecHelper23;
      }

      return this.vecHelper2 != null ? this.vecHelper2 : vecHelper2;
   }

   public VecHelper2 computeVecHelper2(VecHelper2 vecHelper2, VecHelper2 vecHelper22) {
      float f = MathHelper.wrapDegrees(vecHelper22.getFloatValue() - vecHelper2.getFloatValue());
      float f2 = vecHelper22.getFloatValue22() - vecHelper2.getFloatValue22();
      return new VecHelper2(
         vecHelper2.getFloatValue() + computeFloatValue(f, -4.0F, 4.0F),
         MathHelper.clamp(vecHelper2.getFloatValue22() + computeFloatValue(f2, -3.0F, 3.0F), -90.0F, 90.0F)
      );
   }

   private void update4() {
      if (!this.flag) {
         this.flag = true;
         Thread thread = new Thread(() -> {
            try {
               DjlConfig.update();
               Path path = NeuroPaths.getPath();
               NeuroPredictorImpl neuroPredictorImpl = new NeuroPredictorImpl();
               if (neuroPredictorImpl.checkPath2(path, "neuro_v2")) {
                  af.execute(() -> {
                     NeuroPredictorImpl neuroPredictorImpl2 = this.neuroPredictorImpl;
                     this.neuroPredictorImpl = neuroPredictorImpl;
                     if (neuroPredictorImpl2 != null) {
                        neuroPredictorImpl2.close();
                     }
                  });
                  System.out.println("[NeuroV2] model loaded from " + path);
               } else {
                  neuroPredictorImpl.close();
                  System.out.println("[NeuroV2] model not found in " + path);
               }
            } catch (Throwable ex) {
               ex.printStackTrace();
            } finally {
               this.flag = false;
            }
         }, "NeuroV2-ModelLoader");
         thread.setDaemon(true);
         thread.start();
      }
   }

   @EventTarget
   public void onAttack(EntityEvent2 entityEvent2) {
      this.handleEntity(entityEvent2.getEntity());
   }

   private void handleEntity(Entity entity) {
      if (entity instanceof LivingEntity livingEntity && af.player != null) {
         this.neuroAttackLogic.handleLivingEntity(livingEntity);
         VecHelper2 vecHelper2 = this.vecHelper2 != null ? this.vecHelper2 : new VecHelper2(af.player.getYaw(), af.player.getPitch());
         VecHelper1.a a = VecHelper1.computeA(livingEntity, af.player.getEyePos(), vecHelper2);
         this.neuroAttackLogic.handleBoolean(a.isFlag());
      }
   }

   private static float computeFloatValue(float f, float f2, float f3) {
      return Math.max(f2, Math.min(f3, f));
   }
}
