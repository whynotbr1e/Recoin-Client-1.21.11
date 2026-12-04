package ru.recoin.common.script.adapter;

import hex.script.api.Entities;
import hex.script.api.Inventory;
import hex.script.api.Player;
import hex.script.api.World;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.Heightmap;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Arrays;
import java.util.List;

public final class ScriptWorld {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static final int[] NONE = new int[0];

    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private final Reference2ObjectOpenHashMap<Block, String> ids = new Reference2ObjectOpenHashMap<>();
    private final Object2ObjectOpenHashMap<String, Block> blocks = new Object2ObjectOpenHashMap<>();
    private int[] found = NONE;

    private final World world = new World(this::block, this::number, this::flag, this::dimension, this::ray,
            this::query, this::match, this::scan, this::find, this::column);
    private final Inventory inventory = new Inventory(this::slot, this::inventoryNumber, this::cooldown, this::scanInventory);
    private final Player player;

    public ScriptWorld(Entities entities) {
        this.player = new Player(this::playerNumber, this::playerFlag, this::playerName, this::playerPosition, this::collide, inventory, entities);
    }

    public World world() {
        return world;
    }

    public Inventory inventory() {
        return inventory;
    }

    public Player player() {
        return player;
    }

    private boolean playerFlag(int query) {
        if (mc.player == null) return false;
        return switch (query) {
            case 1 -> mc.player.isOnGround();
            case 2 -> mc.player.isSneaking();
            case 3 -> mc.player.isSprinting();
            case 4 -> mc.player.isTouchingWater();
            case 5 -> mc.player.getAbilities().flying;
            case 6 -> mc.player.isCreative();
            case 7 -> mc.player.isSpectator();
            case 8 -> mc.player.isGliding();
            case 9 -> mc.player.isUsingItem();
            case 10 -> mc.player.input != null && mc.player.input.getMovementInput().lengthSquared() > 0.0F;
            case 11 -> mc.player.getMainArm() == Arm.LEFT;
            case 12 -> mc.player.hasVehicle();
            case 13 -> mc.player.isUsingItem() && mc.player.getActiveHand() == Hand.OFF_HAND;
            default -> true;
        };
    }

    private String playerName() {
        return mc.player == null ? "" : mc.player.getName().getString();
    }

    private double playerNumber(int query) {
        if (mc.player == null) return 0.0;
        return switch (query) {
            case 1 -> mc.player.getY();
            case 2 -> mc.player.getZ();
            case 3 -> mc.player.getYaw();
            case 4 -> mc.player.getPitch();
            case 5 -> mc.player.getHealth();
            case 6 -> mc.player.getMaxHealth();
            case 7 -> mc.player.getAbsorptionAmount();
            case 8 -> mc.player.getHungerManager().getFoodLevel();
            case 9 -> mc.player.getHungerManager().getSaturationLevel();
            case 10 -> mc.player.experienceProgress;
            case 11 -> mc.player.experienceLevel;
            case 12 -> mc.player.getAir();
            case 13 -> mc.player.getVelocity().x;
            case 14 -> mc.player.getVelocity().y;
            case 15 -> mc.player.getVelocity().z;
            case 16 -> mc.player.fallDistance;
            case 17 -> mc.player.getId();
            case 18 -> mc.player.getItemUseTime();
            default -> mc.player.getX();
        };
    }

    private double[] playerPosition(float delta) {
        if (mc.player == null) return null;
        return new double[]{
                mc.player.lastX + (mc.player.getX() - mc.player.lastX) * delta,
                mc.player.lastY + (mc.player.getY() - mc.player.lastY) * delta,
                mc.player.lastZ + (mc.player.getZ() - mc.player.lastZ) * delta
        };
    }

    private double[] collide(double x, double y, double z) {
        if (mc.player == null || mc.world == null) return null;
        Vec3d movement = new Vec3d(x, y, z);
        Box box = mc.player.getBoundingBox();
        List<VoxelShape> collisions = mc.world.getEntityCollisions(mc.player, box.stretch(movement));
        Vec3d result = Entity.adjustMovementForCollisions(mc.player, movement, box, mc.world, collisions);
        return new double[]{result.x, result.y, result.z};
    }

    private int inventoryNumber(int query) {
        if (mc.player == null) return 0;
        return switch (query) {
            case 1 -> mc.player.currentScreenHandler != mc.player.playerScreenHandler ? 1 : 0;
            case 2 -> mc.player.currentScreenHandler.syncId;
            default -> mc.player.getInventory().getSelectedSlot();
        };
    }

    private hex.script.api.Item slot(int index) {
        if (mc.player == null) return new hex.script.api.Item();
        ItemStack stack;
        if (index == 40) stack = mc.player.getOffHandStack();
        else if (index >= 36) stack = mc.player.getEquippedStack(ARMOR[index - 36]);
        else stack = mc.player.getInventory().getStack(index);
        return ScriptItems.of(stack);
    }

