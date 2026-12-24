/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.smoke;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

public final class Driver {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final File out;
    private final String mode;
    private final String scenario;
    private final List<Step> steps = new ArrayList<Step>();
    private final PrintWriter report;
    private int index;
    private int delay;
    private int elapsed;
    private boolean started;
    private boolean finished;
    private String pendingShot;
    private boolean built;

    public Driver(File out, String mode, String scenario) {
        this.out = out;
        this.mode = mode;
        this.scenario = scenario;
        out.mkdirs();
        try {
            this.report = new PrintWriter(Files.newBufferedWriter(new File(out, "report.txt").toPath(), StandardCharsets.UTF_8), true);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private void log(String line) {
        this.report.println(System.currentTimeMillis() + " " + line);
        this.report.flush();
    }

    private void error(String where, Throwable failure) {
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        log("ERROR " + where + "\n" + text);
    }

    private interface Check {
        boolean ok() throws Exception;
    }

    private static final class Step {
        final String name;
        final Runnable action;
        final Check until;
        final int wait;
        final int timeout;

        Step(String name, Runnable action, Check until, int wait, int timeout) {
            this.name = name;
            this.action = action;
            this.until = until;
            this.wait = wait;
            this.timeout = timeout;
        }
    }

    private void run(String name, int wait, Runnable action) {
        this.steps.add(new Step(name, action, null, wait, 0));
    }

    private void until(String name, int timeout, Check check) {
        this.steps.add(new Step(name, null, check, 0, timeout));
    }

    private void shot(final String name) {
        run("shot " + name, 2, new Runnable() {
            @Override
            public void run() {
                Driver.this.pendingShot = name;
            }
        });
    }

    private void say(final String message, int wait) {
        run("say " + message, wait, new Runnable() {
            @Override
            public void run() {
                mc.thePlayer.sendChatMessage(message);
            }
        });
    }

    private void build() {
        if ("mods".equals(this.mode)) {
            prepareGame();
        }
        if (!"lunar".equals(this.mode)) until("main menu", 12000, new Check() {
            @Override
            public boolean ok() {
                return mc.currentScreen != null && mc.theWorld == null && mc.currentScreen.getClass().getSimpleName().contains("Menu");
            }
        });
        run("options", 5, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.saveOptions();
            }
        });
        if ("zavz".equals(this.mode)) {
            run("ready flag", 0, new Runnable() {
                @Override
                public void run() {
                    write("ready.flag", "ready");
                }
            });
            until("injection finished", 4000, new Check() {
                @Override
                public boolean ok() throws IOException {
                    File flag = new File(out, "injected.flag");
                    if (!flag.isFile()) {
                        return false;
                    }
                    log("injection result: " + new String(Files.readAllBytes(flag.toPath()), StandardCharsets.UTF_8));
                    return true;
                }
            });
        }
        shot("01-main-menu");
        if (mc.theWorld == null) {
            enterWorld("first");
        }
        shot("02-first-entry");
        run("state", 1, new Runnable() {
            @Override
            public void run() {
                logState();
            }
        });
        if ("dimension".equals(this.scenario)) {
            dimension(-1, "dimension-nether");
            dimension(0, "dimension-overworld");
        } else if ("menu".equals(this.scenario)) {
            menuStudy();
        } else {
            prepareHud();
            shot("03-default-hud");
            if ("asis".equals(this.scenario)) {
                asIs();
            } else if ("full".equals(this.scenario)) {
                visualsTour();
            } else if (this.scenario.startsWith("sweep")) {
                enableEverything();
                sweep();
            }
        }
        run("finish", 0, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
    }

    private void prepareGame() {
        run("nothing", 0, new Runnable() {
            @Override
            public void run() {
            }
        });
    }

    private void enterWorld(final String folder) {
        run("enter world " + folder, 0, new Runnable() {
            @Override
            public void run() {
                WorldSettings settings = new WorldSettings(4815162342L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT);
                settings.enableCommands();
                mc.launchIntegratedServer("smoke-" + folder, "smoke-" + folder, settings);
            }
        });
        until("in world", 3000, new Check() {
            @Override
            public boolean ok() {
                return mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null && mc.thePlayer.ticksExisted > 40;
            }
        });
    }

    private void prepareHud() {
        say("/gamemode 0", 2);
        say("/time set 6000", 2);
        say("/weather clear 100000", 2);
        say("/effect @p resistance 100000 5 true", 2);
        say("/effect @p saturation 100000 1 true", 2);
        say("/give @p diamond_sword", 2);
        say("/give @p golden_apple 32", 2);
        say("/give @p stone 64", 2);
        say("/give @p bow", 2);
        say("/replaceitem entity @p slot.armor.chest diamond_chestplate", 2);
        say("/replaceitem entity @p slot.armor.head diamond_helmet", 2);
        say("/xp 35L", 2);
        say("/scoreboard objectives add smoke dummy Julia", 2);
        say("/scoreboard objectives setdisplay sidebar smoke", 2);
        say("/scoreboard objectives setdisplay list smoke", 2);
        say("/scoreboard players set JuliaTest smoke 42", 2);
        say("/scoreboard players set line_two smoke 7", 2);
        say("/summon Zombie ~2 ~ ~ {NoAI:1,CustomName:\"Target\",CustomNameVisible:1}", 2);
        say("/summon Zombie ~2 ~ ~2 {NoAI:1}", 2);
        say("/summon Villager ~-3 ~ ~1 {NoAI:1}", 2);
        run("chat lines", 10, new Runnable() {
            @Override
            public void run() {
                for (int line = 1; line <= 4; line++) {
                    mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText("Julia smoke chat line " + line));
                }
                mc.thePlayer.inventory.currentItem = 0;
            }
        });
    }

