package de.teamlapen.lib.lib.util;

import com.google.common.collect.Lists;

import de.teamlapen.lib.VampLib;


import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * General Utility Class
 */
public class UtilLib {

    private final static Logger LOGGER = LogManager.getLogger();
    private final static Pattern oldFormatPattern = Pattern.compile("%[sd]");

    public static @NotNull String entityToString(@Nullable Entity e) {
        if (e == null) {
            return "Entity is null";
        }
        return e.toString();
    }

    public static boolean doesBlockHaveSolidTopSurface(@NotNull Level worldIn, @NotNull BlockPos pos) {
        return worldIn.getBlockState(pos).isFaceSturdy(worldIn, pos, Direction.UP);
    }

    /**
     * Gets players looking spot (blocks only).
     *
     * @param restriction Max distance or 0 for player reach distance or -1 for not restricted
     */
    public static @NotNull HitResult getPlayerLookingSpot(@NotNull Player player, double restriction) {
        float scale = 1.0F;
        float pitch = player.xRotO + (player.getXRot() - player.xRotO) * scale;
        float yaw = player.yRotO + (player.getYRot() - player.yRotO) * scale;
        double x = player.xo + (player.getX() - player.xo) * scale;
        double y = player.yo + (player.getY() - player.yo) * scale + 1.62D;
        double z = player.zo + (player.getZ() - player.zo) * scale;
        Vec3 vector1 = new Vec3(x, y, z);
        float cosYaw = Mth.cos(-yaw * 0.017453292F - (float) Math.PI);
        float sinYaw = Mth.sin(-yaw * 0.017453292F - (float) Math.PI);
        float cosPitch = -Mth.cos(-pitch * 0.017453292F);
        float sinPitch = Mth.sin(-pitch * 0.017453292F);
        float pitchAdjustedSinYaw = sinYaw * cosPitch;
        float pitchAdjustedCosYaw = cosYaw * cosPitch;
        double distance = 500D;
        if (restriction == 0 && player instanceof ServerPlayer serverPlayer) {
            distance = 4.5; // Default block interaction range in 1.20.1 (BLOCK_INTERACTION_RANGE attr added in 1.20.5+)
        } else if (restriction > 0) {
            distance = restriction;
        }

        Vec3 vector2 = vector1.add(pitchAdjustedSinYaw * distance, sinPitch * distance, pitchAdjustedCosYaw * distance);
        return player.getCommandSenderWorld().clip(new ClipContext(vector1, vector2, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    public static @NotNull BlockPos getRandomPosInBox(@NotNull Level w, @NotNull AABB box) {
        int x = (int) box.minX + w.random.nextInt((int) (box.maxX - box.minX) + 1);
        int z = (int) box.minZ + w.random.nextInt((int) (box.maxZ - box.minZ) + 1);
        int y = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 5;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y > box.minY && !w.getBlockState(pos).isRedstoneConductor(w, pos)) {
            pos.set(x, --y, z);
        }
        if (y < box.minY || y > box.maxY - 1) {
            pos.set(x, (int) box.minY + w.random.nextInt((int) (box.maxY - box.minY) + 1), z);
        }
        return pos.above();
    }

    public static int countPlayerLoadedChunks(@NotNull Level world) {
        List<net.minecraft.world.level.ChunkPos> chunks = Lists.newArrayList();
        int i = 0;
        for (Player player : world.players()) {
            if (!player.isSpectator()) {
                int cx = Mth.floor(player.getX() / 16.0D);
                int cz = Mth.floor(player.getZ() / 16.0D);
                for (int dx = -8; dx <= 8; ++dx) {
                    for (int dz = -8; dz <= 8; ++dz) {
                        net.minecraft.world.level.ChunkPos chunkpos = new net.minecraft.world.level.ChunkPos(dx + cx, dz + cz);
                        if (!chunks.contains(chunkpos)) {
                            ++i;
                            chunks.add(chunkpos);
                        }
                    }
                }
            }
        }
        return i;
    }

    public static <T extends Mob> @Nullable Entity spawnEntityBehindEntity(@NotNull LivingEntity entity, @NotNull EntityType<T> toSpawn, @NotNull MobSpawnType reason) {
        BlockPos behind = getPositionBehindEntity(entity, 2);
        Mob e = toSpawn.create(entity.getCommandSenderWorld());
        if (e == null) return null;
        Level level = entity.getCommandSenderWorld();
        e.setPos(behind.getX(), entity.getY(), behind.getZ());
        if (e.checkSpawnRules(level, reason) && e.checkSpawnObstruction(level)) {
            entity.getCommandSenderWorld().addFreshEntity(e);
            return e;
        } else {
            int y = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, behind).getY();
            e.setPos(behind.getX(), y, behind.getZ());
            if (e.checkSpawnRules(level, reason) && e.checkSpawnObstruction(level)) {
                level.addFreshEntity(e);
                if (level instanceof ServerLevel serverLevel) onInitialSpawn(serverLevel, e, reason);
                return e;
            }
        }
        e.remove(Entity.RemovalReason.DISCARDED);
        return null;
    }

    private static void onInitialSpawn(@NotNull ServerLevel level, Entity e, @NotNull MobSpawnType reason) {
        if (e instanceof Mob mob) {
            mob.finalizeSpawn(level, e.getCommandSenderWorld().getCurrentDifficultyAt(e.blockPosition()), reason, null, null);
        }
    }

    public static @NotNull BlockPos getPositionBehindEntity(@NotNull LivingEntity p, float distance) {
        float yaw = p.yHeadRot;
        float cosYaw = Mth.cos(-yaw * 0.017453292F - (float) Math.PI);
        float sinYaw = Mth.sin(-yaw * 0.017453292F - (float) Math.PI);
        double x = p.getX() + sinYaw * distance;
        double z = p.getZ() + cosYaw * distance;
        return new BlockPos((int) x, (int) p.getY(), (int) z);
    }

    public static boolean spawnEntityInWorld(@NotNull ServerLevel world, @NotNull AABB box, @NotNull Entity e, int maxTry, @NotNull List<? extends LivingEntity> avoidedEntities, @NotNull MobSpawnType reason) {
        if (!world.hasChunksAt((int) box.minX, (int) box.minY, (int) box.minZ, (int) box.maxX, (int) box.maxY, (int) box.maxZ)) {
            return false;
        }
        boolean flag = false;
        int i = 0;
        BlockPos backupPos = null;
        while (!flag && i++ < maxTry) {
            BlockPos c = getRandomPosInBox(world, box);
            if (world.noCollision(new AABB(c))) {
                if (world.hasChunksAt(c.getX() - 5, c.getY() - 5, c.getZ() - 5, c.getX() + 5, c.getY() + 5, c.getZ() + 5)) {
                    e.setPos(c.getX(), c.getY() + 0.2, c.getZ());
                    if (!((e instanceof Mob mob) && !(mob.checkSpawnRules(world, reason) && mob.checkSpawnObstruction(e.getCommandSenderWorld())))) {
                        backupPos = c;
                        for (LivingEntity avoided : avoidedEntities) {
                            if (!(avoided.distanceToSqr(e) < 500 && avoided.hasLineOfSight(e))) {
                                flag = true;
                            }
                        }
                    }
                }
            }
        }
        if (!flag && backupPos != null) {
            e.setPos(backupPos.getX(), backupPos.getY() + 0.2, backupPos.getZ());
            flag = true;
        }
        if (flag) {
            world.addFreshEntity(e);
            onInitialSpawn(world, e, reason);
            return true;
        }
        return false;
    }

    @Nullable
    public static Entity spawnEntityInWorld(@NotNull ServerLevel world, @NotNull AABB box, @NotNull EntityType<?> entityType, int maxTry, @NotNull List<? extends LivingEntity> avoidedEntities, @NotNull MobSpawnType reason) {
        Entity e = entityType.create(world);
        if (spawnEntityInWorld(world, box, e, maxTry, avoidedEntities, reason)) {
            return e;
        } else {
            if (e != null) e.remove(Entity.RemovalReason.DISCARDED);
            return null;
        }
    }

    public static boolean teleportTo(@NotNull Mob entity, double x, double y, double z, boolean sound) {
        double d3 = entity.getX(), d4 = entity.getY(), d5 = entity.getZ();
        entity.setPosRaw(x, y, z);
        boolean flag = false;
        BlockPos blockPos = entity.blockPosition();
        double ty = y;
        if (entity.getCommandSenderWorld().hasChunkAt(blockPos)) {
            boolean flag1 = false;
            while (!flag1 && blockPos.getY() > 0) {
                BlockState blockState = entity.getCommandSenderWorld().getBlockState(blockPos.below());
                if (blockState.blocksMotion()) flag1 = true;
                else {
                    entity.setPosRaw(x, --ty, z);
                    blockPos = blockPos.below();
                }
            }
            if (flag1) {
                entity.setPos(entity.getX(), entity.getY(), entity.getZ());
                if (entity.getCommandSenderWorld().noCollision(entity) && !entity.getCommandSenderWorld().containsAnyLiquid(entity.getBoundingBox())) {
                    flag = true;
                }
            }
        }
        if (!flag) {
            entity.setPos(d3, d4, d5);
            return false;
        } else {
            short short1 = 128;
            for (int l = 0; l < short1; ++l) {
                double d6 = l / (short1 - 1.0D);
                float f = (entity.getRandom().nextFloat() - 0.5F) * 0.2F;
                float f1 = (entity.getRandom().nextFloat() - 0.5F) * 0.2F;
                float f2 = (entity.getRandom().nextFloat() - 0.5F) * 0.2F;
                double d7 = d3 + (entity.getX() - d3) * d6 + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
                double d8 = d4 + (entity.getY() - d4) * d6 + entity.getRandom().nextDouble() * entity.getBbHeight();
                double d9 = d5 + (entity.getZ() - d5) * d6 + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
                entity.getCommandSenderWorld().addParticle(ParticleTypes.PORTAL, d7, d8, d9, f, f1, f2);
            }
            if (sound) {
                entity.getCommandSenderWorld().playLocalSound(d3, d4, d5, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1F, 1F, false);
                entity.playSound(SoundEvents.ENDERMAN_TELEPORT, 1F, 1F);
            }
            return true;
        }
    }

    public static void spawnParticles(@NotNull Level world, @NotNull ParticleOptions particle, double xCoord, double yCoord, double zCoord, double xSpeed, double ySpeed, double zSpeed, int amount, float maxOffset) {
        double x = xCoord, y = yCoord, z = zCoord;
        for (int i = 0; i < amount; i++) {
            world.addParticle(particle, x, y, z, xSpeed, ySpeed, zSpeed);
            RandomSource ran = world.random;
            x = xCoord + (ran.nextGaussian() * maxOffset);
            y = yCoord + (ran.nextGaussian() * maxOffset);
            z = zCoord + (ran.nextGaussian() * maxOffset);
        }
    }

    public static void spawnParticlesAroundEntity(@NotNull LivingEntity e, @NotNull ParticleOptions particle, double maxDistance, int amount) {
        short short1 = (short) amount;
        for (int l = 0; l < short1; ++l) {
            double d6 = l / (short1 - 1.0D) - 0.5D;
            float f = (e.getRandom().nextFloat() - 0.5F) * 0.2F;
            float f1 = (e.getRandom().nextFloat() - 0.5F) * 0.2F;
            float f2 = (e.getRandom().nextFloat() - 0.5F) * 0.2F;
            double d7 = e.getX() + maxDistance * d6 + (e.getRandom().nextDouble() - 0.5D) * e.getBbWidth() * 2.0D;
            double d8 = e.getY() + (maxDistance / 2) * d6 + e.getRandom().nextDouble() * e.getHealth();
            double d9 = e.getZ() + maxDistance * d6 + (e.getRandom().nextDouble() - 0.5D) * e.getBbWidth() * 2.0D;
            e.getCommandSenderWorld().addParticle(particle, d7, d8, d9, f, f1, f2);
        }
    }

    public static void sendMessageToAllExcept(Player player, @NotNull Component message) {
        VampLib.withServer(server -> {
            for (Player o : server.getPlayerList().getPlayers()) {
                if (!o.equals(player)) o.sendSystemMessage(message);
            }
        });
    }

    public static void sendMessageToAll(@NotNull Component message) {
        sendMessageToAllExcept(null, message);
    }

    public static boolean canReallySee(@NotNull LivingEntity entity, @NotNull LivingEntity target, boolean alsoRaytrace) {
        if (alsoRaytrace && !entity.hasLineOfSight(target)) return false;
        Vec3 look1 = new Vec3(-Math.sin(entity.yHeadRot / 180 * Math.PI), 0, Math.cos(entity.yHeadRot / 180 * Math.PI));
        Vec3 dist = new Vec3(target.getX() - entity.getX(), 0, target.getZ() - entity.getZ());
        look1 = look1.normalize();
        dist = dist.normalize();
        double alpha = Math.acos(look1.dot(dist));
        return alpha < Math.PI / 1.8;
    }

    public static void write(@NotNull CompoundTag nbt, String base, @NotNull BlockPos pos) {
        nbt.putInt(base + "_x", pos.getX());
        nbt.putInt(base + "_y", pos.getY());
        nbt.putInt(base + "_z", pos.getZ());
    }

    public static @NotNull BlockPos readPos(@NotNull CompoundTag nbt, String base) {
        return new BlockPos(nbt.getInt(base + "_x"), nbt.getInt(base + "_y"), nbt.getInt(base + "_z"));
    }

    public static String @NotNull [] prefix(String prefix, String @NotNull ... strings) {
        String[] result = new String[strings.length];
        for (int i = 0; i < strings.length; i++) result[i] = prefix + strings[i];
        return result;
    }

    public static <T> @NotNull Predicate<T> getPredicateForClass(final @NotNull Class<T> clazz) {
        return clazz::isInstance;
    }

    public static @NotNull AABB createBB(@NotNull BlockPos center, int distance, boolean fullY) {
        return new AABB(center.getX() - distance, fullY ? 0 : center.getY() - distance, center.getZ() - distance,
                center.getX() + distance, fullY ? 256 : center.getY() + distance, center.getZ() + distance);
    }

    public static boolean isNonNull(Object @NotNull ... objects) {
        for (Object o : objects) if (o == null) return false;
        return true;
    }

    public static boolean isPlayerOp(@NotNull Player player) {
        if (VampLib.getCurrentServer() == null) return false;
        return VampLib.getCurrentServer().getPlayerList().getOps().get(player.getGameProfile()) != null;
    }

    public static boolean isSameInstanceAsServer() {
        return VampLib.getCurrentServer() != null;
    }

    /** Server-side translation via language resources (not available server-side in Fabric — returns key). */
    @Nullable
    public static String translate(String key, Object @NotNull ... format) {
        // Server-side i18n not available in Fabric; return key (may be overridden by client-side logic)
        return key;
    }

    public static @NotNull VoxelShape rotateShape(@NotNull VoxelShape shape, RotationAmount rotation) {
        Set<VoxelShape> rotatedShapes = new HashSet<>();
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            x1 = (x1 * 16) - 8; x2 = (x2 * 16) - 8;
            z1 = (z1 * 16) - 8; z2 = (z2 * 16) - 8;
            if (rotation == RotationAmount.NINETY) {
                rotatedShapes.add(blockBox(8 - z1, y1 * 16, 8 + x1, 8 - z2, y2 * 16, 8 + x2));
            } else if (rotation == RotationAmount.HUNDRED_EIGHTY) {
                rotatedShapes.add(blockBox(8 - x1, y1 * 16, 8 - z1, 8 - x2, y2 * 16, 8 - z2));
            } else if (rotation == RotationAmount.TWO_HUNDRED_SEVENTY) {
                rotatedShapes.add(blockBox(8 + z1, y1 * 16, 8 - x1, 8 + z2, y2 * 16, 8 - x2));
            }
        });
        return rotatedShapes.stream().reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR)).orElseGet(() -> Block.box(0, 0, 0, 16, 16, 16));
    }

    public static @NotNull VoxelShape rollShape(@NotNull VoxelShape shape, @NotNull Direction direction) {
        Set<VoxelShape> rotatedShapes = new HashSet<>();
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            double yMin, yMax, zMin, zMax;
            y1 = (y1 * 16) - 8; y2 = (y2 * 16) - 8;
            z1 = (z1 * 16) - 8; z2 = (z2 * 16) - 8;
            switch (direction) {
                case NORTH -> {
                    z1 = 8 - z1; z2 = 8 - z2; y1 = 8 + y1; y2 = 8 + y2;
                    yMin = Math.min(y1, y2); yMax = Math.max(y1, y2);
                    zMin = Math.min(z1, z2); zMax = Math.max(z1, z2);
                    rotatedShapes.add(Block.box(x1 * 16, zMin, yMin, x2 * 16, zMax, yMax));
                }
                case SOUTH -> {
                    z1 = 8 + z1; z2 = 8 + z2; y1 = 8 - y1; y2 = 8 - y2;
                    yMin = Math.min(y1, y2); yMax = Math.max(y1, y2);
                    zMin = Math.min(z1, z2); zMax = Math.max(z1, z2);
                    rotatedShapes.add(Block.box(x1 * 16, zMin, yMin, x2 * 16, zMax, yMax));
                }
                default -> {}
            }
        });
        return rotatedShapes.stream().reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR)).orElseGet(() -> Block.box(0, 0, 0, 16, 16, 16));
    }

    public static @NotNull VoxelShape blockBox(double pX1, double pY1, double pZ1, double pX2, double pY2, double pZ2) {
        return Block.box(Math.min(pX1, pX2), Math.min(pY1, pY2), Math.min(pZ1, pZ2), Math.max(pX1, pX2), Math.max(pY1, pY2), Math.max(pZ1, pZ2));
    }

    @Nullable
    public static StructureStart getStructureStartAt(@NotNull Entity entity, @NotNull Structure s) {
        return getStructureStartAt(entity.getCommandSenderWorld(), entity.blockPosition(), s);
    }

    public static @NotNull Optional<StructureStart> getStructureStartAt(@NotNull Entity entity, @NotNull TagKey<Structure> s) {
        return getStructureStartAt(entity.getCommandSenderWorld(), entity.blockPosition(), s);
    }

    public static boolean isInsideStructure(Level w, @NotNull BlockPos p, @NotNull Structure s) {
        StructureStart start = getStructureStartAt(w, p, s);
        return start != null && start.isValid();
    }

    public static boolean isInsideStructure(Level w, @NotNull BlockPos p, @NotNull TagKey<Structure> s) {
        return getStructureStartAt(w, p, s).isPresent();
    }

    public static boolean isInsideStructure(@NotNull Entity entity, @NotNull Structure s) {
        StructureStart start = getStructureStartAt(entity, s);
        return start != null && start.isValid();
    }

    public static boolean isInsideStructure(@NotNull Entity entity, @NotNull TagKey<Structure> structures) {
        return getStructureStartAt(entity, structures).isPresent();
    }

    @Nullable
    public static StructureStart getStructureStartAt(Level level, @NotNull BlockPos pos, @NotNull Structure s) {
        if (level instanceof ServerLevel serverLevel && serverLevel.isLoaded(pos)) {
            return getStructureStartAt(serverLevel, pos, s);
        }
        return null;
    }

    public static @NotNull Optional<StructureStart> getStructureStartAt(Level level, @NotNull BlockPos pos, @NotNull TagKey<Structure> structureTag) {
        if (level instanceof ServerLevel serverLevel && serverLevel.isLoaded(pos)) {
            Registry<Structure> registry = serverLevel.registryAccess().registryOrThrow(Registries.STRUCTURE);
            return serverLevel.structureManager().startsForStructure(new net.minecraft.world.level.ChunkPos(pos), structure -> {
                return registry.getHolder(registry.getId(structure)).map(a -> a.is(structureTag)).orElse(false);
            }).stream().findFirst();
        }
        return Optional.empty();
    }

    public static @NotNull StructureStart getStructureStartAt(@NotNull ServerLevel w, @NotNull BlockPos pos, @NotNull Structure structure) {
        for (StructureStart structurestart : w.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
            if (structurestart.getBoundingBox().isInside(pos)) {
                return structurestart;
            }
        }
        return StructureStart.INVALID_START;
    }

    @Nullable
    public static CompoundTag checkNBT(@NotNull ItemStack stack) {
        if (!stack.hasTag()) stack.setTag(new CompoundTag());
        return stack.getTag();
    }

    public static float[] getColorComponents(int color) {
        int i = (color & 16711680) >> 16;
        int j = (color & 65280) >> 8;
        int k = (color & 255);
        return new float[]{i / 255.0F, j / 255.0F, k / 255.0F};
    }

    public static @NotNull int[] bbToInt(@NotNull AABB bb) {
        return new int[]{(int) bb.minX, (int) bb.minY, (int) bb.minZ, (int) bb.maxX, (int) bb.maxY, (int) bb.maxZ};
    }

    public static @NotNull int[] mbToInt(@NotNull BoundingBox bb) {
        return new int[]{bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ()};
    }

    public static @NotNull AABB intToBB(@NotNull int @NotNull [] array) {
        return new AABB(array[0], array[1], array[2], array[3], array[4], array[5]);
    }

    public static @NotNull BoundingBox intToMB(@NotNull int @NotNull [] array) {
        return new BoundingBox(array[0], array[1], array[2], array[3], array[4], array[5]);
    }

    public static @NotNull BoundingBox AABBtoMB(@NotNull AABB bb) {
        return new BoundingBox((int) bb.minX, (int) bb.minY, (int) bb.minZ, (int) bb.maxX, (int) bb.maxY, (int) bb.maxZ);
    }

    public static @NotNull AABB MBtoAABB(@NotNull BoundingBox bb) {
        return new AABB(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ());
    }

    @Nullable
    public static DyeColor getColorForItem(@NotNull Item item) {
        // Vanilla 1.20.1: check dye items by registry name pattern (e.g., minecraft:white_dye)
        ResourceLocation itemKey = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        if (itemKey != null && itemKey.getNamespace().equals("minecraft") && itemKey.getPath().endsWith("_dye")) {
            String colorName = itemKey.getPath().replace("_dye", "");
            for (DyeColor dye : DyeColor.values()) {
                if (dye.getName().equals(colorName)) return dye;
            }
        }
        LOGGER.warn("Could not determine color of {}", item);
        return null;
    }

    public static boolean isValidResourceLocation(@NotNull String loc) {
        return ResourceLocation.tryParse(loc) != null;
    }

    /** Replace an entity with a new one. Fires the respective event and adds the new entity to the level. */
    public static void replaceEntity(@NotNull LivingEntity old, @NotNull LivingEntity replacement) {
        Level w = old.getCommandSenderWorld();
        // TODO Phase 7: fire a Fabric entity conversion event if available
        old.remove(Entity.RemovalReason.DISCARDED);
        w.addFreshEntity(replacement);
    }

    @SafeVarargs
    public static <T> @NotNull Set<T> newSortedSet(T... elements) {
        Set<T> s = new LinkedHashSet<>();
        Collections.addAll(s, elements);
        return s;
    }

    public static boolean matchesItem(@NotNull Ingredient ingredient, @NotNull ItemStack searchStack) {
        return Arrays.stream(ingredient.getItems()).anyMatch(stack -> {
            if (!ItemStack.isSameItem(stack, searchStack)) return false;
            if (stack.getTag() != null) return ItemStack.isSameItemSameTags(stack, searchStack);
            return true;
        });
    }

    public enum RotationAmount {
        NINETY, HUNDRED_EIGHTY, TWO_HUNDRED_SEVENTY
    }

    public static int countItemWithNBT(@NotNull Inventory inventory, @NotNull ItemStack stack) {
        int i = 0;
        for (int j = 0; j < inventory.getContainerSize(); ++j) {
            ItemStack itemstack = inventory.getItem(j);
            if (ItemStack.isSameItem(itemstack, stack) && ItemStack.isSameItemSameTags(itemstack, stack)) {
                i += itemstack.getCount();
            }
        }
        return i;
    }

    public static @NotNull ResourceLocation amend(@NotNull ResourceLocation original, String amendment) {
        return new ResourceLocation(original.getNamespace(), original.getPath() + amendment);
    }

    public static void forEachBlockPos(AABB area, Consumer<BlockPos> action) {
        for (double x = area.minX; x <= area.maxX; x++) {
            for (double y = area.minY; y <= area.maxY; y++) {
                for (double z = area.minZ; z <= area.maxZ; z++) {
                    action.accept(new BlockPos((int) x, (int) y, (int) z));
                }
            }
        }
    }

    public static float horizontalDistance(BlockPos pos1, BlockPos pos2) {
        int i = pos2.getX() - pos1.getX();
        int j = pos2.getZ() - pos1.getZ();
        return Mth.sqrt((float) (i * i + j * j));
    }

    public static boolean never(BlockState state, BlockGetter block, BlockPos pos) {
        return false;
    }
}
