package xyz.volcanobay.reagent.system.glass.sim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.VolumeHelper;
import xyz.volcanobay.empiric.api.atmosphere.volume.ItemVolume;
import xyz.volcanobay.empiric.api.atmosphere.volume.PlanetAtmosphereVolume;
import xyz.volcanobay.empiric.api.oct.OctLevel;
import xyz.volcanobay.empiric.system.TemperatureSystem;
import xyz.volcanobay.empiric.api.chemistry.sim.PhaseChange;
import xyz.volcanobay.empiric.api.chemistry.sim.VolumeExchange;
import xyz.volcanobay.empiric.api.chemistry.sim.VolumeSimulation;
import xyz.volcanobay.empiric.api.oct.OctGetter;
import xyz.volcanobay.empiric.api.oct.OctPos;
import xyz.volcanobay.empiric.system.AtmosphereSystem;
import xyz.volcanobay.empiric.api.part.Workspace;
import xyz.volcanobay.empiric.api.part.PartOctEntity;
import xyz.volcanobay.empiric.api.part.Parts;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.traits.HeaterSpec;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.Outlets;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.traits.Vessel;
import xyz.volcanobay.reagent.system.glass.VesselState;
import xyz.volcanobay.reagent.core.ReagentComponents.Heater;

import java.util.Map;
import java.util.WeakHashMap;

public final class VesselBehavior {

    public static final int INTERVAL = 10;
    public static final double DT = INTERVAL / 20.0;
    /** In W/K for a 4x4 footprint, scaled by area */
    public static final double CELL_CONDUCTANCE = 8;
    public static final double AIR_CONDUCTANCE_OPEN = 1.5;
    public static final double AIR_CONDUCTANCE_SEALED = 0.5;
    /** Gauge pressure in kPa */
    public static final double PRESSURE_BAND = 10;
    public static final double SPRAY_KPA = 100;
    public static final double SPRAY_SHARE = 0.05;
    public static final int SLOW_SYNC = 10;

    /** In 1/s */
    public static final double TUBE_FLOW = 8;
    public static final double TUBE_DIFFUSION = 0.2;
    public static final double TUBE_LITERS = 0.02;
    /** In W/K */
    public static final double TUBE_CONDUCTANCE = 0.05;
    public static final double TUBE_RELIEF_KPA = 3;
    /** In seconds */
    public static final double TUBE_CONDENSE = 6;

    private static final double GAS_CONSTANT = 8.314;
    private static final double AT_ONCE = 1.0E6;
    private static final Map<Level, PlanetAtmosphereVolume> LEVEL_AIR = new WeakHashMap<>();

    private VesselBehavior() {
    }

    public static void tick(PartOctEntity entity, Piece piece) {
        VesselState runtime = VesselState.of(piece);
        runtime.stir = Math.max(0, runtime.stir - 0.03f);
        Level level = entity.level();
        if (level != null && (level.getGameTime() + (piece.id.hashCode() & 0xffff)) % INTERVAL == 0) {
            step(entity, piece);
        }
    }

    public static void step(PartOctEntity entity, Piece piece) {
        VesselState runtime = VesselState.of(piece);
        Level level = entity.level();
        if (level == null) {
            return;
        }
        if (VolumeHelper.getItemVolume(piece.stack) == null) {
            setStatus(entity, piece, runtime.stir > 0.05f ? VesselState.STIRRING : 0);
            return;
        }
        BlockPos pos = entity.pos();
        Volume air = air(level, pos, piece);
        ClosureType closure = Closures.get(piece.stack);
        Outcome[] outcome = new Outcome[1];
        AtmosphereSystem.ITEM_VOLUME.modify(piece.stack, module -> {
            if (module.volume.getVolumeLiters() <= 0) {
                module.volume = Liquids.emptyVolume(piece.type);
            }
            outcome[0] = simulate(level, pos, piece, module.volume, air, closure);
        });
        Outcome result = outcome[0];
        int status = 0;
        if (result.boiling()) {
            status |= VesselState.BOILING;
        }
        if (runtime.stir > 0.05f) {
            status |= VesselState.STIRRING;
        }
        if (result.gaugeKpa() > PRESSURE_BAND) {
            status |= VesselState.PRESSURISED;
        } else if (result.gaugeKpa() < -PRESSURE_BAND) {
            status |= VesselState.VACUUM;
        }
        if (closure != null) {
            if (closure.fails(result.gaugeKpa(), result.celsius())) {
                giveWay(level, pos, piece, closure, air, result.gaugeKpa());
                status &= ~(VesselState.PRESSURISED | VesselState.VACUUM);
            } else if (closure.strain(result.gaugeKpa(), result.celsius()) >= Closures.STRAIN) {
                status |= VesselState.STRAINED;
            }
        }
        sync(entity, piece, status);
    }