    private int scanInventory(int mode, String id) {
        if (mc.player == null) return mode != 1 && mode != 2 ? 0 : -1;
        PlayerInventory inventory = mc.player.getInventory();
        if (mode == 3) {
            int free = 0;
            for (int i = 0; i < 36; i++) if (inventory.getStack(i).isEmpty()) free++;
            return free;
        }
        net.minecraft.item.Item item = ScriptItems.item(id);
        if (item == null) return mode == 0 ? 0 : -1;
        int end = mode == 2 ? 9 : 41;
        int count = 0;
        for (int i = 0; i < end; i++) {
            ItemStack stack = stackAt(inventory, i);
            if (stack.isEmpty() || stack.getItem() != item) continue;
            if (mode != 0) return i;
            count += stack.getCount();
        }
        return mode == 0 ? count : -1;
    }

    private ItemStack stackAt(PlayerInventory inventory, int index) {
        if (index == 40) return mc.player.getOffHandStack();
        if (index >= 36) return mc.player.getEquippedStack(ARMOR[index - 36]);
        return inventory.getStack(index);
    }

    private float cooldown(String id) {
        if (mc.player == null) return 0.0F;
        ItemStack stack = ScriptItems.byId(id);
        if (stack.isEmpty()) return 0.0F;
        ItemCooldownManager manager = mc.player.getItemCooldownManager();
        ItemCooldownManager.Entry entry = manager.entries.get(manager.getGroup(stack));
        return entry == null ? 0.0F : Math.max(0.0F, entry.endTick() - manager.tick);
    }

    private double number(int query) {
        if (mc.world == null) return 0.0;
        return switch (query) {
            case 1 -> mc.world.getTime();
            case 2 -> mc.world.getBottomY();
            case 3 -> mc.world.getTopYInclusive();
            default -> mc.world.getTimeOfDay() % 24000L;
        };
    }

    private boolean flag(int query) {
        if (mc.world == null) return false;
        return switch (query) {
            case 1 -> mc.world.isRaining();
            case 2 -> mc.world.isThundering();
            default -> true;
        };
    }

    private String dimension() {
        return mc.world == null ? "" : String.valueOf(mc.world.getRegistryKey().getValue());
    }

