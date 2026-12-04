package ru.recoin.common.navigation.pathfinding;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class PathCurve {
   private final double x0;
   private final double z0;
   private final double x1;
   private final double z1;
   private final double totalDist;

   public PathCurve(double x0, double z0, double x1, double z1) {
      this.x0 = x0;
      this.z0 = z0;
      this.x1 = x1;
      this.z1 = z1;
      this.totalDist = Math.hypot(x1 - x0, z1 - z0);
   }

   public boolean hasCurve() {
      return false;
   }

   public double getOffset(double s) {
      return 0.0;
   }

   public double getDeviation(double x, double z) {
      return 0.0;
   }

   public static Vec3d getSplinePoint(List<PathNode> path, double t) {
      if (path != null && !path.isEmpty()) {
         int n = path.size();
         if (n == 1) {
            BlockPos p = path.get(0).getPos();
            return new Vec3d(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
         } else if (t <= 0.0) {
            BlockPos p = path.get(0).getPos();
            return new Vec3d(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
         } else if (t >= n - 1) {
            BlockPos p = path.get(n - 1).getPos();
            return new Vec3d(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
         } else {
            int i = (int)Math.floor(t);
            double u = t - i;
            int i0 = Math.max(0, i - 1);
            int i1 = i;
            int i2 = Math.min(n - 1, i + 1);
            int i3 = Math.min(n - 1, i + 2);
            Vec3d p0 = nodeToVec(path.get(i0));
            Vec3d p1 = nodeToVec(path.get(i1));
            Vec3d p2 = nodeToVec(path.get(i2));
            Vec3d p3 = nodeToVec(path.get(i3));
            double u2 = u * u;
            double u3 = u2 * u;
            double f0 = -0.5 * u3 + u2 - 0.5 * u;
            double f1 = 1.5 * u3 - 2.5 * u2 + 1.0;
            double f2 = -1.5 * u3 + 2.0 * u2 + 0.5 * u;
            double f3 = 0.5 * u3 - 0.5 * u2;
            double x = p0.x * f0 + p1.x * f1 + p2.x * f2 + p3.x * f3;
            double y = p0.y * f0 + p1.y * f1 + p2.y * f2 + p3.y * f3;
            double z = p0.z * f0 + p1.z * f1 + p2.z * f2 + p3.z * f3;
            double minX = Math.min(p1.x, p2.x) - 0.8;
            double maxX = Math.max(p1.x, p2.x) + 0.8;
            double minZ = Math.min(p1.z, p2.z) - 0.8;
            double maxZ = Math.max(p1.z, p2.z) + 0.8;
            double minY = Math.min(p1.y, p2.y);
            double maxY = Math.max(p1.y, p2.y);
            x = MathHelper.clamp(x, minX, maxX);
            y = MathHelper.clamp(y, minY, maxY);
            z = MathHelper.clamp(z, minZ, maxZ);
            return new Vec3d(x, y, z);
         }
      } else {
         return Vec3d.ZERO;
      }
   }

   public static List<PathCurve.SplineSegment> sampleSpline(List<PathNode> path, int subdivisions) {
      List<PathCurve.SplineSegment> segments = new ArrayList<>();
      if (path != null && path.size() >= 2) {
         int n = path.size();
         int subs = Math.max(1, subdivisions);
         Vec3d prev = getSplinePoint(path, 0.0);

         for (int i = 0; i < n - 1; i++) {
            for (int s = 1; s <= subs; s++) {
               double t = i + (double)s / subs;
               Vec3d curr = getSplinePoint(path, t);
               segments.add(new PathCurve.SplineSegment(prev, curr, i));
               prev = curr;
            }
         }

         return segments;
      } else {
         return segments;
      }
   }

   private static Vec3d nodeToVec(PathNode node) {
      BlockPos bp = node.getPos();
      return new Vec3d(bp.getX() + 0.5, bp.getY() + 0.1, bp.getZ() + 0.5);
   }

   public record SplineSegment(Vec3d start, Vec3d end, int nodeIndex) {
   }
}
