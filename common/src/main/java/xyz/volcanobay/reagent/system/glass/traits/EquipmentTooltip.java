package xyz.volcanobay.reagent.system.glass.traits;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.empiric.api.atmosphere.Volume;
import xyz.volcanobay.empiric.api.atmosphere.VolumeHelper;
import xyz.volcanobay.empiric.api.atmosphere.volume.ItemVolume;
import xyz.volcanobay.empiric.api.chemistry.Chemical;
import xyz.volcanobay.empiric.api.chemistry.ChemicalComponent;
import xyz.volcanobay.empiric.api.chemistry.sim.Solutions;
import xyz.volcanobay.empiric.api.part.PartTooltip;
import xyz.volcanobay.empiric.api.part.Piece;
import xyz.volcanobay.empiric.api.ui.tooltip.TooltipBehavior;
import xyz.volcanobay.empiric.api.ui.tooltip.TooltipContent;
import xyz.volcanobay.empiric.core.ui.Widget;
import xyz.volcanobay.empiric.core.ui.layout.Align;
import xyz.volcanobay.empiric.core.ui.layout.FlexLayout;
import xyz.volcanobay.empiric.core.ui.layout.Insets;
import xyz.volcanobay.empiric.core.ui.widget.Label;
import xyz.volcanobay.reagent.core.Constants;
import xyz.volcanobay.reagent.system.glass.sim.HeaterBehavior;
import xyz.volcanobay.reagent.core.ReagentComponents.Heater;
import xyz.volcanobay.reagent.system.glass.ClosureType;
import xyz.volcanobay.reagent.system.glass.Closures;
import xyz.volcanobay.reagent.system.glass.Contents;
import xyz.volcanobay.reagent.system.glass.Liquids;
import xyz.volcanobay.reagent.system.glass.ReagentTraits;
import xyz.volcanobay.reagent.system.glass.VesselState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class EquipmentTooltip implements PartTooltip {

    public static final EquipmentTooltip INSTANCE = new EquipmentTooltip();
    public static final String THEME = Constants.id("vanilla").toString();

    private static final String TITLE = "#FFFFFF";
    private static final String DETAIL = "#AAAAAA";
    private static final String HINT = "#555555";
    private static final float HINT_SCALE = 0.5f;
    private static final String GOOD = "#55FF55";
    private static final String WARN = "#FFAA00";
    private static final String BAD = "#FF5555";
    private static final double EPSILON = 1.0E-9;

    private EquipmentTooltip() {
    }

    @Override
    public TooltipBehavior tooltip(Ref piece) {
        return new Behavior(piece);
    }

    public static final class Line {
        public final String text;
        /** A theme colour key or {@code #RRGGBB} */
        public final String color;
        public final @Nullable String hint;

        public Line(String text, String color, @Nullable String hint) {
            this.text = text;
            this.color = color;
            this.hint = hint;
        }

        public Line(String text, String color) {
            this(text, color, null);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Line line && line.text.equals(text) && line.color.equals(color) && Objects.equals(line.hint, hint);
        }

        @Override
        public int hashCode() {
            return Objects.hash(text, color, hint);
        }
    }

    public static List<Line> lines(Piece piece, boolean unfolded) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(piece.stack.getHoverName().getString(), TITLE));
        if (Vessel.holds(piece.type)) {
            vessel(piece, unfolded, lines);
        }
        if (piece.type.has(ReagentTraits.HEATER)) {
            Heater heater = HeaterBehavior.settings(piece.stack);
            lines.add(heater.on() ? new Line(text("on"), GOOD) : new Line(text("off"), BAD));
            lines.add(new Line(text("setpoint", heater.setpointC()), DETAIL));
        }
        return lines;
    }

    private static void vessel(Piece piece, boolean unfolded, List<Line> lines) {
        ItemVolume volume = VolumeHelper.getItemVolume(piece.stack);
        lines.add(new Line(text("volume", String.format("%.0f", Liquids.liquidMl(piece.stack)), String.format("%.0f", Vessel.capacityMl(piece.type))), DETAIL));
        if (volume != null && volume.getTemperature() > 0) {
            String state = text("temperature", String.format("%.1f", volume.getTemperature() - 273.15));
            double atm = volume.getGasPressure() / 101325;
            if (volume.getStateTotal(Volume.State.GAS) > 0 && Math.abs(atm - 1) > 0.05) {
                state += ", " + text("pressure", String.format("%.2f", atm));
            }
            lines.add(new Line(state, DETAIL));
        }
        ClosureType closure = Closures.get(piece.stack);
        if (closure != null) {
            lines.add(new Line(text("sealed", Component.translatable("closure." + closure.id.getNamespace() + "." + closure.id.getPath()).getString()), DETAIL));
        }
        if (piece.runtime.has(VesselState.BOILING)) {
            lines.add(new Line(text("boiling"), WARN));
        }
        if (piece.runtime.has(VesselState.STIRRING)) {
            lines.add(new Line(text("stirring"), DETAIL));
        }
        if (piece.runtime.has(VesselState.PRESSURISED)) {
            lines.add(new Line(text("pressurised"), WARN));
        }
        if (piece.runtime.has(VesselState.VACUUM)) {
            lines.add(new Line(text("vacuum"), WARN));
        }
        if (piece.runtime.has(VesselState.STRAINED)) {
            lines.add(new Line(text("strained"), BAD));
        }
        for (ItemStack item : Contents.items(piece.stack)) {
            lines.add(new Line(text("item", item.getCount(), item.getHoverName().getString()), DETAIL));
        }
        List<Amount> amounts = amounts(volume, closure != null);
        if (amounts.isEmpty()) {
            lines.add(new Line(text("empty"), DETAIL));
        } else if (!unfolded) {
            lines.add(new Line(text("contents.folded"), DETAIL, text("contents.hint")));
        } else {
            lines.add(new Line(text("contents"), DETAIL));
            for (Amount amount : amounts) {
                lines.add(new Line(" " + text("contents.line", moles(amount.moles()), name(amount.chemical()), text("state." + amount.state())),
                        String.format("#%06X", amount.chemical().getColor() & 0xFFFFFF)));
            }
        }
    }

    private record Amount(Chemical chemical, String state, double moles) {
    }

    private static List<Amount> amounts(@Nullable ItemVolume volume, boolean sealed) {
        List<Amount> amounts = new ArrayList<>();
        if (volume == null) {
            return amounts;
        }
        for (ChemicalComponent component : volume.getChemicalComponentsList().values()) {
            Chemical chemical = component.chemical;
            for (Volume.State state : Volume.State.values()) {
                double moles = component.getAmount(state);
                if (moles > EPSILON && (sealed || state != Volume.State.GAS)) {
                    boolean dissolved = state == Volume.State.LIQUID && Solutions.isDissolved(volume, chemical);
                    amounts.add(new Amount(chemical, dissolved ? "dissolved" : state.name().toLowerCase(), moles));
                }
            }
        }
        amounts.sort(Comparator.comparingDouble(Amount::moles).reversed());
        return amounts;
    }

    private static String moles(double moles) {
        if (moles >= 1) {
            return text("mol", String.format("%.3f", moles));
        }
        if (moles >= 1.0E-3) {
            return text("mmol", String.format("%.2f", moles * 1.0E3));
        }
        return text("umol", String.format("%.1f", moles * 1.0E6));
    }

    private static String name(Chemical chemical) {
        ResourceLocation id = ResourceLocation.tryParse(chemical.getName());
        return id == null ? chemical.getName() : Component.translatable("chemical." + id.getNamespace() + "." + id.getPath()).getString();
    }

    private static String text(String key, Object... args) {
        return Component.translatable("tooltip.reagent." + key, args).getString();
    }

    private record Behavior(Ref ref) implements TooltipBehavior {

        @Override
        public void tooltip(TooltipContent content, Player viewer) {
            Piece piece = ref.get();
            if (piece == null) {
                return;
            }
            content.padding(Insets.of(5));
            content.layout(FlexLayout.column(1).align(Align.STRETCH));
            for (Line line : lines(piece, viewer.isShiftKeyDown())) {
                Label label = new Label(line.text).textColor(line.color).shadow(true);
                if (line.hint == null) {
                    content.line(label);
                    continue;
                }
                Widget row = new Widget().layout(FlexLayout.row(3).align(Align.CENTER));
                row.add(label);
                row.add(new Label(line.hint).textColor(HINT).scale(HINT_SCALE));
                content.line(row);
            }
        }

        @Override
        public int tooltipRevision(Player viewer) {
            Piece piece = ref.get();
            return piece == null ? 0 : lines(piece, viewer.isShiftKeyDown()).hashCode();
        }

        @Override
        public String tooltipTheme() {
            return THEME;
        }

        @Override
        public boolean canInteract(Player viewer) {
            return false;
        }
    }
}
