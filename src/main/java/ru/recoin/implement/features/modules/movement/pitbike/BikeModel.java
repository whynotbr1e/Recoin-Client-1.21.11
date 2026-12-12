package ru.recoin.implement.features.modules.movement.pitbike;

public enum BikeModel {
    YCF("YCF Start 125 SE", "pitbike", 125, 0xFF24DAEF, 1f, 1f, 1f, 1f),
    HONDA("Honda CRF110F", "crf110", 109, 0xFFFF4549, .90f, .94f, .95f, 1.09f),
    KAWASAKI("Kawasaki KLX110R", "klx110", 112, 0xFF8CE332, .95f, 1.07f, 1.08f, 1.04f),
    YAMAHA("Yamaha TT-R110E", "ttr110", 110, 0xFF5087FF, .92f, .98f, 1.14f, 1.07f),
    M3("BMW M3 Competition", "m3", 0xFF11956F, 1.17f, 1.22f, 1.1f, 2.40f, 1.429f, .951f, .36f, 1.01f, 1.435f, 4),
    CHALLENGER("Dodge Challenger", "challenger", 0xFFF26922, 1.13f, 1.32f, .96f, 2.51f, 1.476f, .99f, .37f, 1.035f, 1.45f, 2),
    SUPRA("Toyota Supra", "supra", 0xFFFFBD12, 1.14f, 1.18f, 1.12f, 2.19f, 1.235f, .927f, .35f, .915f, 1.29f, 2),
    GTR("Nissan GT-R", "gtr", 0xFFB3BECB, 1.22f, 1.31f, 1.15f, 2.355f, 1.39f, .948f, .37f, 1f, 1.37f, 2),
    G63("Mercedes-AMG G 63", "g63", 0xFF414754, .99f, 1.20f, .85f, 2.36f, 1.445f, .99f, .46f, 1.18f, 1.98f, 4),
    LC200("Land Cruiser 200", "lc200", 0xFFF1EDDF, .91f, 1.14f, .79f, 2.475f, 1.425f, .99f, .45f, 1.19f, 1.945f, 4);

    private static final BikeModel[] MODELS = values();
    public final String title, asset;
    public final int cc, color;
    public final float speed, torque, spring, pitch;

    public final float length, axle, width, radius, hood, roof;
    public final int doorCount;

    public boolean car() { return doorCount != 0; }
    public boolean suv() { return this == G63 || this == LC200; }

    BikeModel(String title, String asset, int color, float speed, float torque, float spring,
              float length, float axle, float width, float radius, float hood, float roof, int doors) {
        this(title, asset, 0, color, speed, torque, spring, 1, length, axle, width, radius, hood, roof, doors);
    }

    BikeModel(String title, String asset, int cc, int color, float speed, float torque, float spring, float pitch) {
        this(title, asset, cc, color, speed, torque, spring, pitch, .9f, .7f, .36f, .34f, 0, 0, 0);
    }

    BikeModel(String title, String asset, int cc, int color, float speed, float torque, float spring, float pitch,
              float length, float axle, float width, float radius, float hood, float roof, int doors) {
        this.length = length;
        this.axle = axle;
        this.width = width;
        this.radius = radius;
        this.hood = hood;
        this.roof = roof;
        this.doorCount = doors;
        this.title = title;
        this.asset = asset;
        this.cc = cc;
        this.color = color;
        this.speed = speed;
        this.torque = torque;
        this.spring = spring;
        this.pitch = pitch;
    }

    public static BikeModel byId(int id) {
        return id >= 0 && id < MODELS.length ? MODELS[id] : YCF;
    }
}
