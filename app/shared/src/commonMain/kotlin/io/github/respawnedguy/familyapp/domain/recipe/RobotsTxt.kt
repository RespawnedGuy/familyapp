package io.github.respawnedguy.familyapp.domain.recipe

/**
 * The site's own word on automatic reading (RFC 9309), asked before every recipe page the app
 * fetches by itself. The group for this app's name wins, else the group for "*". Within a group the
 * longest matching rule decides, "Allow" on a tie; "*" and "$" work as in the RFC.
 */
object RobotsTxt {

    /** The product token the app's group would be named after ("User-agent: FamilyApp"). */
    const val AGENT = "familyapp"

    /** robots.txt is small; anything beyond this is not read (RFC 9309 asks for at least 500 KiB). */
    const val MAX_CHARS = 512 * 1024

    private class Group {
        val agents = mutableListOf<String>()
        val rules = mutableListOf<Rule>()
    }

    private class Rule(val allow: Boolean, val pattern: String)

    /** May this app fetch [path] (with query) according to [robots]? */
    fun allows(robots: String, path: String): Boolean {
        val groups = parse(robots.take(MAX_CHARS))
        val mine = groups.filter { g -> g.agents.any { it.isNotEmpty() && it != "*" && AGENT.startsWith(it) } }
            .ifEmpty { groups.filter { "*" in it.agents } }
        val rules = mine.flatMap { it.rules }.filter { it.pattern.isNotEmpty() && matches(it.pattern, path) }
        val best = rules.maxWithOrNull(compareBy<Rule> { it.pattern.length }.thenBy { it.allow }) ?: return true
        return best.allow
    }

    private fun parse(robots: String): List<Group> {
        val groups = mutableListOf<Group>()
        var current: Group? = null
        var lastWasAgent = false
        for (raw in robots.lineSequence()) {
            val line = raw.substringBefore('#').trim()
            val key = line.substringBefore(':', "").trim().lowercase()
            val value = line.substringAfter(':', "").trim()
            when (key) {
                "user-agent" -> {
                    if (!lastWasAgent || current == null) current = Group().also { groups += it }
                    current.agents += value.lowercase()
                    lastWasAgent = true
                }
                "allow", "disallow" -> {
                    current?.rules?.add(Rule(key == "allow", value))
                    lastWasAgent = false
                }
                else -> if (key.isNotEmpty()) lastWasAgent = false
            }
        }
        return groups
    }

    /** RFC 9309 matching: prefix match, "*" any characters, "$" end of the path. */
    internal fun matches(pattern: String, path: String): Boolean {
        val anchored = pattern.endsWith("$")
        val body = if (anchored) pattern.dropLast(1) else pattern
        val regex = body.split('*').joinToString(".*") { Regex.escape(it) }
        return Regex("^$regex" + if (anchored) "$" else "").containsMatchIn(path)
    }
}
