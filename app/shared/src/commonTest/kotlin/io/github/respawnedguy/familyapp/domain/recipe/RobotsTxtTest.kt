package io.github.respawnedguy.familyapp.domain.recipe

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** RFC 9309 cases the recipe page import relies on (threat model TE-14). */
class RobotsTxtTest {

    @Test
    fun emptyOrMissingRulesAllow() {
        assertTrue(RobotsTxt.allows("", "/rezept/x"))
        assertTrue(RobotsTxt.allows("User-agent: *\nDisallow:\n", "/rezept/x"))
    }

    @Test
    fun disallowForAllStops() {
        assertFalse(RobotsTxt.allows("User-agent: *\nDisallow: /\n", "/rezept/x"))
        assertFalse(RobotsTxt.allows("User-agent: *\nDisallow: /rezept/\n", "/rezept/x"))
        assertTrue(RobotsTxt.allows("User-agent: *\nDisallow: /admin/\n", "/rezept/x"))
    }

    @Test
    fun ownGroupWinsOverStar() {
        val robots = "User-agent: *\nDisallow: /\n\nUser-agent: FamilyApp\nAllow: /\n"
        assertTrue(RobotsTxt.allows(robots, "/rezept/x"))
        val other = "User-agent: *\nAllow: /\n\nUser-agent: familyapp\nDisallow: /rezept\n"
        assertFalse(RobotsTxt.allows(other, "/rezept/x"))
    }

    @Test
    fun groupsWithSeveralAgentsAndOtherBots() {
        val robots = "User-agent: GPTBot\nUser-agent: CCBot\nDisallow: /\n\nUser-agent: *\nAllow: /\n"
        assertTrue(RobotsTxt.allows(robots, "/rezept/x"), "rules for AI crawlers do not apply to this app")
    }

    @Test
    fun longestMatchDecidesAllowOnTie() {
        val robots = "User-agent: *\nDisallow: /rezept/\nAllow: /rezept/linsen\n"
        assertTrue(RobotsTxt.allows(robots, "/rezept/linsensuppe"))
        assertFalse(RobotsTxt.allows(robots, "/rezept/erbsensuppe"))
        assertTrue(RobotsTxt.allows("User-agent: *\nDisallow: /a\nAllow: /a\n", "/a"))
    }

    @Test
    fun wildcardsAndEnd() {
        assertFalse(RobotsTxt.allows("User-agent: *\nDisallow: /*.pdf$\n", "/rezept/x.pdf"))
        assertTrue(RobotsTxt.allows("User-agent: *\nDisallow: /*.pdf$\n", "/rezept/x.pdf?y=1"))
        assertFalse(RobotsTxt.allows("User-agent: *\nDisallow: /*?print\n", "/rezept/x?print=1"))
        assertTrue(RobotsTxt.matches("/rezept/*/druck", "/rezept/12/druck"))
    }

    @Test
    fun commentsAndUnknownLinesAreIgnored() {
        val robots = "# hallo\nUser-agent: * # alle\nCrawl-delay: 10\nDisallow: /rezept/ # nein\nSitemap: https://x/s.xml\n"
        assertFalse(RobotsTxt.allows(robots, "/rezept/x"))
    }
}
