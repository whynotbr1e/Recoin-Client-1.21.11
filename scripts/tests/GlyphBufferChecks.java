import ru.recoin.api.system.font.GuiGlyphBuffer;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class GlyphBufferChecks {
    private static int checks;
    private static volatile Object sink;
    private record Glyph(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                         float u0, float v0, float u1, float v1, int color, float range) {}

    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError(label);
    }

    private static void add(GuiGlyphBuffer buffer, Glyph g) {
        buffer.add(g.x0, g.y0, g.x1, g.y1, g.x2, g.y2, g.x3, g.y3, g.u0, g.v0, g.u1, g.v1, g.color, g.range);
    }

    private static void equal(GuiGlyphBuffer buffer, List<Glyph> expected) {
        check(buffer.size() == expected.size(), "Glyph count");
        for (int i = 0; i < expected.size(); i++) {
            Glyph g = expected.get(i);
            float[] fields = {g.x0,g.y0,g.x1,g.y1,g.x2,g.y2,g.x3,g.y3,g.u0,g.v0,g.u1,g.v1};
            for (int f = 0; f < fields.length; f++)
                check(Float.floatToRawIntBits(buffer.value(i, f)) == Float.floatToRawIntBits(fields[f]), "Exact coordinate/UV bits");
            check(buffer.color(i) == g.color, "Exact ARGB bits");
            check(Float.floatToRawIntBits(buffer.value(i,13)) == Float.floatToRawIntBits(g.range), "Exact MSDF range");
        }
    }

    private static List<Glyph> oldClip(List<Glyph> input, float x, float y, float width, float height) {
        List<Glyph> output = new ArrayList<>();
        for (Glyph g : input) {
            if (Math.abs(g.x0-g.x1)>0.001F || Math.abs(g.y0-g.y3)>0.001F || g.x3<=g.x0 || g.y1<=g.y0) {
                output.add(g); continue;
            }
            float left=Math.max(g.x0,x),top=Math.max(g.y0,y),right=Math.min(g.x3,x+width),bottom=Math.min(g.y1,y+height);
            if(left>=right || top>=bottom){output.add(g);continue;}
            fragment(g,g.x0,g.y0,g.x3,top,output);
            fragment(g,g.x0,bottom,g.x3,g.y1,output);
            fragment(g,g.x0,top,left,bottom,output);
            fragment(g,right,top,g.x3,bottom,output);
        }
        return output;
    }

    private static void fragment(Glyph g,float left,float top,float right,float bottom,List<Glyph> output) {
        if(left>=right || top>=bottom)return;
        float width=g.x3-g.x0,height=g.y1-g.y0;
        float u0=g.u0+(g.u1-g.u0)*(left-g.x0)/width,u1=g.u0+(g.u1-g.u0)*(right-g.x0)/width;
        float v0=g.v0+(g.v1-g.v0)*(top-g.y0)/height,v1=g.v0+(g.v1-g.v0)*(bottom-g.y0)/height;
        output.add(new Glyph(left,top,left,bottom,right,bottom,right,top,u0,v0,u1,v1,g.color,g.range));
    }

    public static void main(String[] args) {
        Random random=new Random(0x5245434F494EL);
        GuiGlyphBuffer batch=new GuiGlyphBuffer(0);
        List<Glyph> reference=new ArrayList<>();
        for(int iteration=0;iteration<12000;iteration++) {
            float x=random.nextFloat()*100-50,y=random.nextFloat()*100-50,w=random.nextFloat()*25,h=random.nextFloat()*25;
            Glyph g=new Glyph(x,y,x,y+h,x+w,y+h,x+w,y,random.nextFloat(),random.nextFloat(),random.nextFloat(),random.nextFloat(),random.nextInt(),random.nextFloat()*16);
            if(iteration%5==0)g=new Glyph(x,y,x+0.002F,y+h,x+w,y+h,x+w,y,0,0,1,1,g.color,g.range);
            GuiGlyphBuffer actual=new GuiGlyphBuffer(0);add(actual,g);
            List<Glyph> expected=List.of(g);
            for(int clip=0;clip<3;clip++) {
                float mx=x+random.nextFloat()*w,my=y+random.nextFloat()*h,mw=random.nextFloat()*w,mh=random.nextFloat()*h;
                GuiGlyphBuffer clipped=new GuiGlyphBuffer(actual.size());
                for(int i=0;i<actual.size();i++)clipped.addOutside(actual,i,mx,my,mw,mh);
                expected=oldClip(expected,mx,my,mw,mh);
                equal(clipped,expected);actual=clipped;
            }
            if(iteration<1000){batch.addAll(actual);reference.addAll(expected);}
        }
        GuiGlyphBuffer copied=new GuiGlyphBuffer(batch);
        batch.clear();
        equal(copied,reference);
        check(batch.isEmpty(),"Scratch clear does not mutate submitted glyphs");
        copied.addAll(copied);
        List<Glyph> doubled=new ArrayList<>(reference);doubled.addAll(reference);equal(copied,doubled);
        System.out.println("Glyph geometry/clipping regression checks passed: "+checks);
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        for(int i=0;i<5;i++){benchmark(bean,false,500);benchmark(bean,true,500);}
        benchmark(bean,false,10000);benchmark(bean,true,10000);
    }

    private static void benchmark(com.sun.management.ThreadMXBean bean,boolean compact,int frames) {
        long thread=Thread.currentThread().threadId(),allocated=bean.getThreadAllocatedBytes(thread),start=System.nanoTime();
        GuiGlyphBuffer scratch=new GuiGlyphBuffer(400);
        for(int frame=0;frame<frames;frame++) {
            if(compact) {
                scratch.clear();
                for(int i=0;i<400;i++)scratch.add(i,2,i,14,i+6,14,i+6,2,0,0,1,1,0xFFAEFF20,4);
                sink=new GuiGlyphBuffer(scratch);
            } else {
                List<Glyph> list=new ArrayList<>(400);
                for(int i=0;i<400;i++)list.add(new Glyph(i,2,i,14,i+6,14,i+6,2,0,0,1,1,0xFFAEFF20,4));
                sink=new ArrayList<>(list);
            }
        }
        if(frames==10000)System.out.printf(java.util.Locale.ROOT,"%s: %.3f ms; %.3f MiB allocated%n",compact?"Compact glyphs":"Previous glyphs",(System.nanoTime()-start)/1e6,(bean.getThreadAllocatedBytes(thread)-allocated)/1048576.0);
    }
}