    private static Outcome simulate(Level level, BlockPos pos, Piece piece, ItemVolume volume, Volume air, @Nullable ClosureType closure) {
        boolean open = closure == null;
        boolean vented = closure != null && closure.outlet;
        if ((open || vented) && volume.getStateTotal(Volume.State.GAS) <= 0) {
            fillHeadspace(volume, air);
        }
        VesselState liquid = VesselState.of(piece);
        double ml = Liquids.liquidMl(volume);
        if (open && liquid.stepMl > ml + 0.01) {
            VolumeExchange.equalize(volume, air, AT_ONCE, 0, 1);
        }
        liquid.stepMl = ml;

        if (!heatFromBelow(level, pos, piece, volume)) {
            OctPos cell = cell(pos, piece);
            double footprint = piece.type.width() * piece.type.depth() / 16.0;
            double cellKelvin = TemperatureSystem.kelvin(level, cell);
            double capacity = TemperatureSystem.heatCapacity(level, cell.getLongX(), cell.getLongY(), cell.getLongZ());
            double joules = VolumeExchange.heat(volume, cellKelvin, capacity, CELL_CONDUCTANCE * footprint, DT);
            TemperatureSystem.addHeat(level, cell, -joules);
        }

        if (air.getTemperature() > 0) {
            double capacity = air.isReservoir() ? Double.POSITIVE_INFINITY : air.heatCapacity();
            double toAir = VolumeExchange.heat(volume, air.getTemperature(), capacity, open ? AIR_CONDUCTANCE_OPEN : AIR_CONDUCTANCE_SEALED, DT);
            air.addHeat(-toAir);
        }

        boolean boiling = VolumeSimulation.step(volume, VesselState.of(piece).stir, DT).boiling();
        if (open) {
            Vessel.Mouth mouth = Vessel.of(piece.type).mouth;
            VolumeExchange.equalize(volume, air, mouth.exchangeFlow, mouth.exchangeDiffusion, DT);
        }
        if (vented) {
            vent(level, pos, piece, volume, air);
        } else {
            VesselState.of(piece).tube = null;
        }
        double gauge = (volume.getGasPressure() - air.getGasPressure()) / 1000;
        return new Outcome(boiling, gauge, volume.getTemperature() - 273.15);
    }

    private static boolean heatFromBelow(Level level, BlockPos pos, Piece piece, Volume volume) {
        boolean heated = false;
        for (Piece below : Workspace.of(OctLevel.get(level), pos).pieces()) {
            HeaterSpec spec = below.type.get(ReagentTraits.HEATER);
            if (spec == null || below.maxY() != piece.y) {
                continue;
            }
            Heater heater = HeaterBehavior.settings(below.stack);
            double gap = heater.setpointC() + 273.15 - volume.getTemperature();
            double area = Math.max(0, Math.min(piece.maxX(), below.maxX()) - Math.max(piece.x, below.x))
                    * Math.max(0, Math.min(piece.maxZ(), below.maxZ()) - Math.max(piece.z, below.z));
            if (!heater.on() || area <= 0) {
                continue;
            }
            heated = true;
            double capacity = volume.heatCapacity();
            if (gap <= 0 || capacity <= 0) {
                continue;
            }
            double conductance = spec.contact * area / 16;
            double most = spec.watts * area / 16 * DT;
            volume.addHeat(Math.min(most, capacity * gap * VolumeExchange.share(conductance / capacity, DT)));
        }
        return heated;
    }

