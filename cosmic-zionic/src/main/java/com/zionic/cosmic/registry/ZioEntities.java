package com.zionic.cosmic.registry;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.boss.EntropicDragonEntity;
import com.zionic.cosmic.boss.SgardiosEntity;
import com.zionic.cosmic.boss.SgardiosSingularityEntity;
import com.zionic.cosmic.boss.SingularityProjectileEntity;
import com.zionic.cosmic.dimension.SgardiosPedestalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Entity registry and boss attribute/callback wiring for Cosmic Zionic.
 */
public final class ZioEntities {
    private ZioEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, CosmicZionicMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<EntropicDragonEntity>> ENTROPIC_DRAGON =
        ENTITIES.register(
            "entropic_dragon",
            () -> EntityType.Builder.<EntropicDragonEntity>of(EntropicDragonEntity::new, MobCategory.MONSTER)
                .sized(8.0f, 5.5f)
                .fireImmune()
                .clientTrackingRange(16)
                .build(ResourceKey.create(
                    Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "entropic_dragon")
                ))
        );

    public static final DeferredHolder<EntityType<?>, EntityType<SingularityProjectileEntity>> SINGULARITY_PROJECTILE =
        ENTITIES.register(
            "singularity_projectile",
            () -> EntityType.Builder.<SingularityProjectileEntity>of(SingularityProjectileEntity::new, MobCategory.MISC)
                .sized(1.8f, 1.8f)
                .fireImmune()
                .clientTrackingRange(12)
                .updateInterval(2)
                .build(ResourceKey.create(
                    Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "singularity_projectile")
                ))
        );

    public static final DeferredHolder<EntityType<?>, EntityType<SgardiosEntity>> SGARDIOS =
        ENTITIES.register(
            "sgardios",
            () -> EntityType.Builder.<SgardiosEntity>of(SgardiosEntity::new, MobCategory.MONSTER)
                .sized(3.2f, 10.0f)
                .eyeHeight(8.6f)
                .fireImmune()
                .clientTrackingRange(16)
                .build(ResourceKey.create(
                    Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "sgardios")
                ))
        );

    public static final DeferredHolder<EntityType<?>, EntityType<SgardiosSingularityEntity>> SGARDIOS_SINGULARITY =
        ENTITIES.register(
            "sgardios_singularity",
            () -> EntityType.Builder.<SgardiosSingularityEntity>of(SgardiosSingularityEntity::new, MobCategory.MISC)
                .sized(1.6f, 1.6f)
                .fireImmune()
                .clientTrackingRange(12)
                .updateInterval(2)
                .build(ResourceKey.create(
                    Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "sgardios_singularity")
                ))
        );

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        if (Attributes.MAX_HEALTH.value() instanceof RangedAttribute ranged && ranged.maxValue < 1_000_000_000.0) {
            ranged.maxValue = 1_000_000_000.0;
        }
        event.put(ENTROPIC_DRAGON.get(), EntropicDragonEntity.createAttributes().build());
        event.put(SGARDIOS.get(), SgardiosEntity.createAttributes().build());
    }

    public static void bootstrapHooks() {
        EntropicDragonEntity.SINGULARITY_FACTORY = (lvl, pos) -> {
            SingularityProjectileEntity projectile = new SingularityProjectileEntity(SINGULARITY_PROJECTILE.get(), lvl);
            projectile.setPos(pos.x, pos.y, pos.z);
            return projectile;
        };
        EntropicDragonEntity.DEATH_LOOT_CALLBACK = (dragon, lvl, src) -> {
            Containers.dropItemStack(lvl, dragon.getX(), dragon.getY(), dragon.getZ(), new ItemStack(ZioItems.ENTROPIC_SHARD.get(), 5));
            Containers.dropItemStack(lvl, dragon.getX(), dragon.getY(), dragon.getZ(), new ItemStack(ZioItems.OVERSGARD_KEY.get(), 1));
        };

        SgardiosEntity.SINGULARITY_FACTORY = (lvl, pos) -> {
            SgardiosSingularityEntity e = new SgardiosSingularityEntity(SGARDIOS_SINGULARITY.get(), lvl);
            e.setPos(pos.x, pos.y, pos.z);
            return e;
        };
        SgardiosEntity.DEATH_LOOT_CALLBACK = (boss, lvl, src) -> {
            Containers.dropItemStack(lvl, boss.getX(), boss.getY() + 1.0, boss.getZ(), new ItemStack(ZioItems.SGARDIAN_HEART.get(), 2));
            Containers.dropItemStack(lvl, boss.getX(), boss.getY() + 1.0, boss.getZ(), new ItemStack(ZioItems.HELL_ANNIHILATOR.get(), 1));
            Containers.dropItemStack(lvl, boss.getX(), boss.getY() + 1.0, boss.getZ(), new ItemStack(ZioItems.SGARDIAN_INGOT.get(), 4));
        };

        SgardiosPedestalBlock.SUMMON_SGARDIOS_HOOK = (lvl, pos) -> {
            SgardiosEntity boss = new SgardiosEntity(SGARDIOS.get(), lvl);
            double sx = pos.getX() + 0.5;
            double sy = pos.getY() + 2.0;
            double sz = pos.getZ() + 0.5;
            boss.setPos(sx, sy, sz);
            lvl.addFreshEntity(boss);

            lvl.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 3.0f, 0.55f);
            lvl.sendParticles(ParticleTypes.END_ROD, sx, sy + 2.5, sz, 90, 2.0, 3.0, 2.0, 0.25);

            Component msg = Component.translatable("message.cosmiczionic.sgardios.summon")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
            for (ServerPlayer sp : lvl.players()) {
                if (sp.distanceToSqr(sx, sy, sz) <= 128.0 * 128.0) {
                    sp.sendOverlayMessage(msg);
                }
            }
        };
    }
}
