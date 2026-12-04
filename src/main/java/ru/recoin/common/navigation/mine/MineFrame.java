package ru.recoin.common.navigation.mine;

public class MineFrame {
   private long timestamp;
   private float yaw;
   private float pitch;
   private float dyaw;
   private float dpitch;
   private float fwd;
   private float strafe;
   private boolean jumping;
   private boolean sprinting;
   private String action;
   private String targetBlock;
   private float targetDist;
   private float hitOffsetY;

   public MineFrame() {
   }

   public MineFrame(
      long timestamp,
      float yaw,
      float pitch,
      float dyaw,
      float dpitch,
      float fwd,
      float strafe,
      boolean jumping,
      boolean sprinting,
      String action,
      String targetBlock,
      float targetDist,
      float hitOffsetY
   ) {
      this.timestamp = timestamp;
      this.yaw = yaw;
      this.pitch = pitch;
      this.dyaw = dyaw;
      this.dpitch = dpitch;
      this.fwd = fwd;
      this.strafe = strafe;
      this.jumping = jumping;
      this.sprinting = sprinting;
      this.action = action;
      this.targetBlock = targetBlock;
      this.targetDist = targetDist;
      this.hitOffsetY = hitOffsetY;
   }

   public long getTimestamp() {
      return this.timestamp;
   }

   public void setTimestamp(long timestamp) {
      this.timestamp = timestamp;
   }

   public float getYaw() {
      return this.yaw;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }

   public float getDyaw() {
      return this.dyaw;
   }

   public void setDyaw(float dyaw) {
      this.dyaw = dyaw;
   }

   public float getDpitch() {
      return this.dpitch;
   }

   public void setDpitch(float dpitch) {
      this.dpitch = dpitch;
   }

   public float getFwd() {
      return this.fwd;
   }

   public void setFwd(float fwd) {
      this.fwd = fwd;
   }

   public float getStrafe() {
      return this.strafe;
   }

   public void setStrafe(float strafe) {
      this.strafe = strafe;
   }

   public boolean isJumping() {
      return this.jumping;
   }

   public void setJumping(boolean jumping) {
      this.jumping = jumping;
   }

   public boolean isSprinting() {
      return this.sprinting;
   }

   public void setSprinting(boolean sprinting) {
      this.sprinting = sprinting;
   }

   public String getAction() {
      return this.action;
   }

   public void setAction(String action) {
      this.action = action;
   }

   public String getTargetBlock() {
      return this.targetBlock;
   }

   public void setTargetBlock(String targetBlock) {
      this.targetBlock = targetBlock;
   }

   public float getTargetDist() {
      return this.targetDist;
   }

   public void setTargetDist(float targetDist) {
      this.targetDist = targetDist;
   }

   public float getHitOffsetY() {
      return this.hitOffsetY;
   }

   public void setHitOffsetY(float hitOffsetY) {
      this.hitOffsetY = hitOffsetY;
   }
}
