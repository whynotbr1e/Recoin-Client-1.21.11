package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;

final class MenuCat {
    private static final float UNIT = 4.0F;
    private static final float WALK_SPEED = 95.0F;
    private static final float TAP_TIME = 0.42F;
    private static final int TAPS = 2;
    private static final float HALF_WIDTH = 7.0F;
    private static final float HEIGHT = 13.0F;
    private static final int FUR = 0xFFF5A64A;
    private static final int FUR_DARK = 0xFFD9822B;
    private static final int FUR_LIGHT = 0xFFFFD9A0;
    private static final int PINK = 0xFFFF8FA3;
    private static final int EYE = 0xFF2B2118;
    private static final int WHISKER = 0x99FFFFFF;
    private static final int HEART = 0xFFFF5C7A;

    private final Random random = new Random();
    private final List<float[]> hearts = new ArrayList<>();
    private State state = State.WALK;
    private boolean spawned;
    private float x;
    private float y;
    private float facing = 1.0F;
    private int surface = -1;
    private float timer;
    private float targetX;
    private float walkPhase;
    private float tailPhase;
    private float blink = 2.0F;
    private float squash;
    private float fromX;
    private float fromY;
    private float arc;
    private float jumpDuration;
    private float pendingX;
    private int jumpSurface;
    private int tapsDone;
    private float scale = 1.0F;

    void update(MenuKit kit, List<Platform> platforms, float floor, int width, int mouseX, float dt, IntConsumer poke) {
        scale = kit.s(1.0F);
        if (!spawned) {
            spawned = true;
            x = -kit.s(40.0F);
            y = floor;
            targetX = kit.x(420.0F + random.nextFloat() * 300.0F);
        }
        if (surface >= platforms.size()) surface = -1;
        tailPhase += dt * (state == State.WALK ? 7.0F : 3.0F);
        squash = Math.max(0.0F, squash - dt * 5.0F);
        blink -= dt;
        if (blink < -0.12F) blink = 1.5F + random.nextFloat() * 3.5F;
        for (float[] heart : hearts) {
            heart[1] -= kit.s(32.0F) * dt;
            heart[2] -= dt;
        }
        hearts.removeIf(heart -> heart[2] <= 0.0F);

        switch (state) {
            case IDLE -> {
                y = surfaceY(platforms, floor, surface);
                facing = mouseX >= x ? 1.0F : -1.0F;
                timer -= dt;
                if (timer <= 0.0F) chooseNext(kit, platforms, floor, width);
            }
            case WALK -> {
                y = surfaceY(platforms, floor, surface);
                float step = kit.s(WALK_SPEED) * dt;
                float distance = targetX - x;
                facing = distance >= 0.0F ? 1.0F : -1.0F;
                walkPhase += dt * 11.0F;
                if (Math.abs(distance) <= step) {
                    x = targetX;
                    idle(0.4F + random.nextFloat() * 1.2F);
                } else {
                    x += Math.signum(distance) * step;
                }
            }
            case JUMP -> {
                timer += dt / jumpDuration;
                float u = Math.min(1.0F, timer);
                float toY = surfaceY(platforms, floor, jumpSurface);
                x = fromX + (pendingX - fromX) * u;
                y = fromY + (toY - fromY) * u - arc * 4.0F * u * (1.0F - u);
                if (u >= 1.0F) {
                    surface = jumpSurface;
                    y = toY;
                    squash = 1.0F;
                    idle(0.25F + random.nextFloat() * 0.5F);
                }
            }
            case POKE -> {
                y = surfaceY(platforms, floor, surface);
                timer += dt;
                int tap = (int) (timer / TAP_TIME);
                if (tap > tapsDone && surface >= 0) {
                    tapsDone = tap;
                    poke.accept(surface);
                }
                if (timer >= TAP_TIME * TAPS) idle(0.5F + random.nextFloat());
            }
        }
    }

    private void chooseNext(MenuKit kit, List<Platform> platforms, float floor, int width) {
        float roll = random.nextFloat();
        if (surface >= 0) {
            if (roll < 0.55F) {
                state = State.POKE;
                timer = 0.0F;
                tapsDone = 0;
            } else if (roll < 0.75F) {
                walkOn(kit, platforms, width);
            } else if (random.nextBoolean()) {
                jumpTo(kit, platforms, floor, width, -1);
            } else {
                jumpTo(kit, platforms, floor, width, random.nextInt(platforms.size()));
            }
            return;
        }
        if (roll < 0.5F && !platforms.isEmpty()) {
            jumpTo(kit, platforms, floor, width, random.nextInt(platforms.size()));
        } else if (roll < 0.85F) {
            walkOn(kit, platforms, width);
        } else {
            idle(1.0F + random.nextFloat() * 2.0F);
        }
    }

