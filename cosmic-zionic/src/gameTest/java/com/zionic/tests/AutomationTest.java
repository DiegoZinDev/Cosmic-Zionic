package com.zionic.tests;

import com.zionic.cosmic.energy.*;
import com.zionic.cosmic.fusion.*;
import com.zionic.cosmic.registry.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import java.util.function.Consumer;

@Mod("zionic_tests")
public final class AutomationTest {
    static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, "zionic_tests");
    public AutomationTest(IEventBus bus) {
        TESTS.register("automation", () -> AutomationTest::automation);
        TESTS.register("sprint3", () -> AutomationTest::sprint3);
        TESTS.register("sprint4", () -> AutomationTest::sprint4);
        TESTS.register("sprint5", () -> AutomationTest::sprint5);
        TESTS.register("sprint6", () -> AutomationTest::sprint6);
        TESTS.register("entropic_mesh", () -> EntropicSwordRegression::run);
        TESTS.register("quest_roundtrip", () -> QuestRegression::run);
        TESTS.register(bus);
    }
    static void automation(GameTestHelper h) {
        var level = h.getLevel();
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("cosmiczionic", "compat/ae2/proto_zio_core_inscriber"));
            h.assertTrue(level.getServer().getRecipeManager().byKey(key).isPresent(), "AE2 inscriber recipe loaded");
        }
        var center = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(center, ZioBlocks.FUSION_CORE.get().defaultBlockState());
        var core = (FusionCoreBlockEntity) level.getBlockEntity(center);
        var input = level.getCapability(Capabilities.Item.BLOCK, center, Direction.UP);
        h.assertTrue(input != null, "Fusion item capability missing");
        try (var tx = Transaction.openRoot()) {
            h.assertTrue(input.insert(ItemResource.of(ZioItems.ZIONITE_BLOCK.get()), 1, tx) == 1, "Catalyst insertion");
        }
        h.assertTrue(core.getCatalystStack().isEmpty(), "Simulation leaked catalyst");
        try (var tx = Transaction.openRoot()) { input.insert(ItemResource.of(ZioItems.ZIONITE_BLOCK.get()), 1, tx); tx.commit(); }
        var reagents = new net.minecraft.world.item.Item[]{Items.GOLD_BLOCK, Items.BLAZE_ROD, ZioItems.ZIONITE_INGOT.get(), ZioItems.ZIONITE_INGOT.get()};
        int index = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var pos = center.relative(dir, 2);
            level.setBlockAndUpdate(pos, ZioBlocks.PROTO_ZIO_FUSION_INJECTOR.get().defaultBlockState());
            var handler = level.getCapability(Capabilities.Item.BLOCK, pos, dir);
            try (var tx = Transaction.openRoot()) {
                h.assertTrue(handler.insert(ItemResource.of(reagents[index++]), 64, tx) == 1, "Injector accepts one reagent");
                tx.commit();
            }
            ((FusionInjectorBlockEntity)level.getBlockEntity(pos)).getEnergyStorage().insertZio(4_000_000, false);
        }
        h.assertTrue(core.tryStartFusion(null), "Recipe matches common tags");
        try (var tx = Transaction.openRoot()) {
            h.assertTrue(input.extract(ItemResource.of(ZioItems.ZIONITE_BLOCK.get()), 1, tx) == 0, "Cannot extract catalyst during crafting");
        }
        for (int i = 0; i < 110; i++) core.serverTick(level);
        h.assertTrue(core.getCatalystStack().is(ZioItems.SOLARIS_INGOT.get()) && core.getCatalystStack().getCount() == 2, "Fusion produced exactly two ingots");
        try (var tx = Transaction.openRoot()) { input.extract(ItemResource.of(ZioItems.SOLARIS_INGOT.get()), 2, tx); }
        h.assertTrue(core.getCatalystStack().getCount() == 2, "Output simulation rollback");
        try (var tx = Transaction.openRoot()) { h.assertTrue(input.extract(ItemResource.of(ZioItems.SOLARIS_INGOT.get()), 2, tx) == 2, "Output extraction"); tx.commit(); }
        h.assertTrue(core.getCatalystStack().isEmpty(), "Output returned to automation");
        var energyPos = h.absolutePos(new BlockPos(11, 2, 11));
        level.setBlockAndUpdate(energyPos, ZioBlocks.ENERGY_CORES.get(8).get().defaultBlockState());
        var energyCore = (EnergyCoreBlockEntity)level.getBlockEntity(energyPos);
        for (Direction dir : Direction.Plane.HORIZONTAL) level.setBlockAndUpdate(energyPos.relative(dir, 3), ZioBlocks.SGARDIAN_BLOCK.get().defaultBlockState());
        h.assertTrue(energyCore.formed(), "Tier 9 multiblock formed");
        var relayPos = energyPos.above();
        level.setBlockAndUpdate(relayPos, ZioBlocks.WIRELESS_ENERGY_CRYSTAL.get().defaultBlockState());
        var relay = (EnergyRelayBlockEntity)level.getBlockEntity(relayPos);
        h.assertTrue(relay.link(energyPos), "Crystal linked");
        var energy = level.getCapability(Capabilities.Energy.BLOCK, relayPos, Direction.UP);
        try (var tx = Transaction.openRoot()) { energy.insert(1000, tx); }
        h.assertTrue(energyCore.energy().getAmountAsLong() == 0, "Linked energy simulation rollback");
        try (var tx = Transaction.openRoot()) { h.assertTrue(energy.insert(1000, tx) == 1000, "Linked FE input"); tx.commit(); }
        relay.toggleOutput();
        try (var tx = Transaction.openRoot()) { h.assertTrue(energy.extract(100, tx) == 100, "Linked FE output"); tx.commit(); }
        h.assertTrue(energyCore.energy().getAmountAsLong() == 900, "Energy conservation");
        var total = java.math.BigInteger.valueOf(Long.MAX_VALUE).add(java.math.BigInteger.valueOf(1234));
        energyCore.restoreEnergy(total);
        var state = energyCore.getBlockState();
        var drops = Block.getDrops(state, level, energyPos, energyCore);
        h.assertTrue(drops.size() == 1, "Core drops one item");
        level.setBlockAndUpdate(energyPos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(energyPos, state);
        state.getBlock().setPlacedBy(level, energyPos, state, null, drops.getFirst());
        energyCore = (EnergyCoreBlockEntity)level.getBlockEntity(energyPos);
        h.assertTrue(energyCore.energy().getBigEnergyStored().equals(total), "Core drop preserves overflow energy");
        level.setBlockAndUpdate(energyPos.north(3), Blocks.AIR.defaultBlockState());
        try (var tx = Transaction.openRoot()) { h.assertTrue(energy.extract(100, tx) == 0, "Broken multiblock disables cached capability"); }
        h.succeed();
    }

    static void sprint3(GameTestHelper h) {
        var level = h.getLevel();

        // 1. Modular armor initial 50% FE & module/energy helpers
        var chest = new net.minecraft.world.item.ItemStack(ZioItems.ENTROPIC_CHESTPLATE.get());
        long expectedMax = com.zionic.core.energy.ZioTier.ENTROPIC.getBaseBufferCapacity() / 4L;
        h.assertTrue(com.zionic.cosmic.armor.ZioModularArmorItem.getMaxEnergy(chest) == expectedMax, "Entropic chestplate max FE");
        h.assertTrue(com.zionic.cosmic.armor.ZioModularArmorItem.getEnergy(chest) == expectedMax / 2L, "Modular armor starts at 50% FE");
        h.assertTrue(com.zionic.cosmic.armor.ZioModularArmorItem.consumeEnergy(chest, 10_000L), "Consume armor FE");
        h.assertTrue(com.zionic.cosmic.armor.ZioModularArmorItem.getEnergy(chest) == (expectedMax / 2L) - 10_000L, "Armor FE updated");

        // 2. Fusion armor upgrade recipes present
        h.assertTrue(FusionRecipeRegistry.getById(net.minecraft.resources.Identifier.fromNamespaceAndPath("cosmiczionic", "solaris_chestplate_fusion")) != null, "Solaris chestplate fusion recipe missing");
        h.assertTrue(FusionRecipeRegistry.getById(net.minecraft.resources.Identifier.fromNamespaceAndPath("cosmiczionic", "sgardian_chestplate_fusion")) != null, "Sgardian chestplate fusion recipe missing");

        // 3. Singularity Reactor multiblock + fuel + FE generation + neighbor push
        var reactorPos = h.absolutePos(new BlockPos(8, 2, 8));
        level.setBlockAndUpdate(reactorPos, ZioBlocks.SINGULARITY_REACTOR_CORE.get().defaultBlockState());
        var reactor = (com.zionic.cosmic.reactor.SingularityReactorCoreBlockEntity) level.getBlockEntity(reactorPos);
        h.assertTrue(!reactor.isFormed(), "Reactor must not be formed without stabilizers");
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(reactorPos.relative(dir, 4), ZioBlocks.REACTOR_STABILIZER.get().defaultBlockState());
        }
        h.assertTrue(reactor.isFormed(), "Reactor formed with 4 stabilizers at distance 4");
        reactor.insertFuel(2_000, com.zionic.core.energy.ZioTier.PROTO_ZIO);

        // Place an Energy Core + input Relay directly above the reactor to receive pushed FE
        var corePos = h.absolutePos(new BlockPos(4, 4, 4));
        level.setBlockAndUpdate(corePos, ZioBlocks.ENERGY_CORES.get(0).get().defaultBlockState());
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(corePos.relative(dir, 3), ZioBlocks.ZIONITE_BLOCK.get().defaultBlockState());
        }
        var storageCore = (EnergyCoreBlockEntity) level.getBlockEntity(corePos);
        h.assertTrue(storageCore.formed(), "Receiver Energy Core formed");
        var relayPos = reactorPos.above();
        level.setBlockAndUpdate(relayPos, ZioBlocks.ENERGY_PYLON.get().defaultBlockState());
        var relay = (EnergyRelayBlockEntity) level.getBlockEntity(relayPos);
        h.assertTrue(relay.link(corePos), "Relay linked to Energy Core");

        for (int i = 0; i < 25; i++) {
            reactor.serverTick(level);
        }
        var reactorCap = level.getCapability(Capabilities.Energy.BLOCK, reactorPos, Direction.UP);
        h.assertTrue(reactorCap != null, "Reactor block energy capability missing");
        h.assertTrue(reactor.getTemperatureK() > 300.0, "Reactor heated up");
        h.assertTrue(storageCore.energy().getAmountAsLong() > 0L, "Reactor pushed FE into adjacent Energy Relay");
        h.succeed();
    }

    static void sprint4(GameTestHelper h) {
        var level = h.getLevel();

        // 1. Spawn Entropic Dragon & verify 2500.0F max health + wired hooks
        var dragon = new com.zionic.cosmic.boss.EntropicDragonEntity(ZioEntities.ENTROPIC_DRAGON.get(), level);
        var spawnPos = h.absolutePos(new BlockPos(8, 12, 8));
        dragon.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        dragon.setArenaAnchor(h.absolutePos(new BlockPos(8, 2, 8)));
        level.addFreshEntity(dragon);
        h.assertTrue(dragon.isAlive(), "Entropic Dragon spawned alive");
        h.assertTrue(dragon.getMaxHealth() == 2500.0f, "Entropic Dragon max health must be 2500.0F");
        h.assertTrue(com.zionic.cosmic.boss.EntropicDragonEntity.SINGULARITY_FACTORY != null, "Singularity factory hooked");
        h.assertTrue(com.zionic.cosmic.boss.EntropicDragonEntity.DEATH_LOOT_CALLBACK != null, "Death loot callback hooked");

        // 2. Verify SingularityProjectileEntity.detonateOneHealthCollapse reduces >20 HP + absorption victim to exact 1.0F HP
        var golem = new net.minecraft.world.entity.animal.golem.IronGolem(net.minecraft.world.entity.EntityType.IRON_GOLEM, level);
        var victimPos = h.absolutePos(new BlockPos(4, 2, 4));
        golem.setPos(victimPos.getX() + 0.5, victimPos.getY(), victimPos.getZ() + 0.5);
        golem.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(20.0);
        golem.setAbsorptionAmount(20.0f);
        level.addFreshEntity(golem);
        h.assertTrue(golem.getHealth() > 20.0f && golem.getAbsorptionAmount() == 20.0f, "Victim starts with >20 HP and 20 absorption");

        var singularity = new com.zionic.cosmic.boss.SingularityProjectileEntity(ZioEntities.SINGULARITY_PROJECTILE.get(), level);
        singularity.setPos(victimPos.getX() + 0.5, victimPos.getY() + 1.0, victimPos.getZ() + 0.5);
        singularity.detonateOneHealthCollapse(level, java.util.List.of(golem));

        h.assertTrue(golem.getHealth() == 1.0f, "Singularity collapse must leave victim at exact 1.0F HP");
        h.assertTrue(golem.getAbsorptionAmount() == 0.0f, "Singularity collapse must strip absorption");
        h.succeed();
    }

    static void sprint5(GameTestHelper h) {
        var oversgard = h.getLevel().getServer().getLevel(com.zionic.cosmic.dimension.ZioDimensions.THE_OVERSGARD);
        h.assertTrue(oversgard != null, "The Oversgard dimension must exist");
        h.assertTrue(com.zionic.cosmic.dimension.OversgardChunkGenerator.SHRINE_BLOCK_SUPPLIER != null, "Shrine block supplier must be wired");

        // Chunk (0, 0) center ground (0, 72, 0) & Sgardios Pedestal (0, 73, 0)
        BlockPos groundPos = new BlockPos(0, com.zionic.cosmic.dimension.OversgardChunkGenerator.SURFACE_Y, 0);
        BlockPos pedestalPos = new BlockPos(0, com.zionic.cosmic.dimension.OversgardChunkGenerator.SURFACE_Y + 1, 0);
        h.assertTrue(oversgard.getBlockState(groundPos).is(ZioBlocks.SGARDIAN_BLOCK.get()), "Center ground at (0, 72, 0) must be Sgardian Block");
        h.assertTrue(oversgard.getBlockState(pedestalPos).is(ZioBlocks.SGARDIOS_PEDESTAL.get()), "Center shrine at (0, 73, 0) must be Sgardios Pedestal");
        h.assertTrue(oversgard.getBlockEntity(pedestalPos) instanceof com.zionic.cosmic.dimension.SgardiosPedestalBlockEntity, "Sgardios Pedestal BlockEntity must exist");

        // Distant chunk (14, 14) -> x=224, z=224 must be pure void
        for (int y = 0; y < 256; y++) {
            h.assertTrue(oversgard.getBlockState(new BlockPos(224, y, 224)).isAir(), "Distant chunk (14,14) at y=" + y + " must be pure void");
        }
        h.succeed();
    }

    static void sprint6(GameTestHelper h) {
        var level = h.getLevel();

        // 1. Spawn Sgardios & verify 10000.0F max health, 4 orbiting Singularities, and wired hooks
        var boss = new com.zionic.cosmic.boss.SgardiosEntity(ZioEntities.SGARDIOS.get(), level);
        var spawnPos = h.absolutePos(new BlockPos(8, 2, 8));
        boss.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        level.addFreshEntity(boss);
        h.assertTrue(boss.isAlive(), "Sgardios spawned alive");
        h.assertTrue(boss.getMaxHealth() == 10000.0f, "Sgardios max health must be 10000.0F");
        h.assertTrue(boss.getOrbitingOrbCount() == 4, "Sgardios must spawn with 4 orbiting Singularities");
        h.assertTrue(com.zionic.cosmic.boss.SgardiosEntity.SINGULARITY_FACTORY != null, "Sgardios Singularity factory hooked");
        h.assertTrue(com.zionic.cosmic.boss.SgardiosEntity.DEATH_LOOT_CALLBACK != null, "Sgardios death loot callback hooked");
        h.assertTrue(com.zionic.cosmic.dimension.SgardiosPedestalBlock.SUMMON_SGARDIOS_HOOK != null, "Sgardios Pedestal summon hook wired");

        boss.executeQuadConvergenceHitKill(level, null, 1);
        var convergence = boss.getConvergencePoint();
        h.assertTrue(convergence.distanceTo(boss.position()) > 8.0, "Convergence destination must synchronize away from the boss");
        h.assertTrue(level.getEntitiesOfClass(com.zionic.cosmic.boss.SgardiosSingularityEntity.class,
            new net.minecraft.world.phys.AABB(convergence, convergence).inflate(4)).isEmpty(),
            "Fused black hole must wait for the four orbiting holes to arrive");
        boss.executeQuadConvergenceHitKill(level, null, 20);
        h.assertTrue(!level.getEntitiesOfClass(com.zionic.cosmic.boss.SgardiosSingularityEntity.class,
            new net.minecraft.world.phys.AABB(convergence, convergence).inflate(4)).isEmpty(),
            "Fused black hole must appear after the convergence animation");

        // 2. Verify CosmicKillHelper.executeCosmosHitKill kills an otherwise invulnerable target
        var invulnVictim = new net.minecraft.world.entity.animal.golem.IronGolem(net.minecraft.world.entity.EntityType.IRON_GOLEM, level);
        var victimPos = h.absolutePos(new BlockPos(4, 2, 4));
        invulnVictim.setPos(victimPos.getX() + 0.5, victimPos.getY(), victimPos.getZ() + 0.5);
        invulnVictim.setInvulnerable(true);
        invulnVictim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(20.0);
        invulnVictim.setAbsorptionAmount(20.0f);
        level.addFreshEntity(invulnVictim);
        h.assertTrue(invulnVictim.isAlive() && invulnVictim.isInvulnerable(), "Victim starts alive and invulnerable");

        boolean killed = com.zionic.core.combat.CosmicKillHelper.executeCosmosHitKill(level, invulnVictim, boss, "quad_singularity_convergence");
        h.assertTrue(killed, "Cosmos Hit-Kill must execute on invulnerable target");
        h.assertTrue(!invulnVictim.isAlive(), "Cosmos Hit-Kill must kill invulnerable target");

        // 3. Verify a scoped ISpectrumShieldProvider (matching only our test entity UUID while active) absorbs Hit-Kill cleanly
        var shieldedVictim = new net.minecraft.world.entity.animal.golem.IronGolem(net.minecraft.world.entity.EntityType.IRON_GOLEM, level);
        shieldedVictim.setPos(victimPos.getX() + 2.5, victimPos.getY(), victimPos.getZ() + 0.5);
        shieldedVictim.setInvulnerable(true);
        level.addFreshEntity(shieldedVictim);

        final java.util.UUID shieldedUuid = shieldedVictim.getUUID();
        final java.util.concurrent.atomic.AtomicBoolean shieldActive = new java.util.concurrent.atomic.AtomicBoolean(true);
        com.zionic.core.combat.CosmicKillHelper.registerSpectrumShieldProvider((entity, attackId) ->
            shieldActive.get() && entity.getUUID().equals(shieldedUuid)
        );
        boolean killedShielded = com.zionic.core.combat.CosmicKillHelper.executeCosmosHitKill(level, shieldedVictim, boss, "white_hole_cataclysm");
        shieldActive.set(false);
        h.assertTrue(!killedShielded, "Spectrum Shield must absorb Cosmos Hit-Kill");
        h.assertTrue(shieldedVictim.isAlive(), "Shielded target must remain alive");

        h.succeed();
    }
}
