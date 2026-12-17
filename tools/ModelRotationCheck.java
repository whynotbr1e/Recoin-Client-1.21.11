import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Random;
import ru.recoin.implement.features.modules.combat.killaura.rotation.model.*;

// Run after remapJar with java -cp build/libs/RecoinDLC-1.1.jar tools/ModelRotationCheck.java
class ModelRotationCheck {
    private static void check(float yaw, float pitch, String mode, int tick) {
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || Math.abs(pitch) > 90.001f)
            throw new AssertionError(mode+" tick "+tick+" yaw="+yaw+" pitch="+pitch);
    }

    public static void main(String[] args) throws Exception {
        byte[] bytes;
        try (var input = HolyFakeNetwork.class.getResourceAsStream("/assets/recoin/holyfake/brain.bin")) {
            if (input == null) throw new AssertionError("Missing HolyFake weights");
            bytes = input.readAllBytes();
        }
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (!hash.equals("7c4859d89dfa8874e6b5bc5a2cd3746a447722c8a77166fb60342bbcda711bdf"))
            throw new AssertionError("Unexpected HolyFake weights: "+hash);
        try {
            HolyFakeNetwork.read(new ByteArrayInputStream(bytes, 0, bytes.length-1));
            throw new AssertionError("Truncated model accepted");
        } catch (IOException expected) {
            // The decoder must reject an incomplete weight matrix.
        }
        var holyFake = new HolyFakeController(HolyFakeNetwork.bundled(), new Random(7));
        var one = new FunTimeOne(new Random(5));
        var two = new FunTimeTwo(new Random(3));
        float[] a = {0,0}, b = {0,0};
        var c = new RotationPair(0,0);
        int misses = 0;
        for (int tick=0; tick<20_000; tick++) {
            if (tick%999==0) {
                holyFake.reset(0, 0);
                one.reset(0, 0);
                two.reset();
            }
            float gcd = switch (tick%4) {
                case 0 -> 0;
                case 1 -> .0096f;
                case 2 -> .6144f;
                default -> .15f;
            };
            double offset = Math.sin(tick*.07)*3;
            double[] box = {offset-.3,-1.62,1.7,offset+.3,.18,2.3};
            one.allowMiss(tick%77!=0);
            int lead = tick%11;
            a = holyFake.step(a[0],a[1],box,gcd,tick%2==0,lead,3);
            b = one.step(b[0],b[1],box,gcd,lead,3);
            float yaw = (float)Math.toDegrees(Math.atan2(-offset,2));
            c = two.step(c.yaw(),c.pitch(),new TargetFrame(yaw,8,-5,35,yaw,15,tick%5==1),lead<=4,lead==0,gcd);
            check(a[0],a[1],"HolyFake",tick);
            check(b[0],b[1],"FunTime 1",tick);
            check(c.yaw(),c.pitch(),"FunTime 2",tick);
            if (lead==0) {
                holyFake.onAttack();
                if (one.missCycle()) { one.onMiss(); misses++; }
                else one.onAttack();
                two.onAttack();
            }
            if (tick%200==0) {
                holyFake.retarget();
                one.retarget();
                two.reset();
            }
        }
        System.out.println("OK: HolyFake SHA-256 "+hash+", 20000 steps per mode, "+misses+" miss cycles");
    }
}