    private double[] ray(double distance, boolean liquids) {
        if (mc.player == null || mc.world == null) return null;
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(mc.player.getRotationVec(1.0F).multiply(Math.max(0.0, distance)));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE,
                liquids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE, mc.player));
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        return new double[]{pos.getX(), pos.getY(), pos.getZ(), hit.getSide().ordinal()};
    }

    private hex.script.api.Block block(int x, int y, int z) {
        hex.script.api.Block block = new hex.script.api.Block();
        ClientWorld level = mc.world;
        if (level == null) return block;
        BlockPos.Mutable pos = cursor.set(x, y, z);
        BlockState state = level.getBlockState(pos);
        block.set(id(state.getBlock()), x, y, z, state.getHardness(level, pos), state.isAir(),
                !state.getCollisionShape(level, pos).isEmpty(), !state.getFluidState().isEmpty(), state.isReplaceable());
        return block;
    }

    private boolean match(int x, int y, int z, String id) {
        Block target = lookup(id);
        return mc.world != null && target != null && mc.world.getBlockState(cursor.set(x, y, z)).getBlock() == target;
    }

    private boolean query(int x, int y, int z, int kind) {
        return mc.world != null && test(mc.world.getBlockState(cursor.set(x, y, z)), kind, x, y, z);
    }

    private boolean test(BlockState state, int kind, int x, int y, int z) {
        return switch (kind) {
            case 1 -> !state.getCollisionShape(mc.world, cursor.set(x, y, z)).isEmpty();
            case 2 -> !state.getFluidState().isEmpty();
            case 3 -> state.isReplaceable();
            default -> state.isAir();
        };
    }

    private int column(int x, int z, int query) {
        ClientWorld level = mc.world;
        if (level == null) return 0;
        WorldChunk chunk = chunk(level, ChunkSectionPos.getSectionCoord(x), ChunkSectionPos.getSectionCoord(z));
        if (query == 1) return chunk == null ? 0 : 1;
        return chunk == null ? level.getBottomY() : chunk.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x & 15, z & 15);
    }

    private WorldChunk chunk(ClientWorld level, int chunkX, int chunkZ) {
        return level.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) instanceof WorldChunk chunk ? chunk : null;
    }

    private boolean[] scan(int x, int y, int z, int radius, int kind, boolean[] into) {
        int r = radius < 0 ? 0 : Math.min(radius, 32);
        int side = r * 2 + 1;
        int volume = side * side * side;
        boolean[] result = into != null && into.length >= volume ? into : new boolean[volume];
        ClientWorld level = mc.world;
        Arrays.fill(result, 0, volume, level != null && test(Blocks.AIR.getDefaultState(), kind, x, y, z));
        if (level == null) return result;
        int minX = x - r, minY = y - r, minZ = z - r, maxX = x + r, maxZ = z + r;
        int fromY = Math.max(level.getBottomY(), minY);
        int toY = Math.min(level.getTopYInclusive(), y + r);
        if (fromY > toY) return result;
        for (int cx = ChunkSectionPos.getSectionCoord(minX); cx <= ChunkSectionPos.getSectionCoord(maxX); cx++) {
            int baseX = ChunkSectionPos.getBlockCoord(cx);
            int startX = Math.max(minX, baseX), endX = Math.min(maxX, baseX + 15);
            for (int cz = ChunkSectionPos.getSectionCoord(minZ); cz <= ChunkSectionPos.getSectionCoord(maxZ); cz++) {
                WorldChunk chunk = chunk(level, cx, cz);
                if (chunk == null) continue;
                int baseZ = ChunkSectionPos.getBlockCoord(cz);
                int startZ = Math.max(minZ, baseZ), endZ = Math.min(maxZ, baseZ + 15);
                ChunkSection[] sections = chunk.getSectionArray();
                int first = Math.max(0, chunk.getSectionIndex(fromY));
                int last = Math.min(sections.length - 1, chunk.getSectionIndex(toY));
                for (int index = first; index <= last; index++) {
                    ChunkSection section = sections[index];
                    if (section == null || section.isEmpty()) continue;
                    int baseY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(index));
                    int startY = Math.max(fromY, baseY), endY = Math.min(toY, baseY + 15);
                    for (int by = startY; by <= endY; by++) {
                        int row = (by - minY) * side;
                        for (int bz = startZ; bz <= endZ; bz++) {
                            int offset = (row + bz - minZ) * side - minX;
                            for (int bx = startX; bx <= endX; bx++) {
                                result[offset + bx] = test(section.getBlockState(bx & 15, by & 15, bz & 15), kind, bx, by, bz);
                            }
                        }
                    }
                }
            }
        }
        return result;
    }

    private int[] find(int x, int y, int z, int radius, String id, int limit) {
        ClientWorld level = mc.world;
        Block target = lookup(id);
        int max = Math.min(limit, 65536);
        if (level == null || target == null || max <= 0) return NONE;
        int r = radius < 0 ? 0 : Math.min(radius, 64);
        int minX = x - r, maxX = x + r, minZ = z - r, maxZ = z + r;
        int fromY = Math.max(level.getBottomY(), y - r);
        int toY = Math.min(level.getTopYInclusive(), y + r);
        if (fromY > toY) return NONE;
        int count = 0;
        for (int cx = ChunkSectionPos.getSectionCoord(minX); cx <= ChunkSectionPos.getSectionCoord(maxX); cx++) {
            int baseX = ChunkSectionPos.getBlockCoord(cx);
            int startX = Math.max(minX, baseX), endX = Math.min(maxX, baseX + 15);
            for (int cz = ChunkSectionPos.getSectionCoord(minZ); cz <= ChunkSectionPos.getSectionCoord(maxZ); cz++) {
                WorldChunk chunk = chunk(level, cx, cz);
                if (chunk == null) continue;
                int baseZ = ChunkSectionPos.getBlockCoord(cz);
                int startZ = Math.max(minZ, baseZ), endZ = Math.min(maxZ, baseZ + 15);
                ChunkSection[] sections = chunk.getSectionArray();
                int first = Math.max(0, chunk.getSectionIndex(fromY));
                int last = Math.min(sections.length - 1, chunk.getSectionIndex(toY));
                for (int index = first; index <= last; index++) {
                    ChunkSection section = sections[index];
                    if (section == null || section.isEmpty()) continue;
                    int baseY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(index));
                    int startY = Math.max(fromY, baseY), endY = Math.min(toY, baseY + 15);
                    for (int by = startY; by <= endY; by++) {
                        for (int bz = startZ; bz <= endZ; bz++) {
                            for (int bx = startX; bx <= endX; bx++) {
                                if (section.getBlockState(bx & 15, by & 15, bz & 15).getBlock() != target) continue;
                                int offset = count * 3;
                                grow(offset + 3);
                                found[offset] = bx;
                                found[offset + 1] = by;
                                found[offset + 2] = bz;
                                if (++count >= max) return Arrays.copyOf(found, count * 3);
                            }
                        }
                    }
                }
            }
        }
        return count == 0 ? NONE : Arrays.copyOf(found, count * 3);
    }

    private void grow(int size) {
        if (found.length >= size) return;
        int capacity = Math.max(768, found.length * 2);
        while (capacity < size) capacity *= 2;
        found = Arrays.copyOf(found, capacity);
    }

    private String id(Block block) {
        String cached = ids.get(block);
        if (cached != null) return cached;
        String value = String.valueOf(Registries.BLOCK.getId(block));
        ids.put(block, value);
        return value;
    }

    private Block lookup(String id) {
        if (id == null || id.isEmpty()) return null;
        Block cached = blocks.get(id);
        if (cached != null || blocks.containsKey(id)) return cached;
        Identifier identifier = Identifier.tryParse(id.indexOf(':') < 0 ? "minecraft:" + id : id);
        Block block = identifier == null ? null : Registries.BLOCK.getOptionalValue(identifier).orElse(null);
        if (blocks.size() < 256) blocks.put(id, block);
        return block;
    }
}
