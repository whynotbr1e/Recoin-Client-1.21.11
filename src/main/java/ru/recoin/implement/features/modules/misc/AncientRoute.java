package ru.recoin.implement.features.modules.misc;

import java.util.*;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

// Per-search cache: world changes after each mining action.
final class AncientRoute {
    private final ClientWorld world;
    private final Map<BlockPos,Integer> blocks = new HashMap<>();
    private final Map<BlockPos,Integer> costs = new HashMap<>();
    private static final Direction[] SIDES = Direction.values();
    private record Node(BlockPos pos, Node parent, int cost, int dug, double score) {}

    AncientRoute(ClientWorld world) { this.world = world; }

    static boolean hazard(BlockState s) {
        return s.getFluidState().isIn(FluidTags.LAVA) || s.isIn(BlockTags.FIRE);
    }

    private int block(BlockPos pos) {
        Integer cached = blocks.get(pos);
        if (cached != null) return cached;
        var state = world.getBlockState(pos);
        int result;
        if (hazard(state)) result = -2;
        else if (state.isAir()) result = 0;
        else if (state.isOf(Blocks.NETHERRACK) || state.isOf(Blocks.MAGMA_BLOCK)
                || state.isOf(Blocks.NETHER_QUARTZ_ORE) || state.isOf(Blocks.NETHER_GOLD_ORE))
            result = 1 + (int)Math.ceil(2 * state.getHardness(world,pos));
        else result = -1;
        blocks.put(pos,result);
        return result;
    }

    private int cost(BlockPos p) {
        if (!world.isChunkLoaded(p) || p.getY()<1 || p.getY()>125) return -1;
        int low = block(p), high = block(p.up());
        if (low<0 || high<0 || high>0 && world.getBlockState(p.up(2)).getBlock() instanceof FallingBlock) return -1;
        for (BlockPos q : BlockPos.iterate(p.add(-1,-1,-1),p.add(1,2,1)))
            if (block(q.toImmutable()) == -2) return -1;
        return 1 + low + high;
    }

    List<BlockPos> toSite(BlockPos start, BlockPos site) {
        return search(start,site,p -> Math.max(0,Math.abs(p.getX()-site.getX())+
                Math.abs(p.getZ()-site.getZ())-1)+Math.abs(p.getY()-site.getY())
                + (p.equals(site) ? 1 : 0),6000,700);
    }

    List<BlockPos> survey(BlockPos start, BlockPos end) {
        return search(start,null,p -> p.getManhattanDistance(end),2500,200);
    }

    // Any reachable cell beyond the crater is useful. A single fixed goal can be inside lava.
    List<BlockPos> scout(BlockPos start, BlockPos preferred, int distance) {
        return search(start,null,p -> {
            double remaining = distance-Math.sqrt(p.getSquaredDistance(start));
            if (remaining<=0 && p.getY()>=6 && p.getY()<=118) return 0;
            return Math.max(1,remaining)+.65*p.getManhattanDistance(preferred);
        },2500,200);
    }

    List<BlockPos> toDebris(BlockPos start, BlockPos ore) {
        return search(start,ore,p -> {
            int dxz=Math.abs(p.getX()-ore.getX()) + Math.abs(p.getZ()-ore.getZ());
            int dy=ore.getY()-p.getY();
            int distance=dxz+Math.max(0,Math.max(-dy,dy-1));
            return distance==0 ? 1 : distance-1;
        },5000,400);
    }

    List<BlockPos> escape(List<BlockPos> approach, BlockPos site, double distance) {
        var cells = new ArrayList<BlockPos>();
        BlockPos stand = approach.getLast();
        cells.add(stand);
        for (int i=approach.size()-2;i>=0 && cells.size()<=3*distance;i--) {
            BlockPos p = approach.get(i);
            if (p.equals(site) || p.up().equals(site) || cost(p)<0) break;
            cells.add(p);
            if (p.getSquaredDistance(site)>=distance*distance) return cells;
        }
        BlockPos farthest = Collections.max(cells,Comparator.comparingDouble(p->p.getSquaredDistance(site)));
        cells.subList(cells.indexOf(farthest)+1,cells.size()).clear();
        List<BlockPos> extra = search(farthest,site,
                p -> Math.max(0,distance-Math.sqrt(p.getSquaredDistance(site))),4000,(int)Math.ceil(8*distance));
        if (extra.isEmpty()) return List.of();
        cells.addAll(extra.subList(1,extra.size()));
        return cells;
    }

