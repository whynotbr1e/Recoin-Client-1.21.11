package ru.recoin.common.util.wardentest;

import java.util.List;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.Vec3d;

/** Approach, wait above the chest, then follow a collision-checked descent. */
public final class Class_cfa6608b {
   private final Class_2aa199ad point;
   private final int anarchy;
   private Vec3d start, end, sample;
   private boolean arrived, descending, planned;
   private List<Vec3d> path;
   private int waypoint, retries;
   private long sampledAt;

   public Class_cfa6608b(Class_2aa199ad point, int anarchy, Vec3d start, Vec3d end) {
      this.point = point;
      this.anarchy = anarchy;
      this.start = start;
      this.end = end;
   }

   public Class_cfa6608b(Class_2aa199ad point, int anarchy, Vec3d end) {
      this(point, anarchy, above(end), end);
   }

   private static Vec3d above(Vec3d pos) { return new Vec3d(pos.x, -25, pos.z); }
   public boolean 方层(Vec3d chest, int id) { return id == anarchy && point.chest().equals(chest); }
   public boolean 方居() { return arrived && !descending; }
   public boolean 方尾() { return descending; }
   public void 方局() { arrived = descending = true; }
   public Vec3d 方屃() { return start; }
   public Vec3d 方屁() { return end; }

   public void 方屄(Vec3d from, Vec3d to) {
      if (!end.equals(to)) invalidate();
      end = to;
      if (!descending) start = from;
   }

   private void invalidate() {
      planned = false;
      path = null;
      waypoint = 0;
   }

   public void plan(ClientPlayerEntity player) {
      if (planned) return;
      planned = true;
      var world = player.getEntityWorld();
      var search = new Class_e162cc5c();
      for (Vec3d from : new Vec3d[]{descending ? player.getEntityPos() : start, start, above(end), point.safe(), above(point.safe())}) {
         if (!world.isSpaceEmpty(player, player.getDimensions(EntityPose.STANDING).getBoxAt(from).contract(.02))) continue;
         List<Vec3d> candidate = search.方巢(player, world, from, end);
         if (candidate == null || candidate.isEmpty() || !candidate.getLast().equals(end)) continue;
         if (!descending) start = from;
         path = candidate;
         break;
      }
   }

   public List<Vec3d> path() { return path; }

   public Vec3d next(Vec3d position) {
      if (path == null) return end;
      while (waypoint + 1 < path.size() && position.squaredDistanceTo(path.get(waypoint)) <= .36) waypoint++;
      return path.get(waypoint);
   }

   public Vec3d 方尿(Vec3d position, double seconds, double descentTime) {
      if (!arrived && position.squaredDistanceTo(start) > .01) return start;
      arrived = true;
      if (seconds <= descentTime) descending = true;
      return descending ? end : start;
   }

   public int stalled(Vec3d position, boolean reachable, long now) {
      if (!descending || reachable) {
         sample = null;
      } else if (sample == null || position.squaredDistanceTo(sample) > .25) {
         sample = position;
         sampledAt = now;
      } else if (now - sampledAt >= 2500) {
         sampledAt = now;
         invalidate();
         return ++retries;
      }
      return 0;
   }
}
