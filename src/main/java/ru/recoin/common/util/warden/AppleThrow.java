package ru.recoin.common.util.warden;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.*;
import java.util.List;

public final class AppleThrow {
    private static final float[] PITCH = {-10,-30,-55,-75,20};
    private static final int[] YXZ = {1,0,2}, YZX = {1,2,0};
    public record Aim(int index,float yaw,float pitch) {}

    private AppleThrow() {}

    public static Aim choose(ClientPlayerEntity player, BlockPos tree, java.util.Set<Integer> rejected) {
        Vec3d feet=player.getEntityPos(), start=player.getEyePos().add(0,-.3,0);
        List<Vec3d> nearby=new java.util.ArrayList<>();
        nearby.add(feet);
        for (var other:player.getEntityWorld().getPlayers())
            if (other!=player && other.squaredDistanceTo(feet)<144) nearby.add(other.getEntityPos());
        float toward=tree==null ? Float.NaN : (float)Math.toDegrees(Math.atan2(tree.getZ()+.5-feet.z,tree.getX()+.5-feet.x))-90;
        double best=Double.NEGATIVE_INFINITY;
        Aim result=null;
        for(int i=0;i<16*PITCH.length;i++) {
            if (rejected.contains(i)) continue;
            float yaw=(i/PITCH.length)*22.5f,pitch=PITCH[i%PITCH.length];
            Vec3d rest=land(player,start,yaw,pitch,0);
            if (returns(nearby,rest)) continue;
            double score=rest.subtract(feet).horizontalLength();
            if (!Float.isNaN(toward)) score+=Math.abs(MathHelper.wrapDegrees(yaw-toward))/90.0;
            if (score>best && !returns(nearby,land(player,start,yaw,pitch,-.08))
                    && !returns(nearby,land(player,start,yaw,pitch,.08))) {
                best=score;
                result=new Aim(i,yaw,pitch);
            }
        }
        return result;
    }

    private static boolean returns(List<Vec3d> players, Vec3d end) {
        for (var p:players) if (Math.abs(end.x-p.x)<1.825 && Math.abs(end.z-p.z)<1.825
                && end.y+.25>p.y-.9 && end.y<p.y+2.7) return true;
        return false;
    }

    private static Vec3d land(ClientPlayerEntity player,Vec3d start,float yaw,float pitch,double variation) {
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double[] v={-Math.sin(y)*Math.cos(p)*.3,-Math.sin(p)*.3+.1+variation,Math.cos(y)*Math.cos(p)*.3};
        double[] pos={start.x,start.y,start.z};
        for(int tick=0;tick<80;tick++) {
            v[1]-=.04;
            boolean grounded=false;
            for(int axis:Math.abs(v[0])<Math.abs(v[2]) ? YZX : YXZ) {
                if (v[axis]==0) continue;
                Box box=new Box(pos[0]-.125,pos[1],pos[2]-.125,pos[0]+.125,pos[1]+.25,pos[2]+.125);
                double step=v[axis];
                if (blocked(player,box,axis,step)) {
                    double low=0,high=step;
                    for(int i=0;i<10;i++) {
                        double mid=(low+high)*.5;
                        if (blocked(player,box,axis,mid)) high=mid; else low=mid;
                    }
                    if (axis==1 && step<0) grounded=true;
                    step=low;
                    v[axis]=0;
                }
                pos[axis]+=step;
            }
            double drag=grounded ? .588 : .98;
            v[0]*=drag; v[2]*=drag; v[1]*=.98;
            if (grounded && v[0]*v[0]+v[2]*v[2]<=1e-5) break;
        }
        return new Vec3d(pos[0],pos[1],pos[2]);
    }

    private static boolean blocked(ClientPlayerEntity player,Box box,int axis,double move) {
        var test=box.offset(axis==0?move:0,axis==1?move:0,axis==2?move:0);
        return player.getEntityWorld().getBlockCollisions(null,test).iterator().hasNext();
    }
}
