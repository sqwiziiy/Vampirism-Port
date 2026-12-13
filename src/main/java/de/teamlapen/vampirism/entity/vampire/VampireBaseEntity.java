package de.teamlapen.vampirism.entity.vampire;

import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.vampire.IBloodStats;
import de.teamlapen.vampirism.api.entity.vampire.IVampireMob;
import de.teamlapen.vampirism.api.items.IVampireFinisher;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.SoulOrbEntity;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.items.HunterCoatItem;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.world.ModDamageSources;
import de.teamlapen.lib.lib.util.UtilLib;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * Minimal Fabric base for real vampire mobs.
 *
 * <p>Phase 9G keeps this class limited to behavior backed by existing Fabric
 * systems: faction identity, sun and garlic damage hooks, fire damage source
 * replacement, spawn restrictions, and vanilla swim AI. Blood drinking, soul
 * drops, hunter equipment reactions, and concrete mob registration remain
 * deferred until their runtime dependencies are ported.
 */
public abstract class VampireBaseEntity extends VampirismEntity implements IVampireMob, Npc {

    private static final int REFRESH_GARLIC_TICKS = 40;
    private static final int REFRESH_SUNDAMAGE_TICKS = 8;

    private final boolean countAsMonsterForSpawn;
    protected @NotNull EnumStrength garlicResist = EnumStrength.NONE;
    protected boolean canSuckBloodFromPlayer = false;
    protected boolean vulnerableToFire = true;
    private SpawnRestriction spawnRestriction = SpawnRestriction.NORMAL;
    private boolean sundamageCache;
    private @NotNull EnumStrength garlicCache = EnumStrength.NONE;
    private boolean dropSoul;

    public VampireBaseEntity(@NotNull EntityType<? extends VampireBaseEntity> type,
                             @NotNull Level world,
                             boolean countAsMonsterForSpawn) {
        super(type, world);
        this.countAsMonsterForSpawn = countAsMonsterForSpawn;
    }

    public static boolean spawnPredicateVampire(@NotNull EntityType<? extends VampirismEntity> entityType,
                                                @NotNull ServerLevelAccessor world,
                                                @NotNull MobSpawnType spawnReason,
                                                @NotNull BlockPos blockPos,
                                                @NotNull RandomSource random) {
        return world.getDifficulty() != Difficulty.PEACEFUL
                && (Monster.isDarkEnoughToSpawn(world, blockPos, random) || spawnPredicateVampireFog(world, blockPos))
                && Mob.checkMobSpawnRules(entityType, world, spawnReason, blockPos, random);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return VampirismEntity.getAttributeBuilder()
                .add(ModAttributes.SUNDAMAGE, BalanceMobProps.mobProps.VAMPIRE_MOB_SUN_DAMAGE);
    }

    @Override
    public void aiStep() {
        if (this.tickCount % REFRESH_GARLIC_TICKS == 3) {
            isGettingGarlicDamage(level(), true);
        }
        if (this.tickCount % REFRESH_SUNDAMAGE_TICKS == 2) {
            isGettingSundamage(level(), true);
        }
        if (!level().isClientSide) {
            if (isGettingSundamage(level()) && this.isAlive()) {
                if (VampirismConfig.BALANCE.vpSundamageInstantDeath.get()) {
                    DamageHandler.hurtModded(this, ModDamageSources::sunDamage, 1000);
                    turnToAsh();
                } else if (tickCount % 40 == 11) {
                    AttributeInstance sundamage = getAttribute(ModAttributes.SUNDAMAGE);
                    double damage = sundamage == null ? BalanceMobProps.mobProps.VAMPIRE_MOB_SUN_DAMAGE : sundamage.getValue();
                    if (damage > 0) {
                        DamageHandler.hurtModded(this, ModDamageSources::sunDamage, (float) damage);
                    }
                }
            }
            EnumStrength garlicStrength = isGettingGarlicDamage(level());
            if (garlicStrength != EnumStrength.NONE) {
                DamageHandler.affectVampireGarlicAmbient(this, garlicStrength, this.tickCount);
            }
            if (isAlive() && isInWater()) {
                setAirSupply(300);
                if (tickCount % 16 == 4) {
                    addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                }
            }
        }
        super.aiStep();
    }

    @Override
    public boolean checkSpawnRules(@NotNull LevelAccessor world, @NotNull MobSpawnType spawnReason) {
        if (spawnRestriction.level >= SpawnRestriction.SIMPLE.level) {
            if (isGettingSundamage(world, true) || isGettingGarlicDamage(world, true) != EnumStrength.NONE) {
                return false;
            }
            if (spawnRestriction.level >= SpawnRestriction.NORMAL.level) {
                if (-world.getPathfindingCostFromLightLevels(blockPosition()) < 0.0F && random.nextInt(5) != 0) {
                    return false;
                }
                if (UtilLib.getStructureStartAt(level(), blockPosition(), StructureTags.VILLAGE).isPresent()
                        && getRandom().nextInt(60) != 0) {
                    return false;
                }
                if (spawnRestriction.level >= SpawnRestriction.SPECIAL.level && !getCanSpawnHereRestricted(world)) {
                    return false;
                }
            }
        }

        return super.checkSpawnRules(world, spawnReason);
    }

    @Override
    public boolean doesResistGarlic(@NotNull EnumStrength strength) {
        return !strength.isStrongerThan(garlicResist);
    }

    @Override
    public LivingEntity getRepresentingEntity() {
        return this;
    }