    private void walkOn(MenuKit kit, List<Platform> platforms, int width) {
        targetX = standX(kit, platforms, width, surface);
        state = State.WALK;
    }

    private void jumpTo(MenuKit kit, List<Platform> platforms, float floor, int width, int target) {
        pendingX = standX(kit, platforms, width, target);
        jumpSurface = target;
        fromX = x;
        fromY = y;
        float rise = Math.max(0.0F, y - surfaceY(platforms, floor, target));
        arc = kit.s(35.0F) + rise * 0.35F;
        jumpDuration = 0.45F + Math.min(0.4F, rise / kit.s(1000.0F));
        facing = pendingX >= x ? 1.0F : -1.0F;
        squash = 0.7F;
        timer = 0.0F;
        state = State.JUMP;
    }

    private float standX(MenuKit kit, List<Platform> platforms, int width, int target) {
        float half = kit.s(UNIT * HALF_WIDTH);
        float start = target >= 0 ? platforms.get(target).x() : 0.0F;
        float range = target >= 0 ? platforms.get(target).width() : width;
        if (range <= half * 2.0F) return start + range / 2.0F;
        return start + half + random.nextFloat() * (range - half * 2.0F);
    }

    private void idle(float seconds) {
        state = State.IDLE;
        timer = seconds;
    }

    private static float surfaceY(List<Platform> platforms, float floor, int index) {
        return index >= 0 && index < platforms.size() ? platforms.get(index).y() : floor;
    }

    boolean pet(double mouseX, double mouseY) {
        float unit = UNIT * scale;
        if (Math.abs(mouseX - x) > HALF_WIDTH * unit || mouseY > y || mouseY < y - HEIGHT * unit) return false;
        for (int i = 0; i < 3; i++) {
            float spread = (i - 1) * unit * 3.0F;
            hearts.add(new float[]{x + spread, y - HEIGHT * unit - i * unit, 0.9F + i * 0.15F});
        }
        if (state != State.JUMP) {
            pendingX = x;
            jumpSurface = surface;
            fromX = x;
            fromY = y;
            arc = 14.0F * unit;
            jumpDuration = 0.42F;
            timer = 0.0F;
            state = State.JUMP;
        }
        return true;
    }

