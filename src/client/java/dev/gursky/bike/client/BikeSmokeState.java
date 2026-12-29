package dev.gursky.bike.client;

/** Shared smoke-test flags that are not injected into Minecraft classes. */
public final class BikeSmokeState {
    private BikeSmokeState() {
    }

    public static volatile boolean cameraOrbitReady;
}