    @NotNull
    @Override
    public EnumStrength isGettingGarlicDamage(LevelAccessor world, boolean forceRefresh) {
        if (forceRefresh) {
            garlicCache = Helper.getGarlicStrength(this, world);
        }
        return garlicCache;
    }

    @NotNull
    @Override
    public MobType getMobType() {
        return VReference.VAMPIRE_CREATURE_ATTRIBUTE;
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        super.die(cause);
        if (cause.getDirectEntity() instanceof CrossbowArrowEntity && Helper.isHunter(cause.getEntity())) {
            this.dropSoul = true;
        } else if (cause.getDirectEntity() instanceof Player player && Helper.isHunter(player)) {
            ItemStack weapon = player.getMainHandItem();
            this.dropSoul = !weapon.isEmpty() && weapon.getItem() instanceof IVampireFinisher;
        } else {
            this.dropSoul = false;
        }
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        if (canSuckBloodFromPlayer && !level().isClientSide && wantsBlood()
                && entity instanceof Player player && !Helper.isHunter(player)
                && !UtilLib.canReallySee(player, this, true)) {
            int amount = VampirePlayer.getOpt(player).map(vampire -> vampire.onBite(this)).orElse(0);
            drinkBlood(amount, IBloodStats.MEDIUM_SATURATION, new DrinkBloodContext(player));
            VampirePlayer.getOpt(player).ifPresent(vampire -> vampire.tryInfect(this));
            return true;
        }

        for (ItemStack armor : entity.getArmorSlots()) {
            if (armor.getItem() instanceof HunterCoatItem hunterCoat) {
                int tier = 1;
                if (hunterCoat.getVampirismTier().equals(IItemWithTier.TIER.ENHANCED)) {
                    tier = 2;
                } else if (hunterCoat.getVampirismTier().equals(IItemWithTier.TIER.ULTIMATE)) {
                    tier = 3;
                }
                if (getRandom().nextInt((4 - tier) * 2) == 0) {
                    addEffect(new MobEffectInstance(ModEffects.POISON.get(), (int) (20 * Math.sqrt(tier)), tier));
                }
            }
        }
        return super.doHurtTarget(entity);
    }

    @Override
    protected void tickDeath() {
        if (this.deathTime == 19 && !this.level().isClientSide && this.dropSoul && this.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            this.level().addFreshEntity(new SoulOrbEntity(this.level(), this.getX(), this.getY(), this.getZ(), SoulOrbEntity.Variant.VAMPIRE));
        }
        super.tickDeath();
    }

    @Override
    public boolean hurt(@NotNull DamageSource damageSource, float amount) {
        if (vulnerableToFire) {
            if (damageSource.is(DamageTypes.IN_FIRE)) {
                return DamageHandler.hurtModded(this, ModDamageSources::vampireInFire, calculateFireDamage(amount));
            }
            if (damageSource.is(DamageTypes.ON_FIRE)) {
                return DamageHandler.hurtModded(this, ModDamageSources::vampireOnFire, calculateFireDamage(amount));
            }
        }
        return super.hurt(damageSource, amount);
    }

    @Override
    public boolean isGettingSundamage(LevelAccessor world, boolean forceRefresh) {
        if (!forceRefresh) {
            return sundamageCache;
        }
        sundamageCache = Helper.gettingSundamge(this, world, this.level().getProfiler());
        return sundamageCache;
    }

    @Override
    public boolean isIgnoringSundamage() {
        return this.hasEffect(ModEffects.SUNSCREEN.get());
    }

    /**
     * Select rules to consider for {@link #checkSpawnRules(LevelAccessor, MobSpawnType)}.
     */
    public void setSpawnRestriction(@NotNull SpawnRestriction restriction) {
        this.spawnRestriction = restriction;
    }

    @Override
    public boolean useBlood(int amount, boolean allowPartial) {
        this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, amount * 20));
        return true;
    }

    @Override
    public boolean wantsBlood() {
        return false;
    }

    /**
     * Calculates increased fire damage for vampire creatures that are especially vulnerable to fire.
     */
    protected float calculateFireDamage(float amount) {
        return amount;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    /**
     * Spawn ash particles are deferred until the particle stack is ported.
     */
    protected void turnToAsh() {
        if (!this.isAlive()) {
            this.deathTime = 19;
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    /**
     * Checks if light level is low enough.
     *
     * <p>In vampire biomes this also allows spawning on blocks tagged as cursed earth.
     */
    private boolean getCanSpawnHereRestricted(@NotNull LevelAccessor world) {
        boolean vampireBiome = world.getBiome(this.blockPosition()).is(ModTags.Biomes.IS_VAMPIRE_BIOME);
        boolean lowLightLevel = isLowLightLevel(world);
        if (lowLightLevel) {
            return true;
        }
        if (!vampireBiome) {
            return false;
        }
        BlockState blockState = world.getBlockState(this.blockPosition().below());
        return blockState.is(ModTags.Blocks.CURSED_EARTH);
    }

    public enum SpawnRestriction {
        /**
         * Only entity spawn checks.
         */
        NONE(0),
        /**
         * Plus no direct sunlight or garlic.
         */
        SIMPLE(1),
        /**
         * Plus avoid villages and daytime with random chance.
         */
        NORMAL(2),
        /**
         * Plus only at low light level or in vampire biome on cursed earth.
         */
        SPECIAL(3);

        final int level;

        SpawnRestriction(int level) {
            this.level = level;
        }
    }
}
