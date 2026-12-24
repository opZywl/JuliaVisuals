/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals

import java.io.File
import java.lang.reflect.Modifier
import java.net.URI
import java.util.Locale
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.SimpleJavaFileObject
import javax.tools.StandardLocation
import javax.tools.ToolProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import xyz.zywl.visuals.fx.Rng

class KotlinInteropTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun kotlinAndJavaSourcesCanCallEachOther() {
        // Use JVM reflection rather than a Kotlin call that would accept a missing @JvmStatic.
        val intType = Int::class.javaPrimitiveType!!
        val rngType = Rng::class.java
        val rng = rngType.getConstructor().newInstance()
        val seed = rngType.getMethod("seed", intType)
        val nextInt = rngType.getMethod("nextInt")
        assertEquals(rngType, seed.returnType)
        assertEquals(intType, nextInt.returnType)

        val probe = KotlinInteropProbe::class.java.getMethod("nextAfterSeed", intType)
        assertTrue(Modifier.isStatic(probe.modifiers))
        assertEquals(intType, probe.returnType)
        assertEquals(nextInt.invoke(seed.invoke(rng, 12345)), probe.invoke(null, 12345))
    }

    @Test
    fun publicApiCompilesFromJava8Source() {
        val compiler = checkNotNull(ToolProvider.getSystemJavaCompiler()) { "Java ABI test requires a JDK" }
        val diagnostics = DiagnosticCollector<JavaFileObject>()
        val source = object : SimpleJavaFileObject(
            URI.create("string:///JavaSourceFixture.java"), JavaFileObject.Kind.SOURCE
        ) {
            override fun getCharContent(ignoreEncodingErrors: Boolean): CharSequence = JAVA_FIXTURE
        }
        // Gradle's Test worker does not expose the application classpath in java.class.path.
        val apiClasspath = listOf(Julia::class.java, KotlinInteropProbe::class.java, Unit::class.java)
            .map { File(it.protectionDomain.codeSource.location.toURI()) }
            .distinct()
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, Charsets.UTF_8).use { manager ->
            manager.setLocation(StandardLocation.CLASS_OUTPUT, listOf(temporary.newFolder("javac")))
            manager.setLocation(StandardLocation.CLASS_PATH, apiClasspath)
            manager.setLocation(StandardLocation.SOURCE_PATH, emptyList<File>())
            val success = compiler.getTask(
                null, manager, diagnostics, listOf("-proc:none", "-source", "8", "-target", "8"),
                null, listOf(source)
            ).call()
            assertTrue(diagnostics.diagnostics.joinToString("\n") { it.getMessage(Locale.ROOT) }, success)
        }
    }

    companion object {
        // Compilation only: none of this fixture is loaded or executed.
        private val JAVA_FIXTURE = """
            import xyz.zywl.visuals.Julia;
            import xyz.zywl.visuals.KotlinInteropProbe;
            import xyz.zywl.visuals.fx.Rng;
            import xyz.zywl.visuals.gui.search.SearchQuery;
            import xyz.zywl.visuals.gui.search.SearchText;
            import xyz.zywl.visuals.module.watermark.Spring;

            public final class JavaSourceFixture {
                static Julia entry() {
                    return new Julia();
                }

                static int random() {
                    return new Rng().seed(12345).nextInt() + KotlinInteropProbe.nextAfterSeed(12345);
                }

                static boolean search() {
                    SearchQuery query = SearchQuery.of(null);
                    SearchText.Folded fold = SearchText.fold(query.raw);
                    String[] words = query.words;
                    String[][] alternatives = query.alternatives;
                    String[] synonyms = SearchText.alternatives(query.folded);
                    int originalStart = fold.originalStart(0);
                    int originalEnd = fold.originalEnd(0);
                    int[] offsets = fold.from;
                    int[] starts = fold.wordStart;
                    return fold == SearchText.EMPTY && query.isEmpty() && SearchQuery.MAX_LENGTH == 64
                        && fold.length == 0 && fold.text.isEmpty() && fold.words.length == 0
                        && !fold.wordStartAt(0)
                        && SearchText.withinOneTypo("cf", 2, "fc", 2)
                        && SearchText.typoMatch("clor", "color")
                        && SearchText.distance("colour", "coluor", 2) == 1;
                }

                static boolean spring() {
                    Spring spring = new Spring();
                    spring.snap(2.0f);
                    spring.value = 1.25f;
                    spring.velocity = -0.75f;
                    return spring.isStarted() && spring.isSettled(spring.value)
                        && spring.update(3.0f, 4.0f, 0.1f) > spring.velocity;
                }
            }
        """.trimIndent()
    }
}
