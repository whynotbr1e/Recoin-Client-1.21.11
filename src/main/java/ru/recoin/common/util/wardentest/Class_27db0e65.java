package ru.recoin.common.util.wardentest;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Box;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.features.draggables.HudStyle;

public final class Class_27db0e65 {
   public Set<Box> 字惎 = new LinkedHashSet<>();
   public Class_214346eb 字惏 = new Class_214346eb();
   public ClientWorld 字惐;
   public int 字惑 = -1;

   public void 方属() {
      this.字惎.clear();
      this.字惐 = null;
      this.字惑 = -1;
   }

   public void 方屠(MinecraftClient var1) {
      if (this.字惐 != var1.world) {
         this.方属();
         this.字惐 = var1.world;
      }

      int var2 = Class_3a810343.方徺();
      if (this.字惑 != var2 || this.字惏.方怄(250L)) {
         this.字惏.方怈();
         this.字惑 = var2;
         this.字惎.clear();
         Class_d214f2c6.方徶(
            this.字惐, Class_3a810343.方德(this.字惐), var1.gameRenderer.getCamera().getCameraPos(), (var1x, var2x) -> this.字惎.add(Class_d214f2c6.方徱(this.字惐, var1x))
         );
      }
   }

   public void 方屟() {
      if (this.字惐 == MinecraftClient.getInstance().world) {
         int var2 = HudStyle.accent() | 0xFF000000;
         for (Box var4 : this.字惎) {
            Render3DUtil.drawBox(null, var4, var2, 1.5F, true, true, false, 0.1F);
         }
      }
   }
}