    private static void vent(Level level, BlockPos pos, Piece piece, ItemVolume volume, Volume air) {
        VesselState state = VesselState.of(piece);
        if (state.tube == null) {
            state.tube = new ItemVolume(TUBE_LITERS);
            fillHeadspace(state.tube, air);
        }
        ItemVolume tube = state.tube;
        VolumeExchange.equalize(volume, tube, TUBE_FLOW, TUBE_DIFFUSION, DT);
        if (air.getTemperature() > 0) {
            VolumeExchange.heat(tube, air.getTemperature(), Double.POSITIVE_INFINITY, TUBE_CONDUCTANCE, DT);
        }
        PhaseChange.step(tube, TUBE_CONDENSE);

        Piece receiver = Outlets.receiver(Workspace.of(OctLevel.get(level), pos), piece);
        double condensed = Liquids.liquidMl(tube);
        if (condensed > 0) {
            if (receiver == null) {
                Liquids.pour(tube, volume, condensed);
            } else {
                Liquids.modify(receiver.stack, receiver.type, target -> Liquids.pour(tube, target, Math.min(condensed, Liquids.freeMl(target, receiver.type))));
            }
        }
        if (volume.getGasPressure() < air.getGasPressure()) {
            VolumeExchange.equalize(volume, air, TUBE_FLOW, TUBE_DIFFUSION, DT);
            return;
        }
        double space = volume.getGasSpace();
        double excess = (volume.getGasPressure() - air.getGasPressure() - TUBE_RELIEF_KPA * 1000) * space / (GAS_CONSTANT * volume.getTemperature());
        double moved = Math.min(excess * VolumeExchange.share(TUBE_FLOW, DT), volume.getStateTotal(Volume.State.GAS));
        if (space <= 0 || moved <= 0) {
            return;
        }
        if (receiver == null) {
            volume.transferAmount(air, moved, Volume.State.GAS);
            return;
        }
        Liquids.modify(receiver.stack, receiver.type, target -> {
            if (target.getStateTotal(Volume.State.GAS) <= 0) {
                fillHeadspace(target, air);
            }
            volume.transferAmount(target, moved, Volume.State.GAS);
            PhaseChange.step(target, TUBE_CONDENSE);
        });
    }

    public static void sealed(Level level, BlockPos pos, Piece piece) {
        Volume air = air(level, pos, piece);
        Liquids.modify(piece.stack, piece.type, volume -> fillHeadspace(volume, air));
    }

    private static void fillHeadspace(Volume volume, Volume air) {
        if (volume.getTemperature() <= 0) {
            volume.setTemperature(air.getTemperature() > 0 ? air.getTemperature() : Liquids.ROOM_KELVIN);
        }
        VolumeExchange.equalize(volume, air, AT_ONCE, AT_ONCE, 1);
    }

    private static void giveWay(Level level, BlockPos pos, Piece piece, ClosureType closure, Volume air, double gaugeKpa) {
        Closures.remove(piece.stack);
        Liquids.modify(piece.stack, piece.type, volume -> {
            if (gaugeKpa > SPRAY_KPA) {
                Liquids.pour(volume, Liquids.emptyVolume(piece.type), Liquids.liquidMl(volume) * SPRAY_SHARE);
            }
            VolumeExchange.equalize(volume, air, AT_ONCE, 0, 1);
        });
        Vector3d rim = rim(pos, piece);
        if (closure.item != null) {
            ItemEntity popped = new ItemEntity(level, rim.x, rim.y + 0.05, rim.z, new ItemStack(closure.item.get()));
            double speed = Math.min(0.8, 0.2 + Math.max(0, gaugeKpa) / 300);
            popped.setDeltaMovement((level.random.nextDouble() - 0.5) * 0.1, speed, (level.random.nextDouble() - 0.5) * 0.1);
            popped.setDefaultPickUpDelay();
            level.addFreshEntity(popped);
            level.playSound(null, rim.x, rim.y, rim.z, closure.giveWay, SoundSource.BLOCKS, 0.5f, 1.8f);
        } else {
            level.playSound(null, rim.x, rim.y, rim.z, closure.giveWay, SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.POOF, rim.x, rim.y + 0.05, rim.z, 4, 0.03, 0.03, 0.03, 0.02);
        }
    }

