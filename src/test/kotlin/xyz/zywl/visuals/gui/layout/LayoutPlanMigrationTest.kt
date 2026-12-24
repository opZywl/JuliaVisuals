package xyz.zywl.visuals.gui.layout

import java.util.function.Predicate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.setting.BooleanSetting

class LayoutPlanMigrationTest {
    @Test
    fun reusesGroupsAndPreservesPatternOrderAcrossPages() {
        val plan = Plan()
        val tab = plan.tab("tab", "Tab", null)
        val detail = plan.sub("detail", "Detail", null, tab)
        val primary = plan.main.main().add(">detail", "world.*")
        val advanced = detail.advanced().add("*.time@Weather", "**")

        assertSame(tab, detail.parent)
        assertTrue(tab.tab)
        assertSame(primary, plan.main.main())
        assertEquals(listOf(tab, detail), plan.subs)
        assertEquals(listOf(0, 1, 2, 3), (primary.patterns + advanced.patterns).map { it.seq })
        assertSame(advanced, advanced.patterns[0].target)
        assertEquals(Plan.Pattern.Kind.KNOB, advanced.patterns[0].kind)
        assertEquals("time", advanced.patterns[0].a)
        assertEquals("Weather", advanced.patterns[0].group)
    }

    @Test
    fun keepsPrefixAndLinkDistinctFromCatchAll() {
        val fog = BooleanSetting("world.fog", "Fog", "", false).group<BooleanSetting>("Weather")
        assertTrue(Plan.Pattern("world.*").matches(fog))
        assertTrue(Plan.Pattern("world.fog").matches(fog))
        assertTrue(Plan.Pattern("@Weather").matches(fog))
        assertFalse(Plan.Pattern("weather.*").matches(fog))
        assertFalse(Plan.Pattern(">world.fog").matches(fog))
        assertTrue(Plan.Pattern("**").catchAll())
        assertFalse(Plan.Pattern("*:color").matches(fog))
        assertEquals("fog", Plan.knob(fog))
    }

    @Test
    fun findsParentByIdentityAndRestoresToggleAfterProbing() {
        val toggle = BooleanSetting("switch", "Switch", "", false)
        val unrelated = BooleanSetting("switch", "Other", "", true)
        val dependent = BooleanSetting("detail", "Detail", "", true)
            .visibleWhen<BooleanSetting> { toggle.get() }

        val settings = listOf(toggle, unrelated, dependent)
        val built = Dependencies.find(settings, Predicate { false })
        assertSame(toggle, built[dependent])
        assertFalse(toggle.get())
        assertTrue(unrelated.get())
        assertTrue(dependent.get())
        val excluded = Dependencies.find(settings, Predicate { it === toggle })
        assertTrue(excluded.isEmpty())
        assertFalse(toggle.get())
    }
}