    private List<BlockPos> search(BlockPos start, BlockPos avoid, ToDoubleFunction<BlockPos> estimate,
                                  int budget, int digBudget) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<BlockPos,Integer> best = new HashMap<>();
        open.add(new Node(start,null,0,0,0));
        best.put(start,0);
        while (!open.isEmpty() && budget-- > 0) {
            Node n = open.remove();
            if (n.cost != best.get(n.pos)) continue;
            if (estimate.applyAsDouble(n.pos)<=0) {
                List<BlockPos> path = new ArrayList<>();
                for (Node current=n;current!=null;current=current.parent) path.add(current.pos);
                Collections.reverse(path);
                return path;
            }
            for (Direction side : SIDES) {
                BlockPos next = n.pos.offset(side);
                if (avoid!=null && (next.equals(avoid) || next.up().equals(avoid))) continue;
                int step = costs.computeIfAbsent(next,this::cost);
                if (step<0) continue;
                int cost = n.cost + step;
                if (cost>=best.getOrDefault(next,Integer.MAX_VALUE)) continue;
                int dug = n.dug + (block(next)>0 ? 1:0) + (block(next.up())>0 ? 1:0);
                if (dug>digBudget) continue;
                best.put(next,cost);
                open.add(new Node(next,n,cost,dug,cost+1.4*estimate.applyAsDouble(next)));
            }
        }
        return List.of();
    }

    static List<BlockPos> candidates(BlockPos center, List<BlockPos> blasts, double spacing) {
        for (BlockPos blast : blasts) {
            if (Math.sqrt(blast.getSquaredDistance(center))+24 < spacing) return List.of();
        }
        List<BlockPos> result = new ArrayList<>();
        for (int x=-24;x<=24;x+=2) for (int z=-24;z<=24;z+=2) for (int y=-24;y<=24;y+=2) {
            if (x*x+y*y+z*z>576 || center.getY()+y<6 || center.getY()+y>118) continue;
            BlockPos pos=center.add(x,y,z);
            boolean clear=true;
            for (BlockPos blast : blasts) {
                if (blast.getSquaredDistance(pos)<spacing*spacing) { clear=false; break; }
            }
            if (clear) result.add(pos);
        }
        result.sort(Comparator.comparingDouble(p -> Math.sqrt(p.getSquaredDistance(center))
                + .5*Math.abs(p.getY()-center.getY())));
        return result;
    }

    static Deque<BlockPos> surveyPoints(BlockPos site, List<BlockPos> air, double radius, BlockPos feet) {
        Set<BlockPos> points = new LinkedHashSet<>();
        double r = Math.max(1,radius/2), d = r*Math.sqrt(.5);
        double[][] offsets = {{0,0,0},{r,0,0},{-r,0,0},{0,0,r},{0,0,-r},{0,r,0},{0,-r,0},
                {d,0,d},{d,0,-d},{-d,0,d},{-d,0,-d}};
        for (double[] offset : offsets) {
            double x=site.getX()+offset[0], y=site.getY()+offset[1], z=site.getZ()+offset[2];
            air.stream().min(Comparator.comparingDouble(p -> (p.getX()-x)*(p.getX()-x)
                    +(p.getY()-y)*(p.getY()-y)+(p.getZ()-z)*(p.getZ()-z))).ifPresent(points::add);
        }
        Deque<BlockPos> result = new ArrayDeque<>();
        while (!points.isEmpty()) {
            BlockPos prev = result.isEmpty() ? feet : result.getLast();
            BlockPos next = Collections.min(points,Comparator.comparingDouble(p->p.getSquaredDistance(prev)));
            points.remove(next);
            result.add(next);
        }
        return result;
    }
}
