package ru.recoin.common.navigation.pathfinding;

import java.util.Objects;
import net.minecraft.util.math.BlockPos;

public class PathNode implements Comparable<PathNode> {
   private final BlockPos pos;
   private PathNode parent;
   private double gCost;
   private double hCost;
   private MovementType type;

   public PathNode(BlockPos pos, PathNode parent, double gCost, double hCost, MovementType type) {
      this.pos = pos;
      this.parent = parent;
      this.gCost = gCost;
      this.hCost = hCost;
      this.type = type;
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public PathNode getParent() {
      return this.parent;
   }

   public void setParent(PathNode parent) {
      this.parent = parent;
   }

   public double getGCost() {
      return this.gCost;
   }

   public void setGCost(double gCost) {
      this.gCost = gCost;
   }

   public double getHCost() {
      return this.hCost;
   }

   public void setHCost(double hCost) {
      this.hCost = hCost;
   }

   public double getFCost() {
      return this.gCost + this.hCost;
   }

   public MovementType getType() {
      return this.type;
   }

   public void setType(MovementType type) {
      this.type = type;
   }

   public int compareTo(PathNode o) {
      int cmp = Double.compare(this.getFCost(), o.getFCost());
      return cmp == 0 ? Double.compare(this.hCost, o.hCost) : cmp;
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         PathNode pathNode = (PathNode)o;
         return Objects.equals(this.pos, pathNode.pos);
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      return this.pos != null ? this.pos.hashCode() : 0;
   }
}
