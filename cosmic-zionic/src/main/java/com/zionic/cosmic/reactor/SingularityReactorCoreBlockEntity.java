package com.zionic.cosmic.reactor;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.core.energy.ZioReactorMath;
import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.cosmic.registry.ZioBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Singularity Reactor Core BlockEntity:
 *  - Validates 4 Reactor Stabilizers at cardinal distance 4
 *  - Simulates temperature (up to 18,000 K), containment integrity, and FE/t output via ZioReactorMath
 *  - Stores up to 100G FE and pushes up to 64M FE/t to adjacent energy receivers
 */
public class SingularityReactorCoreBlockEntity extends ZioSyncBlockEntity {
    public static final long BUFFER_CAPACITY = 100_000_000_000L;
    public static final long MAX_PUSH_PER_TICK = 64_000_000L;
    public static final int STABILIZER_OFFSET = 4;
    private static final double AMBIENT_TEMP_K = 300.0;
    private static final double TARGET_TEMP_K = 18_000.0;

    private final ZioLongEnergyStorage energy = new ZioLongEnergyStorage(
        BUFFER_CAPACITY,
        0,
        Integer.MAX_VALUE,
        this::markDirtyAndSync
    );

    private int fuel = 0;
    private double temperatureK = AMBIENT_TEMP_K;
    private double containment = 1.0;
    private ZioTier activeTier = ZioTier.PROTO_ZIO;
    private long lastGenerationFePerTick = 0L;
    private boolean formed = false;

    public SingularityReactorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.SINGULARITY_REACTOR_CORE.get(), pos, state);
    }

    public EnergyHandler getEnergyStorage() {
        return energy;
    }

    public ZioLongEnergyStorage getLongEnergyStorage() {
        return energy;
    }

    public int getFuel() {
        return fuel;
    }

    public double getTemperatureK() {
        return temperatureK;
    }

    public double getContainment() {
        return containment;
    }

    public ZioTier getActiveTier() {
        return activeTier;
    }

    public long getLastGenerationFePerTick() {
        return lastGenerationFePerTick;
    }

    public boolean isFormed() {
        return formed || checkStructure();
    }

    public boolean checkStructure() {
        if (level == null) {
            return false;
        }
        var stabilizer = ZioBlocks.REACTOR_STABILIZER.get();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos pos = worldPosition.relative(dir, STABILIZER_OFFSET);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(stabilizer)) {
                return false;
            }
        }
        return true;
    }

    public void insertFuel(int amount, ZioTier fuelTier) {
        if (amount <= 0) {
            return;
        }
        if (this.fuel <= 0 || fuelTier.getLevel() > this.activeTier.getLevel()) {
            this.activeTier = fuelTier;
        }
        this.fuel = Math.min(1_000_000, this.fuel + amount);
        markDirtyAndSync();
    }

    public void serverTick(ServerLevel level) {
        boolean nowFormed = checkStructure();
        if (nowFormed != this.formed) {
            this.formed = nowFormed;
            markDirtyAndSync();
        }

        if (nowFormed && fuel > 0) {
            temperatureK += (TARGET_TEMP_K - temperatureK) * 0.015;
            containment = ZioReactorMath.stepContainmentField(containment, temperatureK, true);
            long gen = ZioReactorMath.computeReactorGenerationPerTick(fuel, temperatureK, containment, activeTier);
            this.lastGenerationFePerTick = gen;
            if (gen > 0L) {
                energy.insertZio(gen, false);
            }
            if (level.getGameTime() % 20L == 0L) {
                fuel = Math.max(0, fuel - 1);
                markDirtyAndSync();
            } else if (level.getGameTime() % 5L == 0L) {
                markDirtyAndSync();
            }
        } else {
            this.lastGenerationFePerTick = 0L;
            if (temperatureK > AMBIENT_TEMP_K + 0.5) {
                temperatureK = Math.max(AMBIENT_TEMP_K, temperatureK - Math.max(5.0, (temperatureK - AMBIENT_TEMP_K) * 0.03));
            }
            containment = ZioReactorMath.stepContainmentField(containment, temperatureK, nowFormed);
        }

        pushEnergyToNeighbors(level);
        flushPendingSync();
    }

    private void pushEnergyToNeighbors(ServerLevel level) {
        long stored = energy.getAmountAsLong();
        if (stored <= 0L) {
            return;
        }
        long pushBudget = Math.min(MAX_PUSH_PER_TICK, stored);
        for (Direction face : Direction.values()) {
            if (pushBudget <= 0L) {
                break;
            }
            BlockPos neighborPos = worldPosition.relative(face);
            if (!level.hasChunkAt(neighborPos)) {
                continue;
            }
            EnergyHandler receiver = level.getCapability(Capabilities.Energy.BLOCK, neighborPos, face.getOpposite());
            if (receiver == null) {
                continue;
            }
            int step = (int) Math.min(Integer.MAX_VALUE, pushBudget);
            try (var tx = Transaction.openRoot()) {
                int accepted = receiver.insert(step, tx);
                if (accepted > 0 && energy.extract(accepted, tx) == accepted) {
                    tx.commit();
                    pushBudget -= accepted;
                }
            }
        }
    }

    public void sendStatusMessage(Player player) {
        boolean formedNow = checkStructure();
        int containmentPct = (int) Math.round(containment * 100.0);
        player.sendOverlayMessage(
            Component.literal("[Singularity Reactor] ")
                .withStyle(activeTier.getChatColor())
                .append(Component.literal(
                    (formedNow ? "FORMED" : "UNFORMED")
                    + " | Fuel: " + fuel
                    + " | Temp: " + Math.round(temperatureK) + " K"
                    + " | Containment: " + containmentPct + "%"
                    + " | Output: " + ZioLongEnergyStorage.formatCompactFe(lastGenerationFePerTick) + "/t"
                    + " | Buffer: " + ZioLongEnergyStorage.formatCompactFe(energy.getAmountAsLong())
                ).withStyle(ChatFormatting.WHITE))
        );
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        energy.serialize(out);
        out.putInt("fuel", fuel);
        out.putDouble("temperature_k", temperatureK);
        out.putDouble("containment", containment);
        out.putInt("active_tier", activeTier.getLevel());
        out.putLong("last_gen_fe", lastGenerationFePerTick);
        out.putBoolean("formed", formed);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy.deserialize(in);
        fuel = Math.max(0, in.getIntOr("fuel", 0));
        temperatureK = Math.max(AMBIENT_TEMP_K, in.getDoubleOr("temperature_k", AMBIENT_TEMP_K));
        containment = Math.clamp(in.getDoubleOr("containment", 1.0), 0.0, 1.0);
        activeTier = ZioTier.byLevel(in.getIntOr("active_tier", 0));
        lastGenerationFePerTick = Math.max(0L, in.getLongOr("last_gen_fe", 0L));
        formed = in.getBooleanOr("formed", false);
    }
}
