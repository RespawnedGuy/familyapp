package io.github.respawnedguy.familyapp.domain.recipe

/**
 * Recipe pages on the web (Chefkoch, blogs, magazines), recognised by rules only: a known recipe
 * site with its recipe path, or any address whose path has a segment like "rezept" or "recipe"
 * (05.12.2026: a shared Chefkoch recipe landed in the inbox as a task).
 *
 * Whether the app may read such a page by itself is a second, stricter question ([mayRead]):
 * Nils' premise of 27.11.2026 is that sources whose terms forbid automatic reading are left out,
 * and technical bot protection is never worked around. Those pages keep link and title only.
 */
object RecipeSites {

    /** Known recipe sites and the path of a single recipe there (not the start page, not a category). */
    private val KNOWN = mapOf(
        "chefkoch.de" to Regex("""^/rezepte/\d+/"""),
        "lecker.de" to Regex("""^/[\w-]+-\d+\.html$"""),
        "essen-und-trinken.de" to Regex("""^/rezepte/"""),
        "kitchenstories.com" to Regex("""^/\w{2}/rezepte/"""),
        "eatsmarter.de" to Regex("""^/rezepte/[\w-]+"""),
        "kochbar.de" to Regex("""^/rezept/\d+/"""),
        "gutekueche.de" to Regex("""^/[\w-]+-rezept-\d+"""),
        "gutekueche.at" to Regex("""^/[\w-]+-rezept-\d+"""),
        "ichkoche.at" to Regex("""^/[\w-]+-rezept-\d+"""),
        "einfachbacken.de" to Regex("""^/rezepte/"""),
        "springlane.de" to Regex("""^/magazin/rezeptideen/"""),
        "hellofresh.de" to Regex("""^/recipes/"""),
        "rewe.de" to Regex("""^/rezepte/[\w-]+"""),
        "lidl-kochen.de" to Regex("""^/rezeptwelt/"""),
        "kuechengoetter.de" to Regex("""^/rezepte/"""),
        "allrecipes.com" to Regex("""^/recipe/\d+"""),
        "bbcgoodfood.com" to Regex("""^/recipes/[\w-]+"""),
    )

    /** A path segment that names a recipe in most CMS ("/rezept/…", "/recipes/…", "/rezepte-…"). */
    private val RECIPE_SEGMENT = Regex("""/(?:rezept|rezepte|recipe|recipes)(?:[/-][^/?#]+)""", RegexOption.IGNORE_CASE)

    /**
     * Sites whose terms forbid automatic reading, or whose terms nobody checked yet although the
     * site is big enough to matter. Their pages become a recipe with link and title only; the text
     * comes from the person (paste it into the suggestion). chefkoch.de: terms not checked yet
     * (05.12.2026, the page could not be reached from the build machine); Nils checks them.
     */
    val NO_AUTOMATIC_READ = setOf("chefkoch.de")

    /** True for a single recipe page of a known site or a generic recipe address. */
    fun isRecipePage(url: String): Boolean {
        val host = host(url)?.takeIf { RecipeImport.isWebLink(url) } ?: return false
        val path = path(url)
        val known = KNOWN[siteOf(host)]
        return known?.containsMatchIn(path) ?: RECIPE_SEGMENT.containsMatchIn(path)
    }

    /**
     * May the app fetch this page by itself? Only https, only a plain public host name (no IP
     * address, no port, no local name, threat model TE-14) and not a site in [NO_AUTOMATIC_READ].
     * robots.txt is asked separately on every fetch ([RobotsTxt]).
     */
    fun mayRead(url: String): Boolean {
        val https = url.startsWith(HTTPS, ignoreCase = true)
        // Host only: no user, no port, nothing that PUBLIC_HOST would not match anyway.
        val host = url.drop(HTTPS.length).substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
        return https && PUBLIC_HOST.matches(host) && LOCAL_SUFFIXES.none { host.endsWith(it) } &&
            siteOf(host) !in NO_AUTOMATIC_READ
    }

