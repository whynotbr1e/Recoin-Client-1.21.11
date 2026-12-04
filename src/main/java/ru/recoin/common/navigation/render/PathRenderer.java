package ru.recoin.common.navigation.render;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.PathCurve;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.selection.SelectionManager;
import ru.recoin.common.navigation.tasks.ElytraGotoTask;
import ru.recoin.common.navigation.tasks.NavTask;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.implement.events.render.DrawEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class PathRenderer {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private boolean enabled = true;

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   @EventHandler
   public void onDisplay(DrawEvent event) {
      if (this.enabled && this.mc.player != null && this.mc.world != null) {
         DrawContext graphics = event.getDrawContext();
         if (graphics != null) {
            List<PathRenderer.QuadVertex> vertices = new ArrayList<>();
            Baritone baritone = Baritone.INSTANCE;
            if (baritone != null && baritone.isState() && baritone.renderPath.isValue()) {
               NavTask currentTask = NavigationManager.getInstance().getCurrentTask();
               boolean isElytraTask = currentTask instanceof ElytraGotoTask elytra && !elytra.isFinished();
               List<PathNode> path = NavigationManager.getInstance().getCurrentPath();
               SelectionManager sel = SelectionManager.getInstance();
               boolean hasPath = path != null && !path.isEmpty();
               boolean hasSelection = sel != null && (sel.hasSelection() || sel.hasPos1() || sel.hasPos2());
               int accent = ColorUtil.getClientColor() | 0xFF000000;
               if (hasSelection) {
                  this.renderSelection(vertices, sel, accent);
               }

               if (isElytraTask) {
                  this.renderElytraPath(vertices, (ElytraGotoTask)currentTask, accent);
               } else if (hasPath) {
                  this.renderNormalPath(vertices, path, accent);
               }
            }

            if (vertices.isEmpty()) {
               return;
            }

            for (PathRenderer.QuadVertex line : vertices) {
               float[] p = line.points();
               float dx = p[2] - p[0];
               float dy = p[3] - p[1];
               float length = (float)Math.hypot(dx, dy);
               if (Float.isFinite(length) && !(length < 0.1F)) {
                  int w = Math.max(1, Math.round(line.thickness()));
                  int half = Math.max(1, w / 2);
                  graphics.getMatrices().pushMatrix();

                  try {
                     graphics.getMatrices().translate(p[0], p[1]);
                     graphics.getMatrices().rotate((float)Math.atan2(dy, dx));
                     graphics.fill(-half, -half, Math.round(length) + half, w - half, line.color());
                  } finally {
                     graphics.getMatrices().popMatrix();
                  }
               }
            }

            graphics.drawDeferredElements();
            GuiRenderFlusher.flush();
         }
      }
   }

   private void renderSelection(List<PathRenderer.QuadVertex> vertices, SelectionManager sel, int accent) {
      if (sel.hasSelection()) {
         BlockPos min = sel.getMinPos();
         BlockPos max = sel.getMaxPos();
         if (min != null && max != null) {
            Vec3d center = new Vec3d((min.getX() + max.getX() + 1) * 0.5, (min.getY() + max.getY() + 1) * 0.5, (min.getZ() + max.getZ() + 1) * 0.5);
            double sx = max.getX() - min.getX() + 1;
            double sy = max.getY() - min.getY() + 1;
            double sz = max.getZ() - min.getZ() + 1;
            this.addBoxOutline(vertices, center, sx, sy, sz, accent, 2.0F);
         }
      } else if (sel.hasPos1()) {
         BlockPos p = sel.getPos1();
         this.addBoxOutline(vertices, new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5), 1.0, 1.0, 1.0, accent, 2.0F);
      } else if (sel.hasPos2()) {
         BlockPos p = sel.getPos2();
         this.addBoxOutline(vertices, new Vec3d(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5), 1.0, 1.0, 1.0, accent, 2.0F);
      }
   }

   private void renderNormalPath(List<PathRenderer.QuadVertex> vertices, List<PathNode> path, int accent) {
      int currentIndex = NavigationManager.getInstance().getMovementController().getCurrentIndex();
      int passedArgb = 1619034240;
      float time = (float)(System.currentTimeMillis() % 10000000L / 1000.0);
      List<PathCurve.SplineSegment> segments = PathCurve.sampleSpline(path, 4);
      if (segments.isEmpty() && path.size() == 1) {
         Vec3d p1 = this.mc.player.getEntityPos().add(0.0, 0.1, 0.0);
         BlockPos bp = path.get(0).getPos();
         Vec3d p2 = new Vec3d(bp.getX() + 0.5, bp.getY() + 0.1, bp.getZ() + 0.5);
         float[][] screenLine = projectLine(p1, p2);
         if (screenLine != null) {
            this.addGlowLine(vertices, screenLine[0][0], screenLine[0][1], screenLine[1][0], screenLine[1][1], accent, 0.5F);
         }
      }

      for (int i = 0; i < segments.size(); i++) {
         PathCurve.SplineSegment seg = segments.get(i);
         float[][] screenLine = projectLine(seg.start(), seg.end());
         if (screenLine != null) {
            float pulse = (float)Math.max(0.0, Math.sin(i * 0.25 - time * 5.0));
            pulse = pulse * pulse * pulse;
            boolean passed = seg.nodeIndex() < currentIndex;
            if (passed) {
               this.addLine(vertices, screenLine[0][0], screenLine[0][1], screenLine[1][0], screenLine[1][1], 2.0F, passedArgb);
            } else {
               this.addGlowLine(vertices, screenLine[0][0], screenLine[0][1], screenLine[1][0], screenLine[1][1], accent, pulse);
            }
         }
      }

      if (!path.isEmpty()) {
         BlockPos targetPos = path.get(path.size() - 1).getPos();
         Vec3d center = new Vec3d(targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5);
         this.addBoxOutline(vertices, center, 1.0, 1.0, 1.0, accent, 2.0F);
      }
   }

   private void renderElytraPath(List<PathRenderer.QuadVertex> vertices, ElytraGotoTask elytraTask, int accent) {
      Vec3d playerPos = this.mc.player.getEntityPos();
      Vec3d target = new Vec3d(elytraTask.getTargetX(), elytraTask.getTargetY(), elytraTask.getTargetZ());
      double dx = target.x - playerPos.x;
      double dz = target.z - playerPos.z;
      double hDist = Math.hypot(dx, dz);
      float time = (float)(System.currentTimeMillis() % 10000000L / 1000.0);
      if (hDist < 2.5) {
         this.renderTargetMarker(vertices, target, accent, time);
      } else {
         float configAlt = (float)(Baritone.INSTANCE != null ? Baritone.INSTANCE.flightAltitude.getValue() : 130.0);
         double cruiseY = Math.min(250.0, Math.max(configAlt, target.y + 15.0));
         if (playerPos.y > cruiseY) {
            cruiseY = playerPos.y;
         }

         double uClimb = Math.min(0.25, 45.0 / hDist);
         double uDescend = Math.max(uClimb + 0.05, 1.0 - Math.min(0.35, 60.0 / hDist));
         int segments = (int)MathHelper.clamp(hDist / 1.8, 36.0, 140.0);
         List<Vec3d> mainPoints = new ArrayList<>(segments + 1);
         List<Vec3d> helixPoints = new ArrayList<>(segments + 1);
         float[] pulses = new float[segments + 1];

         for (int i = 0; i <= segments; i++) {
            double u = (double)i / segments;
            double x = playerPos.x + dx * u;
            double z = playerPos.z + dz * u;
            double y = this.sampleY(u, playerPos.y, cruiseY, target.y + 0.3, uClimb, uDescend);
            Vec3d base = new Vec3d(x, y, z);
            double distAlong = hDist * u;
            float taper = (float)Math.sin(u * Math.PI);
            taper = (float)Math.pow(Math.max(0.0F, taper), 0.42F);
            double nextU = Math.min(1.0, u + 0.015);
            double nextX = playerPos.x + dx * nextU;
            double nextZ = playerPos.z + dz * nextU;
            double nextY = this.sampleY(nextU, playerPos.y, cruiseY, target.y + 0.3, uClimb, uDescend);
            Vec3d dir = new Vec3d(nextX - x, nextY - y, nextZ - z);
            double dirLen = dir.length();
            if (dirLen > 1.0E-5) {
               dir = dir.multiply(1.0 / dirLen);
            } else {
               dir = new Vec3d(0.0, 1.0, 0.0);
            }

            Vec3d up = Math.abs(dir.y) > 0.92 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
            Vec3d norm = dir.crossProduct(up).normalize();
            Vec3d binorm = dir.crossProduct(norm).normalize();
            double wave1 = Math.sin(distAlong * 0.14 - time * 3.8) * 0.52 * taper;
            double wave2 = Math.cos(distAlong * 0.18 - time * 3.1) * 0.46 * taper;
            double jitter1 = Math.sin(distAlong * 0.48 + time * 7.2) * 0.15 * taper;
            double jitter2 = Math.cos(distAlong * 0.62 - time * 6.4) * 0.15 * taper;
            Vec3d distorted = base.add(norm.multiply(wave1 + jitter1)).add(binorm.multiply(wave2 + jitter2));
            mainPoints.add(distorted);
            double helixAngle = distAlong * 0.24 - time * 4.4;
            double helixR = 0.42 * taper;
            Vec3d helix = base.add(norm.multiply(Math.cos(helixAngle) * helixR)).add(binorm.multiply(Math.sin(helixAngle) * helixR));
            helixPoints.add(helix);
            float p1 = (float)Math.max(0.0, Math.sin(distAlong * 0.08 - time * 6.0));
            p1 = p1 * p1 * p1 * p1;
            float p2 = (float)Math.max(0.0, Math.sin(distAlong * 0.08 - time * 6.0 + Math.PI));
            p2 = p2 * p2 * p2 * p2 * 0.7F;
            pulses[i] = Math.min(1.0F, p1 + p2);
         }

         int cyan = 0xFF00F0FF;
         int helixBaseColor = lerp(accent, cyan, 0.55F);

         for (int i = 0; i < segments; i++) {
            Vec3d m1 = mainPoints.get(i);
            Vec3d m2 = mainPoints.get(i + 1);
            float pulse = (pulses[i] + pulses[i + 1]) * 0.5F;
            float[][] line = projectLine(m1, m2);
            if (line != null) {
               this.addGlowLine(vertices, line[0][0], line[0][1], line[1][0], line[1][1], accent, pulse);
            }

            Vec3d h1 = helixPoints.get(i);
            Vec3d h2 = helixPoints.get(i + 1);
            float[][] hLine = projectLine(h1, h2);
            if (hLine != null) {
               int hAlpha = (int)Math.clamp(130.0F + pulse * 90.0F, 0.0F, 255.0F);
               int hCol = lerp(helixBaseColor, 0xFFFFFFFF, pulse * 0.6F);
               int hArgb = withAlpha(hCol, hAlpha);
               this.addLine(vertices, hLine[0][0], hLine[0][1], hLine[1][0], hLine[1][1], 1.6F, hArgb);
            }
         }

         this.renderTargetMarker(vertices, target, accent, time);
      }
   }

   private double sampleY(double u, double startY, double cruiseY, double targetY, double uClimb, double uDescend) {
      if (u <= uClimb) {
         double p = uClimb > 1.0E-4 ? u / uClimb : 1.0;
         double s = p * p * (3.0 - 2.0 * p);
         return startY + (cruiseY - startY) * s;
      } else if (u >= uDescend) {
         double p = 1.0 - uDescend > 1.0E-4 ? (u - uDescend) / (1.0 - uDescend) : 1.0;
         double s = p * p * (3.0 - 2.0 * p);
         return cruiseY + (targetY - cruiseY) * s;
      } else {
         return cruiseY;
      }
   }

   private void renderTargetMarker(List<PathRenderer.QuadVertex> vertices, Vec3d target, int accent, float time) {
      Vec3d top = new Vec3d(target.x, target.y + 20.0, target.z);
      float[][] beam = projectLine(target, top);
      if (beam != null) {
         int beamArgb = withAlpha(accent, 120);
         this.addLine(vertices, beam[0][0], beam[0][1], beam[1][0], beam[1][1], 3.0F, beamArgb);
         int coreArgb = withAlpha(0xFFFFFFFF, 180);
         this.addLine(vertices, beam[0][0], beam[0][1], beam[1][0], beam[1][1], 1.2F, coreArgb);
      }

      this.addBoxOutline(vertices, new Vec3d(target.x, target.y + 0.5, target.z), 1.2, 1.2, 1.2, accent, 2.0F);

      for (int r = 0; r < 3; r++) {
         float ringPhase = (time * 1.3F + r * 0.85F) % 2.5F;
         float ringAlpha = Math.max(0.0F, 1.0F - ringPhase / 2.5F);
         int ringArgb = withAlpha(accent, (int)(ringAlpha * 190.0F));
         int circlePts = 16;
         Vec3d prev = null;

         for (int c = 0; c <= circlePts; c++) {
            double ang = c * ((Math.PI * 2) / circlePts);
            Vec3d pt = new Vec3d(target.x + Math.cos(ang) * ringPhase, target.y + 0.05, target.z + Math.sin(ang) * ringPhase);
            if (prev != null) {
               float[][] rl = projectLine(prev, pt);
               if (rl != null) {
                  this.addLine(vertices, rl[0][0], rl[0][1], rl[1][0], rl[1][1], 1.8F, ringArgb);
               }
            }

            prev = pt;
         }
      }
   }

   private void addGlowLine(List<PathRenderer.QuadVertex> list, float x1, float y1, float x2, float y2, int accent, float pulse) {
      int haloAlpha = (int)Math.clamp(48.0F + pulse * 65.0F, 0.0F, 255.0F);
      int haloArgb = withAlpha(accent, haloAlpha);
      this.addLine(list, x1, y1, x2, y2, 5.0F + pulse * 2.5F, haloArgb);
      int coreAlpha = (int)Math.clamp(175.0F + pulse * 75.0F, 0.0F, 255.0F);
      int coreCol = lerp(accent, 0xFFFFFFFF, pulse * 0.85F);
      int coreArgb = withAlpha(coreCol, coreAlpha);
      this.addLine(list, x1, y1, x2, y2, 2.4F + pulse * 1.0F, coreArgb);
      int spineAlpha = (int)Math.clamp(210.0F + pulse * 45.0F, 0.0F, 255.0F);
      int spineArgb = withAlpha(0xFFFFFFFF, spineAlpha);
      this.addLine(list, x1, y1, x2, y2, 1.1F, spineArgb);
   }

   private void addBoxOutline(List<PathRenderer.QuadVertex> list, Vec3d center, double sx, double sy, double sz, int color, float thickness) {
      double hx = sx * 0.5;
      double hy = sy * 0.5;
      double hz = sz * 0.5;
      Vec3d[] pts = new Vec3d[]{
         new Vec3d(center.x - hx, center.y - hy, center.z - hz),
         new Vec3d(center.x + hx, center.y - hy, center.z - hz),
         new Vec3d(center.x + hx, center.y - hy, center.z + hz),
         new Vec3d(center.x - hx, center.y - hy, center.z + hz),
         new Vec3d(center.x - hx, center.y + hy, center.z - hz),
         new Vec3d(center.x + hx, center.y + hy, center.z - hz),
         new Vec3d(center.x + hx, center.y + hy, center.z + hz),
         new Vec3d(center.x - hx, center.y + hy, center.z + hz)
      };
      int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

      for (int[] e : edges) {
         float[][] line = projectLine(pts[e[0]], pts[e[1]]);
         if (line != null) {
            this.addLine(list, line[0][0], line[0][1], line[1][0], line[1][1], thickness, color);
         }
      }
   }

   private float[][] projectLine(Vec3d from, Vec3d to) {
      Vec3d a = ProjectionUtil.worldSpaceToScreenSpace(from);
      Vec3d b = ProjectionUtil.worldSpaceToScreenSpace(to);
      if (a.z > 1.0 || b.z > 1.0 || a.z < -1.0 || b.z < -1.0) {
         return null;
      }

      return new float[][]{{(float)a.x, (float)a.y}, {(float)b.x, (float)b.y}};
   }

   private static int withAlpha(int color, int alpha) {
      return MathHelper.clamp(alpha, 0, 255) << 24 | color & 0xFFFFFF;
   }

   private static int lerp(int from, int to, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int a = (int)MathHelper.lerp(t, from >>> 24 & 255, to >>> 24 & 255);
      int r = (int)MathHelper.lerp(t, from >> 16 & 255, to >> 16 & 255);
      int g = (int)MathHelper.lerp(t, from >> 8 & 255, to >> 8 & 255);
      int bl = (int)MathHelper.lerp(t, from & 255, to & 255);
      return a << 24 | r << 16 | g << 8 | bl;
   }

   private void addLine(List<PathRenderer.QuadVertex> list, float x1, float y1, float x2, float y2, float thickness, int color) {
      list.add(new PathRenderer.QuadVertex(new float[]{x1, y1, x2, y2}, thickness, color));
   }

   private record QuadVertex(float[] points, float thickness, int color) {
   }
}
