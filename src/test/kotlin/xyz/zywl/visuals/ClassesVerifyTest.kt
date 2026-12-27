/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals

import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassesVerifyTest {
    @Test
    fun javaAcceptsEveryClassOfTheMod() {
        val folder = File(Julia::class.java.protectionDomain.codeSource.location.toURI())
        val libraries = System.getProperty("julia.libraries").split(File.pathSeparator).map { File(it) }
        val names = folder.walkTopDown().filter { it.extension == "class" }
            .map { it.relativeTo(folder).path.removeSuffix(".class").replace(File.separatorChar, '.') }.toList()
        assertTrue("only ${names.size} classes in $folder", names.size > 1000)
        val refused = ArrayList<String>()
        val urls = (listOf(folder) + libraries).map { it.toURI().toURL() }.toTypedArray()
        URLClassLoader(urls, ClassLoader.getSystemClassLoader().parent).use { loader ->
            for (name in names) {
                try {
                    Class.forName(name, false, loader).declaredMethods
                } catch (e: LinkageError) {
                    refused.add(name + ": " + e.javaClass.simpleName + " " + e.message?.lineSequence()?.first())
                }
            }
        }
        assertEquals(emptyList<String>(), refused)
    }
}
