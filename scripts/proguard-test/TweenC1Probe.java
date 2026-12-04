package recoin.proguardtest;

import java.lang.reflect.*;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Arrays;

public final class TweenC1Probe {
    public static void main(String[] args) throws Exception {
        try(var loader=new URLClassLoader(new java.net.URL[]{Path.of(args[0]).toUri().toURL()},ClassLoader.getPlatformClassLoader())) {
            Class<?> type=Class.forName(args[1],true,loader);
            var constructor=type.getDeclaredConstructor(); constructor.setAccessible(true);
            Object tween=constructor.newInstance();
            Method force=Arrays.stream(type.getDeclaredMethods()).filter(m->m.getReturnType()==void.class && Arrays.equals(m.getParameterTypes(),new Class<?>[]{double.class})).findFirst().orElseThrow();
            force.setAccessible(true);
            var getters=Arrays.stream(type.getDeclaredMethods()).filter(m->m.getReturnType()==double.class && m.getParameterCount()==0).toList();
            if(getters.size()!=2) throw new IllegalStateException("Missing value/target getters");
            getters.forEach(m->m.setAccessible(true));
            double[] targets={0.0D,1.0D,-0.0D,-1.0D,Double.MIN_VALUE,Double.MAX_VALUE,Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY};
            for(int i=0;i<200_000;i++) {
                double target=targets[i%targets.length]; force.invoke(tween,target);
                for(Method getter:getters) if(Double.doubleToLongBits((double)getter.invoke(tween))!=Double.doubleToLongBits(target)) throw new IllegalStateException("Changed target bits at "+i);
            }
            System.out.println("RECOIN_TWEEN_C1_PASSED class="+type.getName()+" method="+force.getName()+" calls=200000");
        }
    }
}