    private void enableEverything() {
        run("enable all sections", 20, new Runnable() {
            @Override
            public void run() {
                Probe.enableAll();
                Probe.applyUiTheme();
                logState();
            }
        });
    }

    private void visualsTour() {
        run("title", 4, new Runnable() {
            @Override
            public void run() {
                mc.thePlayer.sendChatMessage("/title @p title {\"text\":\"Smoke\"}");
            }
        });
        shot("04-vanilla-with-title");
        enableEverything();
        shot("05-all-sections");
        attackSequence("06-hit", 3);
        shot("07-after-hits");
        attackSequence("08-kill", 6);
        shot("09-after-kill");
        say("/summon Zombie ~2 ~ ~ {NoAI:1}", 8);
        say("/tp @p ~ ~8 ~", 4);
        until("landed", 200, new Check() {
            @Override
            public boolean ok() {
                return mc.thePlayer.onGround;
            }
        });
        shot("10-landing");
        run("third person", 12, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 1;
            }
        });
        shot("11-third-person");
        run("first person", 6, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 0;
            }
        });
        run("open chat", 8, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(new GuiChat("/zywl"));
            }
        });
        shot("12-chat-open");
        run("open inventory", 8, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            }
        });
        shot("13-inventory");
        run("close screen", 4, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(null);
            }
        });
        run("tab list down", 6, new Runnable() {
            @Override
            public void run() {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindPlayerList.getKeyCode(), true);
            }
        });
        shot("14-tab-list");
        run("tab list up", 2, new Runnable() {
            @Override
            public void run() {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindPlayerList.getKeyCode(), false);
            }
        });
        run("debug on", 4, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.showDebugInfo = true;
            }
        });
        shot("15-f3");
        run("debug off", 2, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.showDebugInfo = false;
            }
        });
        say("/time set 18000", 4);
        say("/weather thunder 100000", 40);
        shot("16-night-storm");
        say("/time set 6000", 2);
        say("/weather clear 100000", 20);
        menuTour();
        dimension(-1, "17-nether");
        dimension(0, "18-back-overworld");
        dimension(1, "19-end");
        dimension(0, "20-back-overworld");
        run("uncommon gui scale", 6, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.guiScale = 3;
            }
        });
        shot("21-gui-scale-3");
        run("back to gui scale 2", 6, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.guiScale = 2;
            }
        });
        run("leave world", 0, new Runnable() {
            @Override
            public void run() {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
        });
        until("menu after leaving", 1200, new Check() {
            @Override
            public boolean ok() {
                return mc.currentScreen != null && mc.theWorld == null;
            }
        });
        shot("22-menu-after-leaving");
        enterWorld("second");
        shot("23-second-world");
        run("save", 2, new Runnable() {
            @Override
            public void run() {
                Probe.save();
            }
        });
    }

    private void weaponLog(final String label, int wait) {
        run("weapon log " + label, wait, new Runnable() {
            @Override
            public void run() {
                log("WEAPON " + label + " " + Probe.weaponState());
            }
        });
    }

    private void realClick(final String label) {
        run("real click " + label, 1, new Runnable() {
            @Override
            public void run() {
                KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
            }
        });
        weaponLog(label + "-1", 1);
        weaponLog(label + "-2", 1);
    }

    private void asIs() {
        if ("lateinstall".equals(System.getProperty("smoke.variant"))) {
            run("reinstall in world", 40, new Runnable() {
                @Override
                public void run() {
                    Probe.reinstall();
                }
            });
        }
        weaponLog("idle-1", 20);
        realClick("click");
        shot("a-click");
        run("after click", 20, new Runnable() {
            @Override
            public void run() {
            }
        });
        run("third for swing", 10, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 2;
            }
        });
        run("idle third", 2, new Runnable() {
            @Override
            public void run() {
            }
        });
        shot("a-third-idle");
        run("rest third", 10, new Runnable() {
            @Override
            public void run() {
            }
        });
        realClick("thirdclick");
        shot("a-third-swing");
        run("first again", 20, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 0;
            }
        });
        weaponLog("idle-2", 2);
        run("first swing", 1, new Runnable() {
            @Override
            public void run() {
                mc.thePlayer.swingItem();
            }
        });
        weaponLog("swing-1", 1);
        weaponLog("swing-2", 1);
        weaponLog("swing-3", 1);
        weaponLog("swing-4", 20);
        attackSequence("a-hit", 3);
        run("third person", 5, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 1;
            }
        });
        walk("a-third", 50);
        run("first person", 5, new Runnable() {
            @Override
            public void run() {
                mc.gameSettings.thirdPersonView = 0;
            }
        });
        walk("a-first", 30);
        for (int i = 0; i < 4; i++) {
            run("swing", 2, new Runnable() {
                @Override
                public void run() {
                    mc.thePlayer.swingItem();
                }
            });
            shot("a-swing-" + i);
            run("rest", 8, new Runnable() {
                @Override
                public void run() {
                }
            });
        }
    }

    private void walk(String name, int ticks) {
        for (int i = 0; i < ticks; i++) {
            run("walk", 1, new Runnable() {
                @Override
                public void run() {
                    KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
                    mc.thePlayer.setSprinting(true);
                }
            });
            if (i == ticks / 2 || i == ticks - 1) {
                shot(name + "-" + i);
            }
        }
        run("stop", 5, new Runnable() {
            @Override
            public void run() {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
            }
        });
    }

    private void attackSequence(final String name, int hits) {
        for (int hit = 1; hit <= hits; hit++) {
            run("attack", 3, new Runnable() {
                @Override
                public void run() {
                    Entity target = nearestZombie();
                    if (target != null) {
                        mc.thePlayer.swingItem();
                        mc.playerController.attackEntity(mc.thePlayer, target);
                    }
                }
            });
            shot(name + "-" + hit);
            run("cooldown", 10, new Runnable() {
                @Override
                public void run() {
                }
            });
        }
    }

    private Entity nearestZombie() {
        Entity best = null;
        double distance = 36;
        for (Object candidate : mc.theWorld.loadedEntityList) {
            if (candidate instanceof EntityZombie) {
                EntityZombie zombie = (EntityZombie) candidate;
                double squared = zombie.getDistanceSqToEntity(mc.thePlayer);
                if (squared < distance && !zombie.isDead) {
                    best = zombie;
                    distance = squared;
                }
            }
        }
        return best;
    }

    private void menuStudy() {
        run("enable sections", 10, new Runnable() {
            @Override
            public void run() {
                Probe.enableAll();
            }
        });
        run("open menu", 60, new Runnable() {
            @Override
            public void run() {
                Probe.openMenu();
            }
        });
        shot("study-00-open-with-guide");
        run("select weapons", 10, new Runnable() {
            @Override
            public void run() {
                Probe.selectModule("weapons");
            }
        });
        shot("study-01-weapons-500ms");
        run("wait", 60, new Runnable() {
            @Override
            public void run() {
            }
        });
        shot("study-02-weapons-3500ms");
        run("skip guide", 40, new Runnable() {
            @Override
            public void run() {
                try {
                    Probe.skipGuide();
                } catch (Exception failure) {
                    error("skip guide", failure);
                }
            }
        });
        shot("study-03-after-skip-guide");
        run("reopen", 60, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(null);
                Probe.openMenu();
            }
        });
        shot("study-04-reopened");
        run("select ui", 60, new Runnable() {
            @Override
            public void run() {
                Probe.selectModule("ui");
            }
        });
        shot("study-05-ui");
        run("select dynamic skies", 60, new Runnable() {
            @Override
            public void run() {
                Probe.selectModule("dynamic_skies");
            }
        });
        shot("study-06-skies");
        run("close before gui check", 20, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(null);
            }
        });
        run("gui check", 20, new Runnable() {
            @Override
            public void run() {
                Probe.command("/zywl gui check");
            }
        });
        until("gui check done", 144000, new Check() {
            @Override
            public boolean ok() {
                return Probe.guiCheckFinished();
            }
        });
        run("gui check summary", 5, new Runnable() {
            @Override
            public void run() {
                log("JULIA gui check: " + Probe.guiCheckSummary());
            }
        });
        run("close", 5, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(null);
            }
        });
    }

    private void menuTour() {
        run("open visuals menu", 15, new Runnable() {
            @Override
            public void run() {
                Probe.openMenu();
            }
        });
        shot("menu-00-open");
        run("menu modules", 1, new Runnable() {
            @Override
            public void run() {
                int at = Driver.this.index + 1;
                int number = 1;
                for (final String id : Probe.moduleIds()) {
                    final String label = String.format("menu-%02d-%s", number++, id);
                    Driver.this.steps.add(at++, new Step("menu select " + id, new Runnable() {
                        @Override
                        public void run() {
                            Probe.selectModule(id);
                        }
                    }, null, 8, 0));
                    Driver.this.steps.add(at++, new Step("shot " + label, new Runnable() {
                        @Override
                        public void run() {
                            Driver.this.pendingShot = label;
                        }
                    }, null, 2, 0));
                }
            }
        });
        run("menu settings", 8, new Runnable() {
            @Override
            public void run() {
                Probe.openSettings();
            }
        });
        shot("menu-90-settings");
        run("menu guide", 8, new Runnable() {
            @Override
            public void run() {
                Probe.openGuide();
            }
        });
        shot("menu-91-guide");
        run("move the menu", 20, new Runnable() {
            @Override
            public void run() {
                Probe.moveMenu(170, -60);
            }
        });
        shot("menu-92-moved");
        run("center the menu", 10, new Runnable() {
            @Override
            public void run() {
                Probe.moveMenu(0, 0);
            }
        });
        run("drag with the button", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move button: " + Probe.dragMenuWithButton(-90.0f, 40.0f));
                } catch (Exception failure) {
                    error("drag with the button", failure);
                }
            }
        });
        shot("menu-93-dragged");
        run("click the move button", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move click: " + Probe.clickMoveButton());
                } catch (Exception failure) {
                    error("click the move button", failure);
                }
            }
        });
        shot("menu-94-move-mode");
        run("drag the panel", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move drag: " + Probe.dragPanel(60.0f, -20.0f));
                } catch (Exception failure) {
                    error("drag the panel", failure);
                }
            }
        });
        run("icons sidebar", 12, new Runnable() {
            @Override
            public void run() {
                Probe.sidebar("ICONS");
            }
        });
        shot("menu-95-icons");
        run("move from the icons sidebar", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move icons: " + Probe.dragMenuWithButton(40.0f, 0.0f));
                } catch (Exception failure) {
                    error("move from the icons sidebar", failure);
                }
            }
        });
        run("hidden sidebar", 12, new Runnable() {
            @Override
            public void run() {
                Probe.sidebar("HIDDEN");
            }
        });
        shot("menu-96-hidden");
        run("move from the header", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move header: " + Probe.dragMenuWithButton(-40.0f, 0.0f));
                } catch (Exception failure) {
                    error("move from the header", failure);
                }
            }
        });
        run("full screen", 12, new Runnable() {
            @Override
            public void run() {
                Probe.fullScreen(true);
            }
        });
        run("move in full screen", 10, new Runnable() {
            @Override
            public void run() {
                try {
                    log("JULIA move full: " + Probe.dragMenuWithButton(50.0f, 50.0f));
                } catch (Exception failure) {
                    error("move in full screen", failure);
                }
            }
        });
        shot("menu-97-full");
        run("put the menu back", 12, new Runnable() {
            @Override
            public void run() {
                Probe.fullScreen(false);
                Probe.restoreSidebar();
                Probe.moveMenu(0, 0);
            }
        });
        run("close menu", 6, new Runnable() {
            @Override
            public void run() {
                mc.displayGuiScreen(null);
            }
        });
    }

    private void dimension(final int target, String label) {
        run("travel " + target, 0, new Runnable() {
            @Override
            public void run() {
                final MinecraftServer server = MinecraftServer.getServer();
                server.addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        EntityPlayerMP player = server.getConfigurationManager().getPlayerList().get(0);
                        player.travelToDimension(target);
                    }
                });
            }
        });
        until("arrived " + target, 600, new Check() {
            @Override
            public boolean ok() {
                return mc.theWorld != null && mc.thePlayer != null && mc.theWorld.provider.getDimensionId() == target;
            }
        });
        run("chunks " + target, 100, new Runnable() {
            @Override
            public void run() {
            }
        });
        run("settle " + target, 30, new Runnable() {
            @Override
            public void run() {
                if (mc.currentScreen instanceof GuiDownloadTerrain) {
                    mc.displayGuiScreen(null);
                }
                logState();
            }
        });
        shot(label);
    }

    private void sweep() {
        run("build sweep", 0, new Runnable() {
            @Override
            public void run() {
                int at = Driver.this.index + 1;
                List<Probe.Sweep> all = Probe.sweep();
                log("sweep size " + all.size());
                int split = Driver.this.scenario.indexOf(':');
                String from = split < 0 ? null : Driver.this.scenario.substring(split + 1) + ".";
                int count = 0;
                for (final Probe.Sweep entry : all) {
                    if (from != null && !entry.name.startsWith(from)) {
                        continue;
                    }
                    from = null;
                    Driver.this.steps.add(at++, new Step("sweep " + entry.name, entry.action, null, 2, 0));
                    if (++count % 60 == 0) {
                        Driver.this.steps.add(at++, new Step("sweep hit", new Runnable() {
                            @Override
                            public void run() {
                                Probe.command("/zywl dummy");
                                Probe.command("/zywl dummy kill");
                                Entity target = nearestZombie();
                                if (target != null) {
                                    mc.playerController.attackEntity(mc.thePlayer, target);
                                }
                            }
                        }, null, 4, 0));
                    }
                }
            }
        });
    }

    private void logState() {
        StringBuilder state = new StringBuilder();
        state.append("ingameGUI=").append(mc.ingameGUI == null ? null : mc.ingameGUI.getClass().getName());
        state.append(" profiler=").append(mc.mcProfiler.getClass().getName());
        state.append(" effects=").append(mc.effectRenderer.getClass().getName());
        state.append(" renderItem=").append(mc.getRenderItem().getClass().getName());
        state.append(" itemRenderer=").append(mc.getItemRenderer().getClass().getName());
        state.append(" mouse=").append(mc.mouseHelper.getClass().getName());
        if (mc.theWorld != null) {
            state.append(" provider=").append(mc.theWorld.provider.getClass().getName());
        }
        state.append(" fps=").append(Minecraft.getDebugFPS());
        log("STATE " + state);
        try {
            log("JULIA " + Probe.state());
        } catch (Throwable absent) {
            log("JULIA unavailable: " + absent);
        }
    }

    private void write(String name, String text) {
        try {
            Files.write(new File(this.out, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            error("write " + name, failure);
        }
    }

    private void finish() {
        if (this.finished) {
            return;
        }
        this.finished = true;
        log("FINISHED fps=" + Minecraft.getDebugFPS());
        this.report.close();
        mc.shutdown();
    }

    void tick() {
        if (this.finished) {
            return;
        }
        if (!this.built) {
            this.built = true;
            log("START mode=" + this.mode + " scenario=" + this.scenario);
            build();
        }
        if (this.pendingShot != null) {
            return;
        }
        if (this.delay > 0) {
            this.delay--;
            return;
        }
        while (this.index < this.steps.size()) {
            Step step = this.steps.get(this.index);
            if (!this.started) {
                this.started = true;
                this.elapsed = 0;
                log("step " + step.name);
                if (step.action != null) {
                    try {
                        step.action.run();
                    } catch (Throwable failure) {
                        error(step.name, failure);
                    }
                }
                if (this.finished) {
                    return;
                }
            }
            if (step.until != null) {
                boolean ok;
                try {
                    ok = step.until.ok();
                } catch (Throwable failure) {
                    error(step.name, failure);
                    ok = false;
                }
                if (!ok) {
                    if (++this.elapsed > step.timeout) {
                        log("TIMEOUT " + step.name);
                    } else {
                        return;
                    }
                }
            }
            this.index++;
            this.started = false;
            this.delay = step.wait;
            if (this.delay > 0 || this.pendingShot != null) {
                return;
            }
        }
    }

    void takePendingShot() {
        if (this.pendingShot == null) {
            return;
        }
        String name = this.pendingShot;
        this.pendingShot = null;
        try {
            ScreenShotHelper.saveScreenshot(this.out, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            log("screenshot " + name + " fps=" + Minecraft.getDebugFPS());
        } catch (Throwable failure) {
            error("screenshot " + name, failure);
        }
    }
}
