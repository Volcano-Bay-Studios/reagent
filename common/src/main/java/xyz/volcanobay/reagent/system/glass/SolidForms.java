package xyz.volcanobay.reagent.system.glass;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import xyz.volcanobay.reagent.core.Constants;

import java.util.ArrayList;
import java.util.List;

public final class SolidForms {

    private static final List<SolidForm> FORMS = new ArrayList<>();

    public static final SolidForm POWDER = register(new SolidForm(Constants.id("powder"), 0.05));
    public static final SolidForm CRYSTAL = register(new SolidForm(Constants.id("crystal"), 0.05));
    public static final SolidForm HARD = register(new SolidForm(Constants.id("hard"), 0.1));
    public static final SolidForm CURD = register(new SolidForm(Constants.id("curd"), 0.1));
    public static final SolidForm PASTE = register(new SolidForm(Constants.id("paste"), 0.1));

    private SolidForms() {
    }

    public static synchronized SolidForm register(SolidForm form) {
        FORMS.add(form);
        return form;
    }

    public static synchronized @Nullable SolidForm get(ResourceLocation id) {
        for (SolidForm form : FORMS) {
            if (form.id.equals(id)) {
                return form;
            }
        }
        return null;
    }

    public static SolidForm named(String name) {
        SolidForm form = get(name.contains(":") ? ResourceLocation.parse(name) : Constants.id(name));
        return form == null ? POWDER : form;
    }

    public static synchronized int index(SolidForm form) {
        return Math.max(0, FORMS.indexOf(form));
    }

    public static synchronized List<SolidForm> all() {
        return List.copyOf(FORMS);
    }
}
