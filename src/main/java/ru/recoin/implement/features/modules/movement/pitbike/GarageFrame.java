package ru.recoin.implement.features.modules.movement.pitbike;

import java.nio.ByteBuffer;
import java.util.*;

public record GarageFrame(long owner, List<Slot> slots) {
    public static final String PREFIX = "[RCV1]";
    private static final BikeModel[] MODELS = BikeModel.values();

    // Parked positions wrap every 2048 blocks. Resolve only near a visible owner.
    public record Slot(BikeModel model, int flags, short x, short y, short z, byte heading) {
        public boolean ridden() { return (flags & 1) != 0; }
        public static short coordinate(double value) { return (short)Math.round(value * 32); }
        public static double near(short part, double anchor) {
            return (Math.round(anchor * 32) + (short)(part - coordinate(anchor))) / 32.0;
        }
    }

    public String encode() {
        ByteBuffer out = ByteBuffer.allocate(8 + slots.size() * 8).putLong(owner);
        for (Slot s : slots) {
            out.put((byte)(s.model.ordinal() << 4 | s.flags));
            out.putShort(s.x).putShort(s.y).putShort(s.z).put(s.heading);
        }
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.array());
    }

    public static GarageFrame parse(String text) {
        if (!text.startsWith(PREFIX) || text.length() > 150) return null;
        byte[] bytes;
        try { bytes = Base64.getUrlDecoder().decode(text.substring(PREFIX.length())); }
        catch (IllegalArgumentException bad) { return null; }
        if (bytes.length < 8 || bytes.length % 8 != 0 || bytes.length > 8 + MODELS.length * 8) return null;
        ByteBuffer in = ByteBuffer.wrap(bytes);
        long owner = in.getLong();
        List<Slot> result = new ArrayList<>();
        int seen = 0;
        boolean mounted = false;
        while (in.hasRemaining()) {
            int code = Byte.toUnsignedInt(in.get()), id = code >> 4, flags = code & 15;
            if (id >= MODELS.length || (seen & (1 << id)) != 0) return null;
            seen |= 1 << id;
            Slot slot = new Slot(MODELS[id], flags, in.getShort(), in.getShort(), in.getShort(), in.get());
            if (slot.ridden() && mounted) return null;
            mounted |= slot.ridden();
            result.add(slot);
        }
        return new GarageFrame(owner, List.copyOf(result));
    }
}
