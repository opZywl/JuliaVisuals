/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.smoke;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import xyz.zywl.visuals.core.Command;
import xyz.zywl.visuals.core.Core;
import xyz.zywl.visuals.gui.GuiCheck;
import xyz.zywl.visuals.gui.ZywlScreen;
import xyz.zywl.visuals.hook.Bridge;
import xyz.zywl.visuals.hook.Hooks;
import xyz.zywl.visuals.module.Module;
import xyz.zywl.visuals.setting.BooleanSetting;
import xyz.zywl.visuals.setting.ModeSetting;
import xyz.zywl.visuals.setting.Setting;
import xyz.zywl.visuals.setting.SliderSetting;

final class Probe {
    private Probe() {
    }

    static boolean running() {
        return Core.instance != null && Core.instance.isRunning();
    }

    static String state() {
        Core visuals = Core.instance;
        StringBuilder text = new StringBuilder();
        text.append("hooks=").append(new java.util.TreeSet<String>(Hooks.INSTALLED));
        text.append(" dataDir=").append(visuals.getDataDir());
        text.append(" modules=");
        for (Module module : visuals.getModules().getModules()) {
            text.append(module.getId()).append(':').append(module.isEnabled()).append(' ');
        }
        return text.toString();
    }

    static void enableAll() {
        for (Module module : Core.instance.getModules().getModules()) {
            module.setEnabled(true);
        }
    }

    static void applyUiTheme() {
        for (Module module : Core.instance.getModules().getModules()) {
            for (Module.HeaderAction action : module.headerActions()) {
                if (action.label.startsWith("Apply mod theme")) {
                    action.action.run();
                }
            }
        }
    }

    static void openMenu() {
        Minecraft.getMinecraft().displayGuiScreen(new ZywlScreen(null));
    }

    static List<String> moduleIds() {
        List<String> ids = new ArrayList<String>();
        for (Module module : Core.instance.getModules().getModules()) {
            ids.add(module.getId());
        }
        return ids;
    }

    static boolean selectModule(String id) {
        if (Minecraft.getMinecraft().currentScreen instanceof ZywlScreen) {
            ((ZywlScreen) Minecraft.getMinecraft().currentScreen).selectModuleForTest(id);
            return true;
        }
        return false;
    }

    static void openSettings() {
        if (Minecraft.getMinecraft().currentScreen instanceof ZywlScreen) {
            ((ZywlScreen) Minecraft.getMinecraft().currentScreen).openSettingsForTest();
        }
    }

    static void openGuide() {
        if (Minecraft.getMinecraft().currentScreen instanceof ZywlScreen) {
            ((ZywlScreen) Minecraft.getMinecraft().currentScreen).openGuideForTest();
        }
    }

    static void skipGuide() throws Exception {
        java.lang.reflect.Method done = Class.forName("xyz.zywl.visuals.gui.MenuMemory").getDeclaredMethod("guideDone", boolean.class);
        done.setAccessible(true);
        done.invoke(null, true);
    }

    static boolean guiCheckFinished() {
        return new java.io.File(Core.instance.getDataDir(), "logs/gui-check.txt").isFile() && !GuiCheck.isRunning();
    }

    static String guiCheckSummary() {
        return GuiCheck.lastSummary + " found=" + GuiCheck.lastCount;
    }

    static void moveMenu(double x, double y) {
        xyz.zywl.visuals.gui.MenuPrefs.PANEL_X.set(x);
        xyz.zywl.visuals.gui.MenuPrefs.PANEL_Y.set(y);
    }

    private static Object screenField(String name) throws Exception {
        java.lang.reflect.Field field = ZywlScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(Minecraft.getMinecraft().currentScreen);
    }

    private static Object screenCall(String name, Class<?>[] types, Object... values) throws Exception {
        java.lang.reflect.Method method = ZywlScreen.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(Minecraft.getMinecraft().currentScreen, values);
    }

    private static String moveState() throws Exception {
        return "x=" + xyz.zywl.visuals.gui.MenuPrefs.PANEL_X.getFloat() + " y=" + xyz.zywl.visuals.gui.MenuPrefs.PANEL_Y.getFloat() + " mode=" + screenField("moveMode") + " moving=" + screenField("movingPanel") + " movable=" + screenField("movable") + " button=" + screenField("moveBtnX") + "," + screenField("moveBtnY") + "," + screenField("moveBtnS");
    }

    private static Object press(float x, float y) throws Exception {
        return screenCall("movePressed", new Class<?>[]{float.class, float.class, int.class}, x, y, 0);
    }

    private static boolean moving() throws Exception {
        return ((Boolean) screenField("movingPanel")).booleanValue();
    }

    private static void dragTo(float x, float y) throws Exception {
        if (moving()) {
            screenCall("moveDrag", new Class<?>[]{float.class, float.class}, x, y);
        }
    }

    private static void release() throws Exception {
        if (moving()) {
            screenCall("moveReleased", new Class<?>[0]);
        }
    }

    static String dragMenuWithButton(float dx, float dy) throws Exception {
        float x = ((Float) screenField("moveBtnX")).floatValue() + 3.0f;
        float y = ((Float) screenField("moveBtnY")).floatValue() + 3.0f;
        Object pressed = press(x, y);
        dragTo(x + dx, y + dy);
        release();
        return "pressed=" + pressed + " " + moveState();
    }

    static String clickMoveButton() throws Exception {
        float x = ((Float) screenField("moveBtnX")).floatValue() + 3.0f;
        float y = ((Float) screenField("moveBtnY")).floatValue() + 3.0f;
        Object pressed = press(x, y);
        release();
        return "pressed=" + pressed + " " + moveState();
    }

