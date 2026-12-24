/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercises the DLL's Java boundary without injecting or initializing Minecraft. */
public final class ZavzContractTest {
    private URLClassLoader isolatedBridge() throws Exception {
        String[] paths = System.getProperty("zywl.zavz.classes").split(java.util.regex.Pattern.quote(File.pathSeparator));
        URL[] locations = new URL[paths.length];
        for (int i = 0; i < paths.length; i++) {
            locations[i] = new File(paths[i]).toURI().toURL();
        }
        return new URLClassLoader(locations, null);
    }

    @Test
    public void noFdpEntryAliasesAreExposed() throws Exception {
        try (URLClassLoader loader = isolatedBridge()) {
            for (String name : new String[]{"net.zywl.fdp.injection.Loader", "net.zywl.fdp.injection.Environment", "net.zywl.fdp.injection.NativeWrapper"}) {
                try { loader.loadClass(name); fail("Another project's entry must not be exposed"); }
                catch (ClassNotFoundException expected) { }
            }
        }
    }

    @Test
    public void unsupportedRuntimeFailsClearlyAndCanBeRetried() throws Exception {
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = isolatedBridge()) {
            Thread.currentThread().setContextClassLoader(loader);
            Class<?> entry = loader.loadClass("xyz.zywl.visuals.injection.Loader");
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    entry.getConstructor().newInstance();
                    fail("A plain JVM must not be reported as a supported Minecraft runtime");
                } catch (InvocationTargetException failure) {
                    assertTrue(failure.getCause() instanceof IllegalStateException);
                    assertTrue(failure.getCause().getMessage().contains("1.8.9 with Forge"));
                }
            }
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }
}
