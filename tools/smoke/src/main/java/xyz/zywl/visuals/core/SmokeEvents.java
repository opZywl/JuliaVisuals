/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core;

public final class SmokeEvents extends EventHandler {
    private final Runnable tick;
    private final Runnable frame;

    public SmokeEvents(Runnable tick, Runnable frame) {
        this.tick = tick;
        this.frame = frame;
    }

    @Override
    public void onClientTick() {
        super.onClientTick();
        this.tick.run();
    }

    @Override
    public void onRenderTickStart(float renderTickTime) {
        super.onRenderTickStart(renderTickTime);
        this.frame.run();
    }
}