    static String dragPanel(float dx, float dy) throws Exception {
        float px = ((Float) screenField("panelX")).floatValue() + 200.0f;
        float py = ((Float) screenField("panelY")).floatValue() + 100.0f;
        Object pressed = press(px, py);
        dragTo(px + dx, py + dy);
        release();
        return "pressed=" + pressed + " " + moveState();
    }

    private static String savedSidebar;

    static void sidebar(String style) {
        if (savedSidebar == null) {
            savedSidebar = xyz.zywl.visuals.gui.MenuPrefs.SIDEBAR.get().name();
        }
        xyz.zywl.visuals.gui.MenuPrefs.SIDEBAR.set(xyz.zywl.visuals.gui.MenuPrefs.SidebarStyle.valueOf(style));
    }

    static void restoreSidebar() {
        if (savedSidebar != null) {
            xyz.zywl.visuals.gui.MenuPrefs.SIDEBAR.set(xyz.zywl.visuals.gui.MenuPrefs.SidebarStyle.valueOf(savedSidebar));
            savedSidebar = null;
        }
    }

    static void fullScreen(boolean on) {
        xyz.zywl.visuals.gui.MenuPrefs.FULL_SCREEN.set(on);
    }

    static void reinstall() {
        Core.instance.pause();
        Core.instance.resume();
    }

    static String weaponState() {
        StringBuilder out = new StringBuilder();
        net.minecraft.client.entity.EntityPlayerSP me = Minecraft.getMinecraft().thePlayer;
        out.append("swinging=").append(me.isSwingInProgress).append(" swingInt=").append(me.swingProgressInt).append(" swing=").append(me.swingProgress).append(' ');
        out.append("controller=").append(Minecraft.getMinecraft().playerController.getClass().getName()).append(' ');
        out.append("active=").append(Bridge.active()).append(" inWorld=").append(Bridge.inWorldRender()).append(' ');
        out.append("frame=").append(xyz.zywl.visuals.fx.FxFrame.currentFrame());
        out.append(" game=").append(xyz.zywl.visuals.core.GameClock.nanos());
        out.append(" client=").append(xyz.zywl.visuals.core.ClientClock.nanos());
        Module weapons = Core.instance.getModules().get("weapons");
        for (Class<?> type = weapons.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (!field.getType().getSimpleName().equals("ViewModels")) continue;
                try {
                    field.setAccessible(true);
                    dump(out, field.get(weapons), "views", 3);
                } catch (Throwable failure) {
                    out.append(" failed=").append(failure);
                }
            }
        }
        return out.toString();
    }

    private static void dump(StringBuilder out, Object value, String path, int depth) throws Exception {
        if (value == null) {
            return;
        }
        for (Class<?> type = value.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                Class<?> kind = field.getType();
                String name = path + "." + field.getName();
                if (kind == float.class || kind == int.class || kind == boolean.class || kind == long.class || kind == double.class || kind == String.class) {
                    out.append(' ').append(name).append('=').append(field.get(value));
                } else if (kind == float[].class) {
                    out.append(' ').append(name).append('=').append(java.util.Arrays.toString((float[])field.get(value)));
                } else if (depth > 0 && kind.getName().startsWith("xyz.zywl.visuals.module.weapons.") && (name.endsWith(".right") || name.endsWith(".anim") || name.endsWith(".pose") || name.endsWith(".motion") || name.endsWith(".def"))) {
                    dump(out, field.get(value), name, depth - 1);
                }
            }
        }
    }

    static boolean command(String text) {
        return Command.runTyped(text);
    }

    static void save() {
        Core.instance.getConfig().saveIfDirty();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static List<Sweep> sweep() {
        List<Sweep> all = new ArrayList<Sweep>();
        for (final Module module : Core.instance.getModules().getModules()) {
            for (final Setting setting : module.getSettings()) {
                final String name = module.getId() + "." + setting.getId();
                if (setting instanceof BooleanSetting) {
                    final BooleanSetting toggle = (BooleanSetting) setting;
                    if (toggle.isSectionSwitch()) {
                        continue;
                    }
                    final boolean original = toggle.get();
                    all.add(new Sweep(name + "=" + !original, new Runnable() {
                        @Override
                        public void run() {
                            toggle.set(!original);
                        }
                    }));
                    all.add(new Sweep(name + "=" + original, new Runnable() {
                        @Override
                        public void run() {
                            toggle.set(original);
                        }
                    }));
                } else if (setting instanceof ModeSetting) {
                    final ModeSetting mode = (ModeSetting) setting;
                    final Enum original = mode.get();
                    for (final Enum value : (Enum[]) mode.getValues()) {
                        all.add(new Sweep(name + "=" + value.name(), new Runnable() {
                            @Override
                            public void run() {
                                mode.set(value);
                            }
                        }));
                    }
                    all.add(new Sweep(name + "=" + original.name(), new Runnable() {
                        @Override
                        public void run() {
                            mode.set(original);
                        }
                    }));
                } else if (setting instanceof SliderSetting) {
                    final SliderSetting slider = (SliderSetting) setting;
                    final double original = slider.get();
                    all.add(new Sweep(name + "=max", new Runnable() {
                        @Override
                        public void run() {
                            slider.set(slider.getMax());
                        }
                    }));
                    all.add(new Sweep(name + "=restore", new Runnable() {
                        @Override
                        public void run() {
                            slider.set(original);
                        }
                    }));
                }
            }
        }
        return all;
    }

    static final class Sweep {
        final String name;
        final Runnable action;

        Sweep(String name, Runnable action) {
            this.name = name;
            this.action = action;
        }
    }
}
