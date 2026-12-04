package ru.recoin.implement.features.modules.movement.pitbike;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.compat.render.BufferRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Identifier;
import ru.recoin.implement.features.modules.movement.PitBike;

public final class PitBikeRenderer extends EntityRenderer<PitBikeEntity, PitBikeRenderer.State> {
    private static final RenderLayer LAYER = BufferRenderer.translucentPositionColorDepthLayer(
            "pitbike", VertexFormat.DrawMode.TRIANGLES, 16384);
    private static final int TIRE = 0xFF202225, TREAD = 0xFF313338, RUBBER = 0xFF111318;
    private static final int METAL = 0xFFC1C7CF, STEEL = 0xFF777F8B, FRAME = 0xFFD93221;
    private static final int PLASTIC = 0xFFF04B26, WHITE = 0xFFF1F3F5, ENGINE = 0xFF515861;
    private static final int GOLD = 0xFFC6A568, BLACK = 0xFF24272D;
    private static final float[] SIDES = {-1.0F, 1.0F};

    public PitBikeRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.75F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(PitBikeEntity entity, State state, float tickProgress) {
        super.updateRenderState(entity, state, tickProgress);
        state.yaw = entity.getLerpedYaw(tickProgress);
        state.wheelAngle = entity.getWheelPhase(tickProgress);
        state.wheelie = entity.getWheelieAngle(tickProgress);
        state.steering = entity.getSteeringAngle(tickProgress);
        state.lean = entity.getLeanAngle(tickProgress);
        state.parked = !entity.hasPassengers();
        state.terrainPitch = entity.getTerrainPitch(tickProgress);
        state.suspension = entity.getSuspension(tickProgress);
        MinecraftClient client = MinecraftClient.getInstance();
        PitBike module = PitBike.getInstance();
        state.handlebarHands = module != null && module.isHandlebarViewActive()
                && client.player != null && client.player.getVehicle() == entity && !client.player.isInvisible();
        state.skin = state.handlebarHands ? client.player.getSkin().body().texturePath() : null;
        state.rightSleeve = state.handlebarHands && client.player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE);
        state.leftSleeve = state.handlebarHands && client.player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE);
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        super.render(state, matrices, queue, camera);
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.yaw));
        matrices.translate(0.0F, -state.suspension, 0.0F);
        matrices.translate(0.0F, 0.34F, -0.70F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.wheelie - state.terrainPitch));
        matrices.translate(0.0F, -0.34F, 0.70F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(state.parked ? 8.0F : state.lean));
        queue.submitCustom(matrices, LAYER, (entry, consumer) -> renderBike(entry.getPositionMatrix(), consumer, state));
        if (state.handlebarHands) renderHandlebarHands(state, matrices, queue);
        matrices.pop();
    }

    private static void renderHandlebarHands(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || state.skin == null) return;
        PlayerEntityRenderer renderer = client.getEntityRenderDispatcher().getPlayerRenderer(client.player);
        matrices.push();
        matrices.translate(0, 1.04, 0.37);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.steering));
        matrices.translate(0, -1.04, -0.37);
        for (float side : SIDES) {
            matrices.push();
            matrices.translate(0, 1.64F, -0.44F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(120));
            if (side < 0) renderer.renderRightArm(matrices, queue, state.light, state.skin, state.rightSleeve);
            else renderer.renderLeftArm(matrices, queue, state.light, state.skin, state.leftSleeve);
            matrices.pop();
        }
        matrices.pop();
    }

    private static void renderBike(Matrix4f m, VertexConsumer v, State state) {
        wheel(m, v, -0.70F, 0.34F, 0.34F, state.wheelAngle);
        for (float side : SIDES) {
            float x = side * 0.12F;
            tube(m,v,x,0.36F,-0.70F,x,0.48F,-0.05F,0.025F,STEEL);
            tube(m,v,x,0.48F,-0.05F,x,0.87F,0.29F,0.028F,FRAME);
            tube(m,v,x,0.87F,0.29F,x,0.90F,-0.23F,0.024F,FRAME);
            tube(m,v,x,0.90F,-0.23F,x,0.53F,-0.26F,0.023F,FRAME);
            tube(m,v,x,0.53F,-0.26F,x,0.48F,-0.05F,0.026F,FRAME);
            tube(m,v,x,0.90F,-0.23F,x,0.82F,-0.64F,0.019F,STEEL);
            tube(m,v,x,0.82F,-0.64F,x,0.56F,-0.28F,0.019F,STEEL);
            tube(m,v,side*0.15F,0.44F,-0.12F,side*0.28F,0.44F,-0.12F,0.021F,METAL);
            for (int tooth = 0; tooth < 4; tooth++)
                box(m,v,side*0.25F-0.012F,0.455F,-0.16F+tooth*0.025F,side*0.25F+0.012F,0.47F,-0.147F+tooth*0.025F,STEEL);
        }
        tube(m,v,-0.13F,0.48F,-0.05F,0.13F,0.48F,-0.05F,0.03F,STEEL);
        tube(m,v,0,0.86F,-0.22F,0,0.44F,-0.47F,0.035F,BLACK);
        spring(m,v,0,0.84F,-0.23F,0,0.47F,-0.44F,0.055F,GOLD);

        box(m,v,-0.14F,0.41F,-0.18F,0.14F,0.58F,0.12F,ENGINE);
        tube(m,v,-0.165F,0.49F,-0.06F,0.165F,0.49F,-0.06F,0.115F,ENGINE);
        tube(m,v,-0.175F,0.49F,-0.06F,-0.17F,0.49F,-0.06F,0.080F,STEEL);
        tube(m,v,0.17F,0.49F,-0.06F,0.175F,0.49F,-0.06F,0.080F,STEEL);
        box(m,v,-0.08F,0.57F,-0.04F,0.08F,0.77F,0.15F,ENGINE);
        for (int fin = 0; fin < 7; fin++)
            box(m,v,-0.12F,0.59F+fin*0.027F,-0.07F,0.12F,0.598F+fin*0.027F,0.18F,METAL);
        box(m,v,-0.095F,0.78F,-0.04F,0.095F,0.83F,0.16F,ENGINE);
        tube(m,v,0.04F,0.82F,0.09F,0.04F,0.85F,0.13F,0.018F,WHITE);
        tube(m,v,0.04F,0.85F,0.13F,0.04F,0.89F,-0.10F,0.007F,RUBBER);
        tube(m,v,0,0.72F,-0.07F,0,0.71F,-0.24F,0.048F,STEEL);
        box(m,v,-0.105F,0.66F,-0.34F,0.105F,0.81F,-0.23F,BLACK);

        panel(m,v,-0.34F,0.83F,0.90F,0.16F,0.17F,PLASTIC);
        panel(m,v,0.17F,0.87F,1.02F,0.12F,0.19F,PLASTIC);
        panel(m,v,0.30F,0.91F,1.00F,0.10F,0.12F,PLASTIC);
        tube(m,v,0,1.01F,0.07F,0,1.045F,0.07F,0.04F,BLACK);
        panel(m,v,-0.64F,0.91F,1.015F,0.12F,0.15F,RUBBER);
        panel(m,v,-0.15F,0.93F,1.03F,0.15F,0.115F,RUBBER);
        for (int rib=0;rib<9;rib++)
            box(m,v,-0.11F,1.016F,-0.60F+rib*0.04F,0.11F,1.024F,-0.588F+rib*0.04F,BLACK);
        for (float side : SIDES) {
            Matrix4f shroud = new Matrix4f(m).translate(side*0.17F,0.83F,0.10F).rotateX(-0.22F);
            box(shroud,v,-0.016F,-0.13F,-0.14F,0.016F,0.09F,0.20F,WHITE);
            box(shroud,v,-0.020F,-0.09F,-0.11F,0.020F,0.04F,0.13F,PLASTIC);
            Matrix4f number = new Matrix4f(m).translate(side*0.17F,0.84F,-0.43F).rotateX(0.16F);
            box(number,v,-0.018F,-0.12F,-0.17F,0.018F,0.08F,0.12F,WHITE);
            box(number,v,-0.021F,-0.06F,-0.11F,0.021F,0.045F,-0.08F,BLACK);
            box(number,v,-0.021F,-0.06F,-0.04F,0.021F,0.045F,-0.01F,BLACK);
        }
        panel(m,v,-0.94F,0.80F,0.855F,0.10F,0.14F,PLASTIC);
        panel(m,v,-0.61F,0.87F,0.915F,0.14F,0.13F,PLASTIC);

        tube(m,v,0.13F,0.76F,0.14F,0.20F,0.61F,0.22F,0.024F,STEEL);
        tube(m,v,0.20F,0.61F,0.22F,0.21F,0.53F,-0.12F,0.024F,STEEL);
        tube(m,v,0.21F,0.53F,-0.12F,0.22F,0.74F,-0.42F,0.025F,STEEL);
        tube(m,v,0.22F,0.74F,-0.42F,0.22F,0.82F,-0.76F,0.058F,METAL);
        tube(m,v,0.22F,0.82F,-0.76F,0.22F,0.835F,-0.80F,0.038F,BLACK);
        tube(m,v,-0.135F,0.34F,-0.71F,-0.15F,0.34F,-0.71F,0.135F,STEEL);
        tube(m,v,-0.135F,0.48F,-0.12F,-0.15F,0.48F,-0.12F,0.058F,STEEL);
        tube(m,v,-0.15F,0.45F,-0.71F,-0.15F,0.535F,-0.12F,0.012F,GOLD);
        tube(m,v,-0.15F,0.22F,-0.71F,-0.15F,0.425F,-0.12F,0.012F,GOLD);
        if (state.parked)
            tube(m,v,-0.13F,0.44F,-0.21F,-0.36F,0.015F,-0.32F,0.014F,STEEL);

        Matrix4f front = new Matrix4f(m).translate(0,1.04F,0.37F)
                .rotateY((float)Math.toRadians(-state.steering)).translate(0,-1.04F,-0.37F);
        wheel(front,v,0.73F,0.36F,0.36F,state.wheelAngle);
        for (float side : SIDES) {
            float x=side*0.105F;
            tube(front,v,x,0.36F,0.73F,x,0.73F,0.55F,0.031F,STEEL);
            tube(front,v,x,0.73F,0.55F,x,1.08F,0.39F,0.024F,GOLD);
            tube(front,v,x,0.41F,0.71F,x,0.65F,0.59F,0.035F,PLASTIC);
        }
        box(front,v,-0.15F,0.99F,0.35F,0.15F,1.02F,0.43F,STEEL);
        box(front,v,-0.15F,1.065F,0.33F,0.15F,1.10F,0.42F,STEEL);
        tube(front,v,-0.12F,1.15F,0.38F,0.12F,1.15F,0.38F,0.019F,METAL);
        tube(front,v,-0.12F,1.15F,0.38F,-0.31F,1.20F,0.32F,0.019F,METAL);
        tube(front,v,0.12F,1.15F,0.38F,0.31F,1.20F,0.32F,0.019F,METAL);
        tube(front,v,-0.31F,1.20F,0.32F,-0.43F,1.20F,0.32F,0.027F,RUBBER);
        tube(front,v,0.31F,1.20F,0.32F,0.43F,1.20F,0.32F,0.027F,RUBBER);
        tube(front,v,-0.27F,1.19F,0.35F,-0.41F,1.19F,0.39F,0.009F,METAL);
        tube(front,v,0.27F,1.19F,0.35F,0.41F,1.19F,0.39F,0.009F,METAL);
        tube(front,v,0.26F,1.18F,0.34F,0.13F,0.83F,0.54F,0.006F,RUBBER);
        Matrix4f plate = new Matrix4f(front).translate(0,0.99F,0.51F).rotateX(-0.25F);
        box(plate,v,-0.145F,-0.13F,-0.015F,0.145F,0.14F,0.015F,WHITE);
        box(plate,v,-0.06F,-0.06F,0.016F,-0.027F,0.07F,0.02F,BLACK);
        box(plate,v,0.027F,-0.06F,0.016F,0.06F,0.07F,0.02F,BLACK);
        panel(front,v,0.51F,0.78F,0.82F,0.11F,0.13F,PLASTIC);
        panel(front,v,0.94F,0.72F,0.765F,0.12F,0.095F,PLASTIC);
    }

    private static void wheel(Matrix4f m, VertexConsumer v, float z, float y, float radius, float spin) {
        Matrix4f wheel = new Matrix4f(m).translate(0,y,z).rotateX(spin);
        torus(wheel,v,radius-0.060F,0.060F,TIRE);
        torus(wheel,v,radius-0.115F,0.012F,METAL);
        for (int spoke=0;spoke<24;spoke++) {
            float a=spoke*MathHelper.TAU/24.0F;
            float b=a+0.13F;
            tube(wheel,v,spoke%2==0?0.028F:-0.028F,
                    MathHelper.cos(a)*0.048F,MathHelper.sin(a)*0.048F,
                    spoke%2==0?0.060F:-0.060F,MathHelper.cos(b)*(radius-0.12F),MathHelper.sin(b)*(radius-0.12F),0.0035F,METAL);
        }
        tube(wheel,v,-0.09F,0,0,0.09F,0,0,0.045F,STEEL);
        torus(new Matrix4f(wheel).translate(0.093F,0,0),v,0.112F,0.009F,STEEL);
        for(int spoke=0;spoke<8;spoke++) {
            float a=spoke*MathHelper.TAU/8.0F;
            tube(wheel,v,0.094F,0,0,0.094F,MathHelper.cos(a)*0.11F,MathHelper.sin(a)*0.11F,0.007F,STEEL);
        }
        box(m,v,0.10F,y-0.015F,z-0.13F,0.15F,y+0.065F,z-0.065F,BLACK);
        for (int tread=0;tread<28;tread++) {
            float a=tread*MathHelper.TAU/28.0F;
            Matrix4f block=new Matrix4f(wheel).rotateX(a).translate(0,radius-0.002F,0);
            box(block,v,-0.023F,0,-0.019F,0.023F,0.016F,0.019F,TREAD);
            box(block,v,-0.064F,-0.009F,-0.017F,-0.037F,0.01F,0.017F,TREAD);
            box(block,v,0.037F,-0.009F,-0.017F,0.064F,0.01F,0.017F,TREAD);
        }
    }

    private static void torus(Matrix4f m, VertexConsumer v, float radius, float section, int color) {
        for (int ring=0;ring<28;ring++) {
            float a=ring*MathHelper.TAU/28.0F, b=(ring+1)*MathHelper.TAU/28.0F;
            for (int side=0;side<8;side++) {
                float c=side*MathHelper.TAU/8.0F, d=(side+1)*MathHelper.TAU/8.0F;
                float rc=radius+MathHelper.cos(c)*section, rd=radius+MathHelper.cos(d)*section;
                quad(m,v,MathHelper.sin(c)*section,MathHelper.cos(a)*rc,MathHelper.sin(a)*rc,
                        MathHelper.sin(c)*section,MathHelper.cos(b)*rc,MathHelper.sin(b)*rc,
                        MathHelper.sin(d)*section,MathHelper.cos(b)*rd,MathHelper.sin(b)*rd,
                        MathHelper.sin(d)*section,MathHelper.cos(a)*rd,MathHelper.sin(a)*rd,color);
            }
        }
    }

    private static void panel(Matrix4f m, VertexConsumer v, float z, float bottom, float top, float rearWidth, float frontWidth, int color) {
        float end=z+0.32F;
        quad(m,v,-rearWidth,bottom,z,rearWidth,bottom,z,frontWidth,bottom,end,-frontWidth,bottom,end,color);
        quad(m,v,-rearWidth,top,z,-frontWidth,top-0.03F,end,frontWidth,top-0.03F,end,rearWidth,top,z,color);
        quad(m,v,-rearWidth,bottom,z,-frontWidth,bottom,end,-frontWidth,top-0.03F,end,-rearWidth,top,z,color);
        quad(m,v,rearWidth,bottom,z,rearWidth,top,z,frontWidth,top-0.03F,end,frontWidth,bottom,end,color);
        quad(m,v,-rearWidth,bottom,z,-rearWidth,top,z,rearWidth,top,z,rearWidth,bottom,z,color);
        quad(m,v,-frontWidth,bottom,end,frontWidth,bottom,end,frontWidth,top-0.03F,end,-frontWidth,top-0.03F,end,color);
    }

    private static void spring(Matrix4f m, VertexConsumer v, float ax,float ay,float az,float bx,float by,float bz,float radius,int color) {
        Vector3f axis=new Vector3f(bx-ax,by-ay,bz-az).normalize();
        Vector3f u=new Vector3f(1,0,0);
        Vector3f w=new Vector3f(axis).cross(u).normalize();
        Vector3f last=new Vector3f(ax+u.x*radius,ay+u.y*radius,az+u.z*radius);
        for(int segment=1;segment<=64;segment++) {
            float t=segment/64.0F, angle=t*MathHelper.TAU*8;
            Vector3f point=new Vector3f(ax+(bx-ax)*t,ay+(by-ay)*t,az+(bz-az)*t)
                    .fma(MathHelper.cos(angle)*radius,u).fma(MathHelper.sin(angle)*radius,w);
            tube(m,v,last.x,last.y,last.z,point.x,point.y,point.z,0.008F,color);
            last=point;
        }
    }

    private static void tube(Matrix4f m, VertexConsumer v, float ax,float ay,float az,float bx,float by,float bz,float radius,int color) {
        Vector3f axis=new Vector3f(bx-ax,by-ay,bz-az);
        if(axis.lengthSquared()<1.0E-8F) return;
        axis.normalize();
        Vector3f u=new Vector3f(axis).cross(Math.abs(axis.y)<0.9F?new Vector3f(0,1,0):new Vector3f(1,0,0)).normalize();
        Vector3f w=new Vector3f(axis).cross(u).normalize();
        for(int side=0;side<8;side++) {
            float a=side*MathHelper.TAU/8.0F,b=(side+1)*MathHelper.TAU/8.0F;
            float x1=(u.x*MathHelper.cos(a)+w.x*MathHelper.sin(a))*radius;
            float y1=(u.y*MathHelper.cos(a)+w.y*MathHelper.sin(a))*radius;
            float z1=(u.z*MathHelper.cos(a)+w.z*MathHelper.sin(a))*radius;
            float x2=(u.x*MathHelper.cos(b)+w.x*MathHelper.sin(b))*radius;
            float y2=(u.y*MathHelper.cos(b)+w.y*MathHelper.sin(b))*radius;
            float z2=(u.z*MathHelper.cos(b)+w.z*MathHelper.sin(b))*radius;
            quad(m,v,ax+x1,ay+y1,az+z1,bx+x1,by+y1,bz+z1,bx+x2,by+y2,bz+z2,ax+x2,ay+y2,az+z2,color);
            quad(m,v,ax,ay,az,ax+x2,ay+y2,az+z2,ax+x1,ay+y1,az+z1,ax,ay,az,color);
            quad(m,v,bx,by,bz,bx+x1,by+y1,bz+z1,bx+x2,by+y2,bz+z2,bx,by,bz,color);
        }
    }

    private static void box(Matrix4f m, VertexConsumer v, float x1,float y1,float z1,float x2,float y2,float z2,int color) {
        quad(m,v,x1,y1,z1,x2,y1,z1,x2,y2,z1,x1,y2,z1,color);
        quad(m,v,x2,y1,z2,x1,y1,z2,x1,y2,z2,x2,y2,z2,color);
        quad(m,v,x1,y1,z2,x1,y1,z1,x1,y2,z1,x1,y2,z2,color);
        quad(m,v,x2,y1,z1,x2,y1,z2,x2,y2,z2,x2,y2,z1,color);
        quad(m,v,x1,y2,z1,x2,y2,z1,x2,y2,z2,x1,y2,z2,color);
        quad(m,v,x1,y1,z2,x2,y1,z2,x2,y1,z1,x1,y1,z1,color);
    }

    private static void quad(Matrix4f m, VertexConsumer v, float ax,float ay,float az,float bx,float by,float bz,
                             float cx,float cy,float cz,float dx,float dy,float dz,int color) {
        float nx=(by-ay)*(cz-az)-(bz-az)*(cy-ay);
        float ny=(bz-az)*(cx-ax)-(bx-ax)*(cz-az);
        float nz=(bx-ax)*(cy-ay)-(by-ay)*(cx-ax);
        float length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        float light=length<1.0E-7F?0.8F:0.63F+0.27F*Math.abs(ny/length)+0.10F*Math.abs(nx/length);
        int shade=(color&0xFF000000)|((int)(((color>>16)&255)*light)<<16)
                |((int)(((color>>8)&255)*light)<<8)|(int)((color&255)*light);
        v.vertex(m,ax,ay,az).color(shade);v.vertex(m,bx,by,bz).color(shade);v.vertex(m,cx,cy,cz).color(shade);
        v.vertex(m,ax,ay,az).color(shade);v.vertex(m,cx,cy,cz).color(shade);v.vertex(m,dx,dy,dz).color(shade);
    }

    public static final class State extends EntityRenderState {
        float yaw, wheelAngle, wheelie, steering, lean, terrainPitch, suspension;
        boolean parked;
        boolean handlebarHands, rightSleeve, leftSleeve;
        Identifier skin;
    }
}
