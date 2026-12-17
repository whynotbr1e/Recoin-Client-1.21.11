package wtf.wyvern.client.modules.misc;

import com.darkmagician6.eventapi.EventTarget;
import net.minecraft.client.MinecraftClient;
import wtf.wyvern.base.event.impl.EntityEvent2;
import wtf.wyvern.base.event.impl.GameEvent20;
import wtf.wyvern.client.modules.api.Category;
import wtf.wyvern.client.modules.api.Module;
import wtf.wyvern.client.modules.api.ModuleAnnotation;
import wtf.wyvern.client.modules.api.setting.BindSetting;
import wtf.wyvern.client.modules.api.setting.SliderSetting;
import wtf.wyvern.utility.neuro.NeuroModel;
import wtf.wyvern.utility.neuro.NeuroPaths;
import wtf.wyvern.utility.neuro.NeuroRecorder;
import wtf.wyvern.utility.neuro.NeuroTrainer;
import wtf.wyvern.utility.text.TextHelper1;

@ModuleAnnotation(name = "Neuro v2", category = Category.MISC, description = "Запись, обучение и загрузка модели Neuro v2")
public final class Neurov2Module extends Module {
   public static final Neurov2Module INSTANCE = new Neurov2Module();
   private final NeuroRecorder neuroRecorder = new NeuroRecorder();
   private final NeuroTrainer neuroTrainer = new NeuroTrainer();
   private final BindSetting bindSetting = new BindSetting("Запись", true);
   private final SliderSetting sliderSetting = new SliderSetting("Эпохи", 10.0F, 1.0F, 100.0F, 1.0F);
   private final BindSetting bindSetting2 = new BindSetting("Обучить", false);
   private final BindSetting bindSetting3 = new BindSetting("Загрузить модель", false);

   private Neurov2Module() {
   }

   @Override
   public void enable() {
      super.enable();
      NeuroModel.getInstance().update();
      if (this.bindSetting.isFlag()) {
         this.neuroRecorder.handleString("human");
      }
   }

   @Override
   public void disable() {
      this.neuroRecorder.update2();
      super.disable();
   }

   @EventTarget
   public void onUpdate(GameEvent20 gameEvent20) {
      if (this.bindSetting.isFlag() && !this.neuroRecorder.isFlag3()) {
         this.neuroRecorder.handleString("human");
      } else if (!this.bindSetting.isFlag() && this.neuroRecorder.isFlag3()) {
         this.neuroRecorder.update2();
      }

      if (this.bindSetting2.isFlag()) {
         this.bindSetting2.setFlag(false);
         this.update2();
      }

      if (this.bindSetting3.isFlag()) {
         this.bindSetting3.setFlag(false);
         this.update();
      }
   }

   @EventTarget
   public void onAttack(EntityEvent2 entityEvent2) {
      this.neuroRecorder.handleEntity(entityEvent2.getEntity());
   }

   private void update() {
      NeuroModel neuroModel = NeuroModel.getInstance();
      neuroModel.update();
      handleString("Neuro v2: загрузка модели запущена");
   }

   private void update2() {
      if (this.neuroTrainer.isFlag()) {
         handleString("Neuro v2: тренировка уже идёт");
      } else {
         int i = Math.max(1, Math.round(this.sliderSetting.getFloatValue()));
         boolean flag = this.neuroRecorder.isFlag3();
         if (flag) {
            this.neuroRecorder.update2();
         }

         handleString("Neuro v2: обучение запущено (" + i + " эпох)");
         this.neuroTrainer.handlePath3(NeuroPaths.getPath2(), NeuroPaths.getPath(), i, lambdaArg -> MinecraftClient.getInstance().execute(() -> {
            handleString(lambdaArg);
            boolean flag2 = lambdaArg.startsWith("Neuro v2: модель сохранена");
            boolean flag3 = lambdaArg.startsWith("Neuro v2: ошибка обучения") || lambdaArg.startsWith("Neuro v2: нет ") || lambdaArg.startsWith("Neuro v2: слишком мало");
            if (flag2) {
               NeuroModel.getInstance().update();
            }

            if ((flag2 || flag3) && flag && this.bindSetting.isFlag() && this.isEnabled()) {
               this.neuroRecorder.handleString("human");
            }
         }));
      }
   }

   private static void handleString(String text) {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient.player != null) {
         TextHelper1.handleObject3(text);
      } else {
         System.out.println("[NeuroV2] " + text);
      }
   }
}
