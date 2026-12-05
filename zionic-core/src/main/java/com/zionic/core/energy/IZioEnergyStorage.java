package com.zionic.core.energy;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;

import java.math.BigInteger;

/**
 * Extended hyper-scale energy interface supporting 64-bit long FE (up to 9.22 Quintillion FE)
 * and unbounded BigInteger storage for Sgardian Tier-9 Energy Cores, while remaining 100%
 * compatible with NeoForge 26.1.2's native EnergyHandler.
 */
public interface IZioEnergyStorage extends EnergyHandler {
    long insertZio(long maxReceive, boolean simulate);
    long extractZio(long maxExtract, boolean simulate);
    BigInteger getBigEnergyStored();
    BigInteger getBigMaxCapacity();
}