    private static void sync(PartOctEntity entity, Piece piece, int status) {
        VesselState runtime = VesselState.of(piece);
        double ml = Liquids.liquidMl(piece.stack);
        ItemVolume volume = VolumeHelper.getItemVolume(piece.stack);
        double kelvin = volume == null ? 0 : volume.getTemperature();
        long time = entity.level() == null ? 0 : entity.level().getGameTime();
        int color = Liquids.color(piece.stack);
        double moles = volume == null ? 0 : volume.getStateTotal(null);
        boolean send = status != piece.runtime.status
                || color != runtime.syncedColor
                || time - runtime.lastSync >= SLOW_SYNC && Math.abs(moles - runtime.syncedMoles) > Math.max(1.0E-6, runtime.syncedMoles * 0.002)
                || Math.abs(ml - runtime.syncedMl) >= Math.max(0.5, Vessel.capacityMl(piece.type) * 0.002)
                || time - runtime.lastSync >= SLOW_SYNC && Math.abs(kelvin - runtime.syncedKelvin) >= 0.2;
        piece.runtime.status = status;
        if (send) {
            runtime.syncedMl = ml;
            runtime.syncedKelvin = kelvin;
            runtime.syncedMoles = moles;
            runtime.syncedColor = color;
            runtime.lastSync = time;
            entity.changed();
        } else {
            entity.setChanged();
        }
    }

    private static void setStatus(PartOctEntity entity, Piece piece, int status) {
        if (piece.runtime.status != status) {
            piece.runtime.status = status;
            entity.changed();
        }
    }

    public static Volume air(Level level, BlockPos pos, Piece piece) {
        OctGetter octs = OctLevel.get(level);
        OctPos above = point(pos, piece.x + piece.width() / 2, piece.maxY(), piece.z + piece.depth() / 2);
        for (int step = 0; step < 3; step++) {
            OctPos at = above.relative(Direction.UP, step);
            if (Parts.isPart(octs.getBlockState(at))) {
                continue;
            }
            Volume volume = VolumeHelper.getVolumeSoft(level, at);
            if (volume != null && volume.getTemperature() > 0) {
                return volume;
            }
            break;
        }
        return levelAir(level);
    }

    private static PlanetAtmosphereVolume levelAir(Level level) {
        PlanetAtmosphereVolume air = LEVEL_AIR.computeIfAbsent(level, key -> {
            PlanetAtmosphereVolume created = new PlanetAtmosphereVolume();
            created.updateVolume(1000);
            return created;
        });
        air.fill(AtmosphereSystem.levelAtmosphere(level));
        return air;
    }

    public static OctPos cell(BlockPos pos, Piece piece) {
        return point(pos, piece.x + piece.width() / 2, piece.y, piece.z + piece.depth() / 2);
    }

    private static OctPos point(BlockPos pos, int x, int y, int z) {
        BlockPos host = pos.offset(Math.floorDiv(x, 16), Math.floorDiv(y, 16), Math.floorDiv(z, 16));
        return new OctPos(host, Parts.octant(Math.floorMod(x, 16), Math.floorMod(y, 16), Math.floorMod(z, 16)));
    }

    private static Vector3d rim(BlockPos pos, Piece piece) {
        return new Vector3d(pos.getX() + (piece.x + piece.width() / 2.0) / 16, pos.getY() + piece.maxY() / 16.0, pos.getZ() + (piece.z + piece.depth() / 2.0) / 16);
    }

    private record Outcome(boolean boiling, double gaugeKpa, double celsius) {
    }
}