    /**
     * A title for a recipe that came as a link: the shared page title without the site's name and
     * share phrases ("Spaghetti Carbonara von koch123 | Chefkoch" → "Spaghetti Carbonara"), else
     * the last part of the address ("…/Spaghetti-Carbonara.html"). Null when neither says anything.
     */
    fun titleFor(url: String, shared: String): String? {
        val site = host(url)?.let(::siteOf).orEmpty()
        return cleanTitle(shared, site) ?: titleFromPath(url)
    }

    /**
     * Cuts the site's name at the end: always after " | ", after a dash only when it names the site
     * ("Kartoffel - Lauch Suppe" keeps its dash). Chefkoch puts the author before: "… von koch123 | Chefkoch".
     */
    internal fun cleanTitle(shared: String, site: String): String? {
        var t = shared.replace(SHARE_PHRASE, " ").trim(' ', '–', '-', ':', '|', '\n')
        val label = site.substringBefore('.').replace("-", "")
        // Twice at most: "Linsensuppe – Mein Blog | Example" has two such parts.
        repeat(2) {
            val suffix = SITE_SUFFIX.find(t)
            val named = suffix != null && label.length >= MIN_TITLE &&
                label in suffix.groupValues[2].lowercase().replace(Regex("""[\s-]"""), "")
            if (suffix != null && (suffix.groupValues[1] == "|" || named)) {
                t = t.substring(0, suffix.range.first)
                if (site == "chefkoch.de") t = t.replace(AUTHOR_SUFFIX, "")
            }
        }
        t = t.replace(Regex("""\s+"""), " ").trim(' ', '–', '-', ':', '|')
        return t.takeIf { it.length >= MIN_TITLE && it.length <= MAX_TITLE && it.any(Char::isLetter) }
    }

    internal fun titleFromPath(url: String): String? {
        val last = path(url).trimEnd('/').substringAfterLast('/').substringBeforeLast('.')
        val words = last.split('-', '_').filter { it.isNotEmpty() && it.any(Char::isLetter) }
            .filterNot { it.lowercase() in PATH_NOISE }
        val title = words.joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
        return title.takeIf { words.isNotEmpty() && it.length in MIN_TITLE..MAX_TITLE }
    }

    /** "www.chefkoch.de" → "chefkoch.de"; sub-domains of a known site count as that site. */
    internal fun siteOf(host: String): String {
        val h = host.lowercase().removePrefix("www.").removePrefix("m.")
        return KNOWN.keys.firstOrNull { h == it || h.endsWith(".$it") }
            ?: NO_AUTOMATIC_READ.firstOrNull { h == it || h.endsWith(".$it") }
            ?: h
    }

    private fun host(url: String): String? =
        url.substringAfter("://", "").substringBefore('/').substringBefore('?').substringBefore('#')
            .substringAfterLast('@').substringBefore(':').lowercase().takeIf { it.isNotEmpty() }

    private fun path(url: String): String =
        "/" + url.substringAfter("://", "").substringAfter('/', "").substringBefore('?').substringBefore('#')

    private const val HTTPS = "https://"
    private const val MIN_TITLE = 3
    private const val MAX_TITLE = 120

    /** Letters, digits, dashes and dots with at least one dot and a top-level domain of letters. */
    private val PUBLIC_HOST = Regex("""^(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+[a-z]{2,}$""")
    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home", ".internal", ".localhost", ".arpa", ".intranet")

    private val SHARE_PHRASE = Regex(
        """(?i)(schau dir (mal )?(dieses|das) rezept an|ich habe (ein|dieses) rezept (auf \w+ )?gefunden|""" +
            """rezept (auf|bei) \w+( gefunden)?|check out this recipe)\s*[:!.]?""",
    )

    /** " | Chefkoch", " - Chefkoch.de", " – LECKER", " | Kitchen Stories" at the end of a page title. */
    private val SITE_SUFFIX = Regex("""\s+([|–-])\s+([^|–]{2,40})$""")
    private val AUTHOR_SUFFIX = Regex("""\s+von\s+\S+$""")
    private val PATH_NOISE = setOf("rezept", "rezepte", "recipe", "recipes", "html", "amp")
}