    void render(MenuKit kit, MatrixStack matrix) {
        boolean sitting = state == State.IDLE || state == State.POKE;
        boolean flying = state == State.JUMP;
        float tap = state == State.POKE ? Math.abs((float) Math.sin(timer / TAP_TIME * Math.PI)) : 0.0F;
        float bob = state == State.WALK ? (float) Math.abs(Math.sin(walkPhase)) * 0.3F : 0.0F;

        float tailBase = sitting ? -2.0F : -6.0F;
        for (int i = 0; i < 5; i++) {
            float wave = (float) Math.sin(tailPhase + i * 0.8F) * i * 0.28F;
            part(kit, matrix, -5.2F - i * 1.05F + wave * 0.3F, tailBase - i * 1.05F + wave, 1.5F, 1.5F, 0.7F, i >= 3 ? FUR_DARK : FUR);
        }

        if (sitting) {
            part(kit, matrix, -5.5F, -6.8F, 7.5F, 6.8F, 2.6F, FUR);
            part(kit, matrix, -3.0F, -5.6F, 1.0F, 1.8F, 0.4F, FUR_DARK);
            part(kit, matrix, -4.8F, -4.9F, 1.0F, 1.8F, 0.4F, FUR_DARK);
            part(kit, matrix, -5.2F, -1.4F, 3.6F, 1.4F, 0.7F, FUR_LIGHT);
            part(kit, matrix, -0.4F, -3.2F, 1.3F, 3.2F, 0.5F, FUR_DARK);
            part(kit, matrix, 1.2F, -3.6F - tap * 2.6F, 1.3F, 3.6F, 0.6F, tap > 0.0F ? FUR_LIGHT : FUR);
        } else {
            float swing = flying ? 1.2F : (float) Math.sin(walkPhase) * 1.1F;
            legs(kit, matrix, swing, flying);
            part(kit, matrix, -5.0F, -7.3F - bob, 8.6F, 4.6F, 1.9F, FUR);
            part(kit, matrix, -3.2F, -7.3F - bob, 1.0F, 1.7F, 0.4F, FUR_DARK);
            part(kit, matrix, -1.3F, -7.3F - bob, 1.0F, 1.7F, 0.4F, FUR_DARK);
            part(kit, matrix, 0.6F, -7.3F - bob, 1.0F, 1.7F, 0.4F, FUR_DARK);
        }

        float headX = sitting ? 0.2F : 1.9F;
        float headY = (sitting ? -10.9F : -11.3F) - bob - tap * 0.3F;
        part(kit, matrix, headX + 0.3F, headY - 1.5F, 1.8F, 2.4F, 0.5F, FUR);
        part(kit, matrix, headX + 4.2F, headY - 1.5F, 1.8F, 2.4F, 0.5F, FUR);
        part(kit, matrix, headX + 0.75F, headY - 0.9F, 0.9F, 1.3F, 0.3F, PINK);
        part(kit, matrix, headX + 4.65F, headY - 0.9F, 0.9F, 1.3F, 0.3F, PINK);
        part(kit, matrix, headX, headY, 6.3F, 5.2F, 2.2F, FUR);
        part(kit, matrix, headX + 1.6F, headY + 2.6F, 3.1F, 2.3F, 1.1F, FUR_LIGHT);
        part(kit, matrix, headX - 0.2F, headY + 4.9F, 5.2F, 0.7F, 0.3F, MenuKit.ACCENT);
        float eyeHeight = blink < 0.0F ? 0.22F : 1.25F;
        float eyeY = headY + 1.5F + (1.25F - eyeHeight) / 2.0F;
        part(kit, matrix, headX + 1.3F, eyeY, 0.95F, eyeHeight, 0.3F, EYE);
        part(kit, matrix, headX + 4.05F, eyeY, 0.95F, eyeHeight, 0.3F, EYE);
        part(kit, matrix, headX + 2.8F, headY + 3.05F, 0.75F, 0.5F, 0.2F, PINK);
        part(kit, matrix, headX - 1.0F, headY + 3.2F, 2.0F, 0.14F, 0.0F, WHISKER);
        part(kit, matrix, headX + 5.3F, headY + 3.2F, 2.0F, 0.14F, 0.0F, WHISKER);

        float unit = UNIT * scale;
        for (float[] heart : hearts) {
            int color = MenuKit.mix(HEART & 0x00FFFFFF, HEART, Math.min(1.0F, heart[2] * 2.0F));
            float size = unit * 0.9F;
            kit.rect(matrix, heart[0] - size, heart[1], size, size, size * 0.45F, color, 0);
            kit.rect(matrix, heart[0], heart[1], size, size, size * 0.45F, color, 0);
            kit.rect(matrix, heart[0] - size * 0.6F, heart[1] + size * 0.55F, size * 1.2F, size, size * 0.35F, color, 0);
        }
    }

    private void legs(MenuKit kit, MatrixStack matrix, float swing, boolean flying) {
        float lift = flying ? 0.8F : 0.0F;
        part(kit, matrix, -4.4F - swing * 0.5F, -3.4F, 1.3F, 3.4F - lift, 0.5F, FUR_DARK);
        part(kit, matrix, -2.6F + swing * 0.5F, -3.4F, 1.3F, 3.4F - lift, 0.5F, FUR);
        part(kit, matrix, 0.3F + swing * 0.5F, -3.4F, 1.3F, 3.4F - lift, 0.5F, FUR_DARK);
        part(kit, matrix, 2.0F - swing * 0.5F, -3.4F, 1.3F, 3.4F - lift, 0.5F, FUR);
    }

    private void part(MenuKit kit, MatrixStack matrix, float dx, float dy, float w, float h, float radius, int color) {
        float unit = UNIT * scale;
        float vertical = 1.0F - squash * 0.22F;
        float horizontal = 1.0F + squash * 0.12F;
        float width = w * unit * horizontal;
        float offset = dx * unit * horizontal;
        float drawX = facing > 0.0F ? x + offset : x - offset - width;
        kit.rect(matrix, drawX, y + dy * unit * vertical, width, h * unit * vertical, radius * unit, color, 0);
    }

    record Platform(float x, float y, float width) { }

    private enum State {
        IDLE, WALK, JUMP, POKE
    }
}
