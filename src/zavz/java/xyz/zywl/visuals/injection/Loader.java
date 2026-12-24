/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.injection;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

public final class Loader {
    private static final String BOOTSTRAP = "xyz.zywl.visuals.bootstrap.ZavzBootstrap";
    private static final String SEARGE_GET_MINECRAFT = "func_71410_x";
    private static final String UNSUPPORTED = "This client is not supported. Julia runs on Lunar Client 1.8.9 and on Minecraft 1.8.9 with Forge.";

    public Loader() throws Exception {
        ClassLoader game = Thread.currentThread().getContextClassLoader();
        Class<?> minecraft;
        try {
            minecraft = Class.forName("net.minecraft.client.Minecraft", false, game);
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException(UNSUPPORTED);
        }
        File jar = ownJar();
        ClassLoader classes = game;
        if (usesSeargeNames(minecraft)) {
            requireForge189(game);
        } else {
            classes = LunarRuntime.loader(game, jar);
        }
        Class<?> bootstrap = Class.forName(bootstrapClass(jar), true, classes);
        try {
            bootstrap.getMethod("start").invoke(null);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw new IllegalStateException("ZAVZ could not start Julia", cause);
        }
    }

    private static boolean usesSeargeNames(Class<?> minecraft) {
        try {
            minecraft.getMethod(SEARGE_GET_MINECRAFT);
            return true;
        } catch (NoSuchMethodException other) {
            return false;
        }
    }

    private static void requireForge189(ClassLoader game) throws Exception {
        Class<?> forgeVersion;
        try {
            forgeVersion = Class.forName("net.minecraftforge.common.ForgeVersion", true, game);
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException(UNSUPPORTED);
        }
        Object minecraftVersion = forgeVersion.getField("mcVersion").get(null);
        if (!"1.8.9".equals(minecraftVersion)) {
            throw new IllegalStateException("Julia requires Minecraft 1.8.9; found " + minecraftVersion);
        }
    }

    private static File ownJar() throws IOException {
        String self = Loader.class.getName().replace('.', '/') + ".class";
        URL location = Loader.class.getClassLoader().getResource(self);
        if (location != null && "jar".equals(location.getProtocol())) {
            JarURLConnection connection = (JarURLConnection) location.openConnection();
            connection.setUseCaches(false);
            try {
                return new File(connection.getJarFileURL().toURI());
            } catch (java.net.URISyntaxException invalid) {
                throw new IOException(invalid);
            }
        }
        return new File(new File(new File(System.getProperty("user.home"), ".zywl"), "visuals"), "release.jar");
    }

    private static String bootstrapClass(File jar) {
        try (JarFile archive = new JarFile(jar)) {
            Manifest manifest = archive.getManifest();
            String named = manifest == null ? null : manifest.getMainAttributes().getValue("Zywl-Payload-Class");
            return named == null || named.isEmpty() ? BOOTSTRAP : named;
        } catch (IOException unreadable) {
            return BOOTSTRAP;
        }
    }
}
