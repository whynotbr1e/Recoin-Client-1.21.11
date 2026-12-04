package ru.recoin.implement.screens.mainmenu;

import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import ru.recoin.implement.features.modules.render.cosmetics.pet.WardrobePetModel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class RoomView {
    static final int WALL_ROWS = 4;
    static final int MAX_LEVEL = 4;
    static final int DEPTH = 6;
    static final int DOOR_Z = 3;
    static final int DOOR_ROWS = 2;
    static final float STAIR_WIDTH = 3.0F;
    static final float FLOOR_GAP = WALL_ROWS + 0.2F;

    final List<Site> sites = new ArrayList<>();
    final Map<RoomStore.Room, List<Pet>> pets = new IdentityHashMap<>();
    final Map<String, ItemStack> stacks = new HashMap<>();
    final List<Particle> particles = new ArrayList<>();
    final Resident player = new Resident("", false, 5.0F);
    final Resident altukha = new Resident("Девушка", true, 7.0F);
    final List<Resident> residents = List.of(player, altukha);
    Resident controlled = player;
    float[] floorWidths = new float[0];
    Function<String, Identifier> frameIcon = id -> null;
    RoomStore.Room active;
    String heldId;
    int outfit;
    Hit hover;
    int floors = 1;
    float night;
    float yaw = -18.0F;
    float pitch = 20.0F;
    float zoom = 40.0F;
    float centerX;
    float centerY;
    float panX;
    float panY;
    float worldX;
    float worldY;
    float houseWidth;
    float houseHeight;

    private Matrix3f rotation() {
        return new Matrix3f().rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw));
    }

    void layout(List<RoomStore.Room> rooms, int floorCount) {
        sites.clear();
        floors = floorCount;
        float widest = 0.0F;
        floorWidths = new float[floorCount];
        for (int floor = 0; floor < floorCount; floor++) {
            List<RoomStore.Room> onFloor = new ArrayList<>();
            for (RoomStore.Room room : rooms) if (room.floor == floor) onFloor.add(room);
            float x = STAIR_WIDTH;
            for (int i = 0; i < onFloor.size(); i++) {
                RoomStore.Room room = onFloor.get(i);
                sites.add(new Site(room, x, floor * FLOOR_GAP, 0.0F, i == onFloor.size() - 1));
                x += room.size;
            }
            floorWidths[floor] = x;
            widest = Math.max(widest, x);
        }
        houseWidth = widest;
        houseHeight = floorCount * FLOOR_GAP;
        worldX = widest / 2.0F;
        worldY = (houseHeight + 3.0F) / 2.0F;
    }

    float fitZoom(float width, float height) {
        Matrix3f matrix = rotation();
        float maxX = 0.0F;
        float maxY = 0.0F;
        float halfX = houseWidth / 2.0F + 3.0F;
        float halfY = (houseHeight + 4.0F) / 2.0F;
        float halfZ = DEPTH / 2.0F + 1.0F;
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                for (int c = -1; c <= 1; c += 2) {
                    Vector3f point = matrix.transform(new Vector3f(a * halfX, b * halfY, c * halfZ));
                    maxX = Math.max(maxX, Math.abs(point.x));
                    maxY = Math.max(maxY, Math.abs(point.y));
                }
            }
        }
        return Math.min(width / (maxX * 2.05F), height / (maxY * 2.05F));
    }

    private Vector3f origin(double mx, double my) {
        Matrix3f inverse = rotation().invert();
        Vector3f point = inverse.transform(new Vector3f((float) (mx - centerX - panX) / zoom, -(float) (my - centerY - panY) / zoom, 0.0F));
        return point.add(worldX, worldY, DEPTH / 2.0F);
    }

    Vector3f viewer() {
        return rotation().invert().transform(new Vector3f(0.0F, 0.0F, 1.0F));
    }

    Vector3f right() {
        return rotation().invert().transform(new Vector3f(1.0F, 0.0F, 0.0F));
    }

    Vector3f up() {
        return rotation().invert().transform(new Vector3f(0.0F, 1.0F, 0.0F));
    }

    float[] project(float x, float y, float z) {
        Vector3f point = rotation().transform(new Vector3f(x - worldX, y - worldY, z - DEPTH / 2.0F));
        return new float[]{centerX + panX + point.x * zoom, centerY + panY - point.y * zoom};
    }

    Vector3f planePoint(double mx, double my, float worldHeight) {
        Vector3f start = origin(mx, my);
        Vector3f dir = viewer();
        if (Math.abs(dir.y) < 1.0E-4F) return null;
        return new Vector3f(dir).mul((worldHeight - start.y) / dir.y).add(start);
    }

    Hit pick(double mx, double my, TopLevel top) {
        Vector3f start = origin(mx, my);
        Vector3f dir = viewer();
        Hit best = null;
        float bestT = -Float.MAX_VALUE;
        for (Site site : sites) {
            int size = site.room.size;
            for (int level = 0; level <= MAX_LEVEL && Math.abs(dir.y) > 1.0E-4F; level++) {
                float t = (site.oy + level - start.y) / dir.y;
                float x = start.x + dir.x * t - site.ox;
                float z = start.z + dir.z * t - site.oz;
                int tx = (int) Math.floor(x);
                int tz = (int) Math.floor(z);
                if (tx < 0 || tz < 0 || tx >= size || tz >= DEPTH) continue;
                if (level > 0 && top.get(site.room, tx, tz) != level) continue;
                if (t > bestT) {
                    bestT = t;
                    best = new Hit(site, tx, tz, level, -1, 0, 0);
                }
            }
            for (int side = 0; side < 3; side++) {
                if (site.wallRows(side) == 0) continue;
                boolean onX = side != 1;
                float direction = onX ? dir.x : dir.z;
                if (Math.abs(direction) < 1.0E-4F) continue;
                float plane = onX ? site.ox + (side == 0 ? 0.0F : size) : site.oz;
                float t = (plane - (onX ? start.x : start.z)) / direction;
                float wide = onX ? start.z + dir.z * t - site.oz : start.x + dir.x * t - site.ox;
                float y = start.y + dir.y * t - site.oy;
                int span = onX ? DEPTH : size;
                if (wide < 0.0F || wide >= span || y < 0.0F || y >= WALL_ROWS || t <= bestT) continue;
                int along = (int) Math.floor(wide);
                int row = (int) Math.floor(y);
                if (side == 0 && along == DOOR_Z && row < DOOR_ROWS) continue;
                bestT = t;
                best = new Hit(site, 0, 0, 0, side, along, row);
            }
        }
        return best;
    }

    interface TopLevel {
        int get(RoomStore.Room room, int x, int y);
    }

    record Hit(Site site, int x, int y, int level, int side, int along, int row) {
        boolean isWall() {
            return side >= 0;
        }
    }

    record Site(RoomStore.Room room, float ox, float oy, float oz, boolean last) {
        int wallRows(int side) {
            return side == 2 && !last ? 0 : WALL_ROWS;
        }
    }

    static final class Particle {
        float x;
        float y;
        float z;
        float vx;
        float vy;
        float vz;
        float life;
        float maxLife;
        float size;
        int color;

        Particle(float x, float y, float z, float vx, float vy, float vz, float life, float size, int color) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.life = life;
            this.maxLife = life;
            this.size = size;
            this.color = color;
        }
    }

    static final class Resident {
        final ArrayDeque<Vector3f> route = new ArrayDeque<>();
        final String name;
        final boolean slim;
        float x;
        float y;
        float z = 3.5F;
        float yaw;
        float walk;
        float wait = 1.0F;
        float petting;
        boolean moving;
        boolean sitting;
        boolean sleeping;
        float rest;
        float dance;
        float hug;
        float kiss;
        float sayTime;
        String said = "";
        Action onArrive;

        Resident(String name, boolean slim, float x) {
            this.name = name;
            this.slim = slim;
            this.x = x;
        }

        interface Action {
            void run();
        }
    }

    static final class Pet {
        final String id;
        final WardrobePetModel model;
        final float[] pose;
        float x;
        float z;
        float yaw;
        float targetX;
        float targetZ;
        float wait;
        float hop;
        float happy;
        float sleep;
        float lift;
        boolean moving;
        boolean heading;
        boolean nap;
        final ArrayDeque<float[]> path = new ArrayDeque<>();
        String activity = "idle";
        int bedX = -1;
        int bedY = -1;

        Pet(String id, WardrobePetModel model, float x, float z) {
            this.id = id;
            this.model = model;
            this.pose = model.newPose();
            this.x = x;
            this.z = z;
            this.targetX = x;
            this.targetZ = z;
        }

        boolean airborne() {
            return model.hover > 0.0F || model.kind.equals("flyer") || model.kind.equals("floater");
        }

        boolean busy() {
            return sleep > 0.0F;
        }

        void wake() {
            sleep = 0.0F;
            lift = 0.0F;
            nap = false;
            heading = false;
            bedX = -1;
            bedY = -1;
            targetX = x;
            targetZ = z;
            path.clear();
        }

        String clip() {
            if (busy() && model.hasClip(activity)) return activity;
            if (happy > 0.0F && model.hasClip("happy")) return "happy";
            if (moving && airborne() && model.hasClip("fly")) return "fly";
            if (moving && model.hasClip("walk")) return "walk";
            return "idle";
        }
    }
}
